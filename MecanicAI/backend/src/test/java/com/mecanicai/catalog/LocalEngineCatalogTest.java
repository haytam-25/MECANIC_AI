package com.mecanicai.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.mecanicai.TestProps;
import com.mecanicai.ai.AiClient;
import com.mecanicai.catalog.EngineSuggestionService.EngineOption;
import com.mecanicai.usage.LookupQuota;
import com.mecanicai.vehicle.Fuel;

import tools.jackson.databind.json.JsonMapper;

class LocalEngineCatalogTest {

	@Test
	void knownYearsAndGapsReturnLocallyWithoutAiOrDatabase() throws Exception {
		var mapper = JsonMapper.builder().build();
		var local = new LocalEngineCatalog(mapper);
		var props = TestProps.defaults();
		var ai = mock(AiClient.class);
		var service = new EngineSuggestionService(new CatalogService(mapper, props), ai, null, null, mapper, props, local);
		assertThat(service.suggest("bmw", "serie-3", 2010, "test").engines())
			.contains(new EngineOption("330d", Fuel.DIESEL, 245, "N57"));
		assertThat(service.suggest("mg", "cyberster", 2024, "test").engines())
			.extracting(EngineOption::powerCv).containsExactly(340, 510);
		assertThat(service.suggest("renault", "alaskan", 2018, "test").source()).isEqualTo("catalog");
		assertThat(local.covers("volvo")).isFalse();
		verifyNoInteractions(ai);
	}

	@Test
	void fiatIsPopularAndEverySelectableYearUsesOnlyLocalData() throws Exception {
		var mapper = JsonMapper.builder().build();
		var props = TestProps.defaults();
		var vehicles = new CatalogService(mapper, props);
		var ai = mock(AiClient.class);
		var quota = mock(LookupQuota.class);
		var jdbc = mock(JdbcClient.class);
		var service = new EngineSuggestionService(vehicles, ai, quota, jdbc, mapper, props, new LocalEngineCatalog(mapper));
		var fiat = vehicles.brand("fiat").orElseThrow();
		assertThat(fiat.popular()).isTrue();
		assertThat(fiat.models()).hasSize(28);
		for (var model : fiat.models()) {
			for (int year : model.years(2026)) {
				var result = service.suggest("fiat", model.id(), year, "test");
				assertThat(result.source()).isEqualTo("catalog");
				assertThat(result.engines()).as("%s %d", model.name(), year).isNotEmpty();
			}
		}
		verifyNoInteractions(ai, quota, jdbc);
	}

