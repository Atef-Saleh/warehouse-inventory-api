package io.github.atefsaleh.inventory.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * OpenAPI document served at /v3/api-docs, with Swagger UI at /swagger-ui.html.
 * Declares the Bearer JWT scheme so the "Authorize" button in Swagger UI works.
 */
@Configuration
public class OpenApiConfig {

    static final String BEARER = "bearerAuth";

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Warehouse Inventory API")
                        .version("1.0")
                        .description("Manage warehouses, products and stock movements. "
                                + "Register, log in, then click Authorize and paste the access token."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                // Applies to every endpoint; AuthController opts out with an empty @SecurityRequirements.
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
