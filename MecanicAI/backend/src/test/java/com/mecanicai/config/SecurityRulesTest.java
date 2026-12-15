package com.mecanicai.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.mecanicai.ai.AiClient;
import com.mecanicai.auth.AuthController;
import com.mecanicai.auth.AuthUser;
import com.mecanicai.auth.CsrfHeaderFilter;
import com.mecanicai.auth.JwtService;
import com.mecanicai.auth.OAuth2LoginSuccessHandler;
import com.mecanicai.auth.SessionCookies;
import com.mecanicai.auth.SessionService;
import com.mecanicai.basket.BasketController;
import com.mecanicai.basket.BasketService;
import com.mecanicai.chat.ChatDtos.SharedView;
import com.mecanicai.chat.ShareService;
import com.mecanicai.chat.SharedController;
import com.mecanicai.document.DocumentController;
import com.mecanicai.document.DocumentService;
import com.mecanicai.document.DocumentService.DocumentFile;
import com.mecanicai.maintenance.HealthReportController;
import com.mecanicai.maintenance.HealthReportService;
import com.mecanicai.maintenance.HealthReportService.ReportResult;
import com.mecanicai.repair.RepairController;
import com.mecanicai.repair.RepairService;
import com.mecanicai.usage.UsageService;
import com.mecanicai.user.UserService;
import com.mecanicai.vehicle.VehicleController;
import com.mecanicai.vehicle.VehicleService;

/**
 * Reglas de seguridad de la API: qué es público, qué exige sesión y la protección CSRF.
 */
// Google vacío a propósito: el test no debe depender de las claves que haya en backend/.env
@WebMvcTest(controllers = { AuthController.class, VehicleController.class, HealthReportController.class,
		RepairController.class, BasketController.class, DocumentController.class, SharedController.class },
		properties = { "app.auth.jwt-secret=test-secret-0123456789-0123456789-abcdef", "app.auth.cookie-secure=false",
				"app.auth.google.client-id=", "app.auth.google.client-secret=" })