	@Test
	void selectorApiReturnsPopularFiatAndItsLocalEngines() throws Exception {
		var mapper = JsonMapper.builder().build();
		var props = TestProps.defaults();
		var vehicles = new CatalogService(mapper, props);
		var service = new EngineSuggestionService(vehicles, null, null, null, mapper, props, new LocalEngineCatalog(mapper));
		var api = MockMvcBuilders.standaloneSetup(new CatalogController(vehicles, service))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();

		api.perform(get("/api/catalog/brands")).andExpect(status().isOk())
			.andExpect(jsonPath("$[?(@.id == 'fiat' && @.popular == true)]").isNotEmpty());
		api.perform(get("/api/catalog/brands/fiat/models")).andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(28));
		api.perform(get("/api/catalog/engines").param("brand", "fiat").param("model", "500").param("year", "2007"))
			.andExpect(status().isOk()).andExpect(jsonPath("$.source").value("catalog"))
			.andExpect(jsonPath("$.engines[0].name").value("1.2"))
			.andExpect(jsonPath("$.engines[0].powerCv").value(69))
			.andExpect(jsonPath("$.engines[0].fuel").value("GASOLINA"));
	}

	@Test
	void prioritizesFamiliarEnginesFromTheSelectedGeneration() throws Exception {
		var local = new LocalEngineCatalog(JsonMapper.builder().build());
		assertThat(local.options("volkswagen", "golf", 2005)).startsWith(
				new EngineOption("1.9 TDI", Fuel.DIESEL, 105, null));
		assertThat(local.options("volkswagen", "golf", 2021)).extracting(EngineOption::name)
			.contains("2.0 TDI", "1.5 TSI").doesNotContain("1.9 TDI", "1.6 TDI");
		assertThat(local.options("seat", "leon", 2004)).contains(
				new EngineOption("1.9 TDI", Fuel.DIESEL, 110, null));
		assertThat(local.options("fiat", "500", 2007)).extracting(EngineOption::name)
			.startsWith("1.2").contains("1.3 MultiJet").doesNotContain("0.9 TwinAir");
		assertThat(local.options("fiat", "500", 2026)).extracting(EngineOption::name)
			.contains("1.0 FireFly Hybrid").doesNotContain("1.3 MultiJet");
	}

	@Test
	void otherBrandsConsultAiOnlyOnCacheMissAndOmitCodes() throws Exception {
		var mapper = JsonMapper.builder().build();
		var props = TestProps.defaults();
		var ai = mock(AiClient.class);
		var quota = mock(LookupQuota.class);
		var jdbc = mock(JdbcClient.class);
		var statement = mock(JdbcClient.StatementSpec.class, RETURNS_SELF);
		@SuppressWarnings("unchecked")
		JdbcClient.MappedQuerySpec<String> query = mock(JdbcClient.MappedQuerySpec.class);
		String json = """
				{"engines":[{"name":"D5","fuel":"DIESEL","powerCv":185,"code":"example"}]}
				""";
		when(jdbc.sql(anyString())).thenReturn(statement);
		when(statement.query(String.class)).thenReturn(query);
		when(query.optional()).thenReturn(Optional.empty()).thenReturn(Optional.of(json));
		when(quota.acquire("engines", "test")).thenReturn(Optional.of(new LookupQuota.Ticket(List.of())));
		when(ai.generateJson(any())).thenReturn(json);
		var service = new EngineSuggestionService(new CatalogService(mapper, props), ai, quota, jdbc, mapper, props,
				new LocalEngineCatalog(mapper));
		var first = service.suggest("volvo", "xc90", 2007, "test");
		var second = service.suggest("volvo", "xc90", 2007, "test");
		assertThat(first.source()).isEqualTo("ai");
		assertThat(second.source()).isEqualTo("cache");
		assertThat(first.engines()).containsExactly(new EngineOption("D5", Fuel.DIESEL, 185, null));
		assertThat(second.engines()).isEqualTo(first.engines());
		verify(ai, times(1)).generateJson(any());
		verify(jdbc).sql(startsWith("INSERT INTO engine_cache"));
		verify(statement).update();
	}

	@Test
	void codesOnlyAppearOnDocumentedBrandsAndFuelAndPowerAreAlwaysPresent() throws Exception {
		var mapper = JsonMapper.builder().build();
		var local = new LocalEngineCatalog(mapper);
		var vehicles = new CatalogService(mapper, TestProps.defaults());
		var detailed = List.of("audi", "bmw", "volkswagen");
		assertThat(vehicles.brands().stream().filter(b -> local.covers(b.id()))).hasSize(19);
		vehicles.brands().forEach(b -> b.models().forEach(m -> m.years(2026).forEach(y -> {
			var options = local.options(b.id(), m.id(), y);
			assertThat(options).as("%s %s %d", b.id(), m.id(), y)
				.hasSizeLessThanOrEqualTo(EngineSuggestionService.MAX_ENGINES).doesNotHaveDuplicates();
			for (var e : options) {
				assertThat(e.name()).isNotBlank().hasSizeLessThanOrEqualTo(100).doesNotContain("cm³", "cm3", " cc");
				assertThat(e.fuel()).isNotNull();
				assertThat(e.powerCv()).isBetween(1, 2000);
				if (!detailed.contains(b.id())) {
					assertThat(e.code()).isNull();
				}
			}
		})));
	}
}
