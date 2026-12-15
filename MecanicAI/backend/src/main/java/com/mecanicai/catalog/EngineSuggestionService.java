package com.mecanicai.catalog;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.mecanicai.ai.AiClient;
import com.mecanicai.ai.AiException;
import com.mecanicai.ai.AiJsonRequest;
import com.mecanicai.catalog.CatalogService.Brand;
import com.mecanicai.catalog.CatalogService.Model;
import com.mecanicai.common.AppException;
import com.mecanicai.config.AppProperties;
import com.mecanicai.usage.LookupQuota;
import com.mecanicai.usage.LookupQuota.Ticket;
import com.mecanicai.vehicle.Fuel;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Consulta el catálogo local o, para las demás marcas, la caché persistente y la IA. */
@Service
public class EngineSuggestionService {

	private static final Logger log = LoggerFactory.getLogger(EngineSuggestionService.class);

	static final int MAX_ENGINES = 6;

	private static final Pattern DISPLACEMENT = Pattern.compile("(?i)\\b(\\d{3,4})\\s*(?:cm[³3]|cc)(?![a-z])");

	private static final int MAX_CODE_LENGTH = 25;

	private static final String SYSTEM_PROMPT = """
			Eres un experto en automoción del mercado español. Respondes solo con datos reales y verificables \
			de las versiones que se vendieron en España.""";

	private static final Map<String, Object> NAME = Map.of("type", "string",
			"description", "Denominación comercial del motor sin la potencia, p. ej. 1.6 TDI");

	private static final Map<String, Object> FUEL = Map.of("type", "string",
			"enum", List.of("GASOLINA", "DIESEL", "HIBRIDO", "HIBRIDO_ENCHUFABLE", "ELECTRICO", "GLP", "GNC"));

	private static final Map<String, Object> POWER = Map.of("type", "integer", "description", "Potencia en CV");

	private static final Map<String, Object> SCHEMA = schema(
			Map.of("name", NAME, "fuel", FUEL, "powerCv", POWER));

	private static Map<String, Object> schema(Map<String, Object> properties) {
		return Map.of("type", "object",
				"properties", Map.of("engines", Map.of(
						"type", "array",
						"items", Map.of(
								"type", "object",
								"properties", properties,
								"required", List.of("name", "fuel", "powerCv")))),
				"required", List.of("engines"));
	}

	/** {@code code}: código de motor del catálogo de Audi, BMW o Volkswagen, o null. */
	public record EngineOption(String name, Fuel fuel, Integer powerCv, String code) {
	}

	/** {@code source}: catalog | cache | ai | demo | limited (demasiadas consultas) | unavailable (la IA falló). */
	public record EngineSuggestions(List<EngineOption> engines, String source) {
	}

	private final CatalogService catalog;

	private final LocalEngineCatalog local;

	private final AiClient ai;

	private final LookupQuota quota;

	private final JdbcClient jdbc;

	private final JsonMapper jsonMapper;

	private final AppProperties.Engines settings;

	/** Consultas a la IA en curso, por marca/modelo/año: las peticiones del mismo coche esperan a la primera. */
	private final Map<String, CompletableFuture<EngineSuggestions>> inFlight = new ConcurrentHashMap<>();

	public EngineSuggestionService(CatalogService catalog, AiClient ai, LookupQuota quota, JdbcClient jdbc,
			JsonMapper jsonMapper, AppProperties props, LocalEngineCatalog local) {
		this.catalog = catalog;
		this.local = local;
		this.ai = ai;
		this.quota = quota;
		this.jdbc = jdbc;
		this.jsonMapper = jsonMapper;
		this.settings = props.ai().engines();
	}

	public EngineSuggestions suggest(String brandId, String modelId, int year, String clientKey) {
		Brand brand = catalog.brand(brandId).orElseThrow(() -> AppException.notFound("Marca no encontrada"));
		Model model = catalog.model(brandId, modelId).orElseThrow(() -> AppException.notFound("Modelo no encontrado"));
		if (!model.coversYear(year, catalog.currentYear())) {
			throw AppException.badRequest("INVALID_YEAR", "Ese año no está disponible para el " + model.name());
		}

		if (local.covers(brandId)) {
			return new EngineSuggestions(local.options(brandId, modelId, year), "catalog");
		}

		Optional<String> cached = jdbc
			.sql("SELECT engines_json FROM engine_cache WHERE brand_id = :brand AND model_id = :model AND model_year = :year")
			.param("brand", brand.id())
			.param("model", model.id())
			.param("year", year)
			.query(String.class)
			.optional();
		if (cached.isPresent()) {
			return new EngineSuggestions(withoutCodes(parse(jsonMapper, cached.get(), MAX_ENGINES)), "cache");
		}

		Optional<Ticket> acquired = quota.acquire("engines", clientKey);
		if (acquired.isEmpty()) {
			return new EngineSuggestions(List.of(), "limited");
		}
		Ticket ticket = acquired.get();

		// La IA tarda unos segundos: si ya se está preguntando por este mismo coche (otra pestaña, otro usuario, el
		// usuario que vuelve atrás y entra otra vez...) se espera esa respuesta en vez de lanzar otra consulta
		String key = brand.id() + "/" + model.id() + "/" + year;
		CompletableFuture<EngineSuggestions> mine = new CompletableFuture<>();
		CompletableFuture<EngineSuggestions> running = inFlight.putIfAbsent(key, mine);
		if (running != null) {
			quota.refund(ticket);
			return running.exceptionally(ex -> new EngineSuggestions(List.of(), "unavailable")).join();
		}
		try {
			EngineSuggestions result = askAi(brand, model, year, ticket);
			mine.complete(result);
			return result;
		}
		catch (RuntimeException ex) {
			mine.completeExceptionally(ex);
			throw ex;
		}
		finally {
			inFlight.remove(key, mine);
		}
	}

