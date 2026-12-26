package com.acciora.infrastructure.configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.PropertyNamingStrategies;

import java.util.LinkedHashMap;

@Configuration
public class OpenApiConfiguration {

	@Bean
	OpenAPI accioraOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Acciora API")
						.version("v0")
						.description("Real-time food delivery orchestration API."))
				.components(new Components().addSecuritySchemes("bearer-jwt",
						new SecurityScheme()
								.type(SecurityScheme.Type.HTTP)
								.scheme("bearer")
								.bearerFormat("JWT")))
				.addSecurityItem(new SecurityRequirement().addList("bearer-jwt"));
	}

	@Bean
	OpenApiCustomizer documentJsonPropertyNames() {
		return api -> {
			if (api.getComponents() == null || api.getComponents().getSchemas() == null) {
				return;
			}
			// Springdoc's schema mapper does not inherit the application's Jackson 3 naming strategy.
			var naming = new PropertyNamingStrategies.SnakeCaseStrategy();
			api.getComponents().getSchemas().values().forEach(rawSchema -> {
				Schema<?> schema = rawSchema;
				if (schema.getProperties() != null) {
					var properties = new LinkedHashMap<String, Schema>();
					schema.getProperties().forEach((name, value) ->
							properties.put(naming.nameForField(null, null, name), value));
					schema.setProperties(properties);
				}
				if (schema.getRequired() != null) {
					schema.setRequired(schema.getRequired().stream()
							.map(name -> naming.nameForField(null, null, name)).toList());
				}
			});
		};
	}

}
