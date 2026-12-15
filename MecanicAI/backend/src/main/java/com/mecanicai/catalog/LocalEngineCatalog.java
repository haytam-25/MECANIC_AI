package com.mecanicai.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mecanicai.catalog.EngineSuggestionService.EngineOption;
import com.mecanicai.vehicle.Fuel;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
class LocalEngineCatalog {

	@JsonIgnoreProperties("sources")
	private record Version(String name, Fuel fuel, int powerCv, String code, int start, int end) {
	}

	private record Key(String brand, String model, int year) {
	}

	private final Set<String> brands;
	private final Map<Key, List<EngineOption>> index = new HashMap<>();

	LocalEngineCatalog(JsonMapper mapper) throws IOException {
		try (InputStream in = new ClassPathResource("catalog/engines.json").getInputStream()) {
			Map<String, Map<String, List<Version>>> data = mapper.readValue(in, new TypeReference<>() {});
			brands = Set.copyOf(data.keySet());
			data.forEach((brand, models) -> models.forEach((model, versions) -> {
				for (Version v : versions) {
					EngineOption option = new EngineOption(v.name(), v.fuel(), v.powerCv(), v.code());
					for (int year = v.start(); year <= v.end(); year++) {
						index.computeIfAbsent(new Key(brand, model, year), k -> new ArrayList<>()).add(option);
					}
				}
			}));
		}
		// Conservar el orden de prioridad de engines.json para cada año.
		index.replaceAll((key, entries) -> List.copyOf(entries));
	}

	boolean covers(String brand) {
		return brands.contains(brand);
	}

	List<EngineOption> options(String brand, String model, int year) {
		return index.getOrDefault(new Key(brand, model, year), List.of());
	}
}