	private EngineSuggestions askAi(Brand brand, Model model, int year, Ticket ticket) {
		try {
			String json = ai.generateJson(new AiJsonRequest(settings.models(), settings.thinkingLevel(), SYSTEM_PROMPT,
					prompt(brand, model, year), SCHEMA, settings.timeout()));
			List<EngineOption> engines = withoutCodes(parse(jsonMapper, json, MAX_ENGINES));
			if (ai.isDemo()) {
				return new EngineSuggestions(engines, "demo");
			}
			if (!engines.isEmpty()) {
				store(brand.id(), model.id(), year, engines);
			}
			return new EngineSuggestions(engines, "ai");
		}
		catch (AiException | JacksonException ex) {
			quota.refund(ticket);
			log.warn("No se pudieron sugerir motorizaciones para {} {} {}: {}", brand.name(), model.name(), year,
					ex.getMessage());
			return new EngineSuggestions(List.of(), "unavailable");
		}
	}

	private static String prompt(Brand brand, Model model, int year) {
		return """
				Selecciona las motorizaciones más habituales en España del %s %s del año %d.
				- Ordénalas de más a menos frecuente. Prioriza las versiones conocidas de esa generación.
				- Evita duplicar acabados o potencias casi iguales. Incluye distintos combustibles si son habituales.
				- Usa el nombre comercial, nunca la cilindrada en cm³ o cc.
				- "name": denominación comercial habitual del motor, SIN la potencia (ej.: "1.6 TDI", \
				"1.2 PureTech", "1.5 dCi", "2.0 TFSI", "E-Tech Full Hybrid", "Eléctrico 58 kWh").
				- "powerCv": potencia en CV.
				- Máximo %d entradas. Si no conoces con seguridad ese modelo y año, devuelve una lista vacía. \
				No inventes versiones.""".formatted(brand.name(), model.name(), year, MAX_ENGINES);
	}

	/** Valida y limpia lo que devuelve la IA: conserva el orden de relevancia y limita a {@code maxEngines}. */
	static List<EngineOption> parse(JsonMapper jsonMapper, String json, int maxEngines) {
		JsonNode root = jsonMapper.readTree(json);
		JsonNode items = root.isArray() ? root : root.path("engines");
		Map<String, EngineOption> unique = new LinkedHashMap<>();
		for (JsonNode item : items) {
			String name = item.path("name").asString("").trim().replaceAll("\\s+", " ");
			if (name.isEmpty() || name.length() > 60) {
				continue;
			}
			Fuel fuel = Fuel.parse(item.path("fuel").asString(null)).orElse(null);
			int power = item.path("powerCv").asInt(0);
			Integer powerCv = power >= 20 && power <= 2000 ? power : null;
			if (powerCv != null) {
				// A veces la IA repite la potencia en el nombre ("1.2 TSI 110"): ya se muestra aparte
				String withoutPower = name.replaceFirst("(?i)\\s*\\(?" + powerCv + "\\s*(cv|ch|hp)?\\)?$", "").trim();
				if (!withoutPower.isEmpty()) {
					name = withoutPower;
				}
			}
			// Algunas respuestas antiguas de la caché traen la cilindrada en centímetros cúbicos.
			name = DISPLACEMENT.matcher(name).replaceAll(match -> {
				int cc = Integer.parseInt(match.group(1));
				return Double.toString(((cc + 50) / 100) / 10.0);
			});
			String code = item.path("code").asString("").trim().replaceAll("\\s+", " ");
			if (code.isEmpty() || code.length() > MAX_CODE_LENGTH || code.equalsIgnoreCase(name)) {
				code = null;
			}
			else {
				// Y a veces el código ("330d M57", "2.0 TDI (BKD)"): también se muestra aparte
				String withoutCode = name.replaceFirst("(?i)\\s*\\(?" + Pattern.quote(code) + "\\)?$", "")
					.trim();
				if (!withoutCode.isEmpty()) {
					name = withoutCode;
				}
			}
			EngineOption option = new EngineOption(name, fuel, powerCv, code);
			String key = name.toLowerCase(Locale.ROOT) + "|" + fuel + "|" + powerCv + "|"
					+ (code == null ? "" : code.toLowerCase(Locale.ROOT));
			unique.putIfAbsent(key, option);
		}
		return unique.values().stream().limit(maxEngines).toList();
	}

	private static List<EngineOption> withoutCodes(List<EngineOption> options) {
		return options.stream().map(e -> new EngineOption(e.name(), e.fuel(), e.powerCv(), null)).distinct().toList();
	}

	private void store(String brandId, String modelId, int year, List<EngineOption> engines) {
		jdbc.sql("""
				INSERT INTO engine_cache (brand_id, model_id, model_year, engines_json, created_at)
				VALUES (:brand, :model, :year, :json, :createdAt)
				ON CONFLICT DO NOTHING""")
			.param("brand", brandId)
			.param("model", modelId)
			.param("year", year)
			.param("json", jsonMapper.writeValueAsString(Map.of("engines", engines)))
			.param("createdAt", java.sql.Timestamp.from(Instant.now()))
			.update();
	}

}
