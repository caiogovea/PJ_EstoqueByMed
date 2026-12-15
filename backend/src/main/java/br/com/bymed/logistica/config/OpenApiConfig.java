package br.com.bymed.logistica.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configura os componentes e integrações relacionados a `OpenApiConfig`.
 */
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI bymedOpenAPI() {
        return new OpenAPI().info(new Info()
            .title("byMED Logística API")
            .version("1.0.0")
            .description("Use POST /api/v1/auth/login primeiro. Os cookies JSESSIONID e XSRF-TOKEN serão salvos automaticamente.")
            .contact(new Contact().name("Equipe byMED")));
    }
}
