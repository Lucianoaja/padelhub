package com.padelhub.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Sets the title and description shown at the top of Swagger UI.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI padelHubOpenApi() {
        Info info = new Info()
                .title("PadelHub API")
                .version("1.0")
                .description("Management system for a padel club: members, courts, bookings, "
                        + "lessons, payments, coach payouts and reminders.");
        return new OpenAPI().info(info);
    }
}
