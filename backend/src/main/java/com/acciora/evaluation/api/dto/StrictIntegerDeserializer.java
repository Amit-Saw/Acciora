package com.acciora.evaluation.api.dto;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdDeserializer;

/** Prevent count/capacity truncation through JSON's floating-point coercion. */
public class StrictIntegerDeserializer extends StdDeserializer<Integer> {

	public StrictIntegerDeserializer() {
		super(Integer.class);
	}

	@Override
	public Integer deserialize(JsonParser parser, DeserializationContext context) {
		if (parser.currentToken() != JsonToken.VALUE_NUMBER_INT) {
			return context.reportInputMismatch(Integer.class, "Expected an integer.");
		}
		return parser.getIntValue();
	}
}