@EnableConfigurationProperties(AppProperties.class)
@Import({ SecurityConfig.class, JwtService.class, SessionCookies.class, OAuth2LoginSuccessHandler.class })
class SecurityRulesTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JwtService jwtService;

	@MockitoBean
	UserService users;

	@MockitoBean
	UsageService usage;

	@MockitoBean
	AiClient aiClient;

	@MockitoBean
	VehicleService vehicles;

	@MockitoBean
	HealthReportService reports;

	@MockitoBean
	RepairService repairs;

	@MockitoBean
	BasketService basket;

	@MockitoBean
	DocumentService documents;

	@MockitoBean
	ShareService shares;

	@MockitoBean
	SessionService sessions;

	@BeforeEach
	void sessionsAreActiveByDefault() {
		given(sessions.isActive(any())).willReturn(true);
	}

	@Test
	void guestsCanAskWhoTheyAreAndGetAGuestCookie() throws Exception {
		mvc.perform(get("/api/auth/me"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.authenticated").value(false))
			.andExpect(jsonPath("$.features.googleLogin").value(false))
			.andExpect(jsonPath("$.features.guestDailyMessages").value(5))
			.andExpect(jsonPath("$.features.freeDailyMessages").value(20))
			.andExpect(jsonPath("$.features.guestDailyReports").value(3))
			.andExpect(jsonPath("$.features.freeWeeklyReports").value(20))
			.andExpect(jsonPath("$.features.maxRepairs").value(30))
			.andExpect(jsonPath("$.features.maxBasketItems").value(30))
			.andExpect(jsonPath("$.features.devLogin").doesNotExist())
			.andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("mecanicai_guest=")));
	}

	@Test
	void privateEndpointsRequireASession() throws Exception {
		mvc.perform(get("/api/vehicles"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void vehicleMileageRequiresOwnerSessionAndValidInteger() throws Exception {
		var owner = UUID.randomUUID();
		var car = UUID.randomUUID();
		String url = "/api/vehicles/" + car + "/kilometers";
		mvc.perform(patch(url).header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isUnauthorized());
		for (String value : List.of("null", "-1", "2000001", "1.5")) {
			mvc.perform(patch(url).cookie(session(owner)).header(CsrfHeaderFilter.HEADER, "1")
				.contentType("application/json").content("{\"currentKm\":" + value + "}"))
				.andExpect(status().isBadRequest());
		}
		mvc.perform(patch(url).cookie(session(owner)).header(CsrfHeaderFilter.HEADER, "1")
			.contentType("application/json").content("{\"currentKm\":0}")).andExpect(status().isOk());
		then(vehicles).should().updateKilometers(owner, car, 0);
		mvc.perform(post("/api/vehicles").cookie(session(owner)).header(CsrfHeaderFilter.HEADER, "1")
			.contentType("application/json").content("{\"brand\":\"Seat\",\"model\":\"Ibiza\",\"year\":2010}"))
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION"));
	}

	@Test
	void aValidSessionCookieAuthenticates() throws Exception {
		given(vehicles.list(any())).willReturn(List.of());
		mvc.perform(get("/api/vehicles").cookie(session(UUID.randomUUID()))).andExpect(status().isOk());
	}

	@Test
	void aTamperedTokenIsRejected() throws Exception {
		String token = jwtService.issue(UUID.randomUUID());
		String tampered = token.substring(0, token.length() - 4) + "AAAA";
		mvc.perform(get("/api/vehicles").cookie(new Cookie(SessionCookies.SESSION_COOKIE, tampered)))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void aClosedSessionOrADeletedAccountNoLongerAuthenticatesAndTheCookieIsCleared() throws Exception {
		given(sessions.isActive(any())).willReturn(false);
		mvc.perform(get("/api/vehicles").cookie(session(UUID.randomUUID())))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("mecanicai_session=;")))
			.andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
	}

	@Test
	void logoutClosesTheSessionOnTheServer() throws Exception {
		UUID userId = UUID.randomUUID();
		mvc.perform(post("/api/auth/logout").cookie(session(userId)).header(CsrfHeaderFilter.HEADER, "1"))
			.andExpect(status().isNoContent())
			.andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")))
			// El navegador borra su caché (documentos abiertos) al salir de la cuenta
			.andExpect(header().string("Clear-Site-Data", "\"cache\""));
		then(sessions).should()
			.revoke(org.mockito.ArgumentMatchers.argThat((AuthUser user) -> user.id().equals(userId)
					&& user.sessionId() != null));
	}

	@Test
	void logoutWorksEvenWithoutAValidSession() throws Exception {
		mvc.perform(post("/api/auth/logout").header(CsrfHeaderFilter.HEADER, "1"))
			.andExpect(status().isNoContent())
			.andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
		then(sessions).should(never()).revoke(any());
	}

	@Test
	void mutatingRequestsRequireTheCsrfHeader() throws Exception {
		Cookie session = session(UUID.randomUUID());
		mvc.perform(post("/api/auth/logout").cookie(session))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF"));
		mvc.perform(post("/api/auth/logout").cookie(session).header(CsrfHeaderFilter.HEADER, "1"))
			.andExpect(status().isNoContent());
	}

	@Test
	void savedReportsAreOnlyForAccountsButGuestsCanCountTheirs() throws Exception {
		mvc.perform(get("/api/reports")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/reports").header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isUnauthorized());

		given(reports.guest(any(), any(), any())).willReturn(new ReportResult(null, null));
		mvc.perform(post("/api/guest/reports").header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isOk());
		mvc.perform(post("/api/guest/reports").header(CsrfHeaderFilter.HEADER, "1")
			.contentType("application/json")
			.content("{\"vehicleId\":\"local-abc123\"}")).andExpect(status().isOk());
		mvc.perform(post("/api/guest/reports").header(CsrfHeaderFilter.HEADER, "1")
			.contentType("application/json")
			.content("{\"vehicleId\":\"../no vale\"}")).andExpect(status().isBadRequest());
	}

	@Test
	void aReportWithInvalidAnswersIsRejected() throws Exception {
		String body = """
				{"vehicleId": "%s", "input": {"currentKm": "98000", "timing": null,
				 "answers": {"ACEITE": {"kind": "hackeado", "km": "", "time": "", "unit": "meses"}}}}"""
			.formatted(UUID.randomUUID());
		mvc.perform(post("/api/reports").cookie(session(UUID.randomUUID()))
			.header(CsrfHeaderFilter.HEADER, "1")
			.contentType("application/json")
			.content(body)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION"));
	}

	@Test
	void theRepairLogIsOnlyForAccounts() throws Exception {
		mvc.perform(get("/api/repairs")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/repairs").header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isUnauthorized());

		given(repairs.list(any())).willReturn(List.of());
		mvc.perform(get("/api/repairs").cookie(session(UUID.randomUUID()))).andExpect(status().isOk());
	}

	@Test
	void aRepairWithoutTypesOrWithNegativeKmIsRejected() throws Exception {
		String body = """
				{"vehicleId": "%s", "date": "2026-01-15", "km": -5, "types": [], "priceCents": null}"""
			.formatted(UUID.randomUUID());
		mvc.perform(post("/api/repairs").cookie(session(UUID.randomUUID()))
			.header(CsrfHeaderFilter.HEADER, "1")
			.contentType("application/json")
			.content(body)).andExpect(status().isBadRequest());
	}

	@Test
	void theBasketIsOnlyForAccounts() throws Exception {
		mvc.perform(get("/api/basket")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/basket").header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/basket/bought").header(CsrfHeaderFilter.HEADER, "1"))
			.andExpect(status().isUnauthorized());

		given(basket.list(any())).willReturn(List.of());
		mvc.perform(get("/api/basket").cookie(session(UUID.randomUUID()))).andExpect(status().isOk());
	}

	@Test
	void anEmptyOrTooLongBasketItemIsRejected() throws Exception {
		Cookie session = session(UUID.randomUUID());
		for (String text : List.of("   ", "x".repeat(121))) {
			String body = """
					{"vehicleId": "%s", "text": "%s"}""".formatted(UUID.randomUUID(), text);
			mvc.perform(post("/api/basket").cookie(session)
				.header(CsrfHeaderFilter.HEADER, "1")
				.contentType("application/json")
				.content(body)).andExpect(status().isBadRequest());
		}
		mvc.perform(post("/api/basket/bought").cookie(session)
			.header(CsrfHeaderFilter.HEADER, "1")
			.contentType("application/json")
			.content("{\"ids\": []}")).andExpect(status().isBadRequest());
	}

	@Test
	void documentsAreOnlyForAccounts() throws Exception {
		UUID section = UUID.randomUUID();
		MockMultipartFile pdf = new MockMultipartFile("file", "itv.pdf", "application/pdf", "%PDF-1.7".getBytes());
		mvc.perform(get("/api/documents")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/documents/files/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
		mvc.perform(multipart("/api/documents/sections/" + section + "/files").file(pdf)
			.header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isUnauthorized());

		Cookie session = session(UUID.randomUUID());
		given(documents.list(any())).willReturn(List.of());
		mvc.perform(get("/api/documents").cookie(session)).andExpect(status().isOk());

		// Subir es una petición que modifica datos: también exige la cabecera CSRF
		mvc.perform(multipart("/api/documents/sections/" + section + "/files").file(pdf).cookie(session))
			.andExpect(status().isForbidden());
		given(documents.addFile(any(), any(), any()))
			.willReturn(new DocumentFile(UUID.randomUUID(), "itv.pdf", "application/pdf", 8, Instant.now()));
		mvc.perform(multipart("/api/documents/sections/" + section + "/files").file(pdf)
			.cookie(session)
			.header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("itv.pdf"));
	}

	@Test
	void aDocumentSectionNeedsAKnownKind() throws Exception {
		mvc.perform(post("/api/documents/sections").cookie(session(UUID.randomUUID()))
			.header(CsrfHeaderFilter.HEADER, "1")
			.contentType("application/json")
			.content("{\"vehicleId\": \"%s\", \"kind\": \"PASAPORTE\"}".formatted(UUID.randomUUID())))
			.andExpect(status().isBadRequest());
	}

	@Test
	void aSharedConversationIsReadWithoutASessionButSharingNeedsOne() throws Exception {
		given(shares.view("abc")).willReturn(new SharedView("Ruido al frenar", null, List.of(), Instant.now()));
		mvc.perform(get("/api/shared/abc"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("Ruido al frenar"))
			.andExpect(header().string("Cache-Control", "no-store"));

		String share = "/api/conversations/" + UUID.randomUUID() + "/share";
		mvc.perform(post(share).header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isUnauthorized());
		mvc.perform(delete(share).header(CsrfHeaderFilter.HEADER, "1")).andExpect(status().isUnauthorized());
	}

	private Cookie session(UUID userId) {
		return new Cookie(SessionCookies.SESSION_COOKIE, jwtService.issue(userId));
	}

}
