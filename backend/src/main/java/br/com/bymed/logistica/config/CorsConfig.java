
package br.com.bymed.logistica.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Configura os componentes e integrações relacionados a `CorsConfig`.
 */
@Configuration
public class CorsConfig {
    private static final String PRODUCTION_FRONTEND_ORIGIN = "https://pjestoquebymed.vercel.app";

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        String normalizedFrontendUrl = frontendUrl.trim().replaceAll("/+$", "");
        Set<String> allowedOrigins = new LinkedHashSet<>();
        allowedOrigins.add(PRODUCTION_FRONTEND_ORIGIN);
        if (!isLoopbackOrigin(normalizedFrontendUrl)) {
            allowedOrigins.add(normalizedFrontendUrl);
        }

        configuration.setAllowedOrigins(List.copyOf(allowedOrigins));

        configuration.setAllowedMethods(List.of(
            "GET", "POST", "PUT", "PATCH",
            "DELETE", "OPTIONS"
        ));

        configuration.setAllowedHeaders(List.of(
            "Authorization",
            "Content-Type",
            "X-XSRF-TOKEN",
            "X-Requested-With"
        ));

        configuration.setExposedHeaders(List.of("Location"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    private boolean isLoopbackOrigin(String origin) {
        return origin.matches("^https?://(localhost|127\\.0\\.0\\.1|\\[::1\\])(:\\d+)?$");
    }
}
