package com.learning.ExpenseTracker.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI expenseTrackerOpenAPI() {

        return new OpenAPI()

                .info(new Info()
                        .title("Expense Tracker API")
                        .description("REST API for managing daily expenses. "
                                + "Call POST /auth/login, then click 'Authorize' and paste the token "
                                + "(without the 'Bearer ' prefix).")
                        .version("1.0")
                        .contact(new Contact().name("Archana Chelmila"))
                )

                .externalDocs(new ExternalDocumentation()
                        .description("GitHub Repository")
                        .url("https://github.com/archanahuman/expense-tracker-api"))

                // JWT bearer security applies globally; /auth endpoints opt out via @SecurityRequirements
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))

                .components(new Components()
                        .addSecuritySchemes(
                                SECURITY_SCHEME_NAME,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                        )
                );
    }
}
