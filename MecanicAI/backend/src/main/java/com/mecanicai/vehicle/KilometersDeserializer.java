package com.mecanicai.vehicle;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** Impide que Jackson trunque lecturas decimales antes de la validación del rango. */
public class KilometersDeserializer extends ValueDeserializer<Integer> {

	@Override
	public Integer deserialize(JsonParser parser, DeserializationContext context) {
		if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
			return context.reportInputMismatch(Integer.class, "Los kilómetros deben ser un número entero.");
		}
		return parser.getIntValue();
	}

}
