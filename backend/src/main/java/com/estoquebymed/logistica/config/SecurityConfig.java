
package br.com.bymed.logistica.config;

import br.com.bymed.logistica.security.WorkspaceOidcUserService;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final WorkspaceOidcUserService oidcUserService;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    public SecurityConfig(
            WorkspaceOidcUserService oidcUserService
    ) {
        this.oidcUserService = oidcUserService;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http
            .cors(Customizer.withDefaults())

            .csrf(csrf -> csrf
                .csrfTokenRepository(
                    CookieCsrfTokenRepository.withHttpOnlyFalse()
                )
                .csrfTokenRequestHandler(
                    new CsrfTokenRequestAttributeHandler()
                )
            )

            .authorizeHttpRequests(auth -> auth

                .requestMatchers("/api/v1/health").permitAll()

                .requestMatchers(
                    "/oauth2/**",
                    "/login/**",
                    "/error"
                ).permitAll()

                .anyRequest().authenticated()
            )

            .oauth2Login(oauth2 -> oauth2

                .userInfoEndpoint(userInfo -> userInfo
                    .oidcUserService(oidcUserService)
                )

                .successHandler((request, response, authentication) ->
                    response.sendRedirect(frontendUrl)
                )
            )

            .logout(logout -> logout

                .logoutUrl("/api/v1/auth/logout")

                .invalidateHttpSession(true)

                .clearAuthentication(true)

                .deleteCookies(
                    "JSESSIONID",
                    "XSRF-TOKEN"
                )

                .logoutSuccessHandler(
                    (request, response, authentication) ->
                        response.setStatus(
                            HttpServletResponse.SC_NO_CONTENT
                        )
                )
            );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
