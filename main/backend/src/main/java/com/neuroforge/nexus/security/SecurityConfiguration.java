package com.neuroforge.nexus.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtFilter,
            ObjectMapper objectMapper,
            @Value("${app.monitoring.prometheus-token:}") String prometheusMetricsToken
    ) throws Exception {

        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) ->
                                writeError(response, objectMapper, 401,
                                        "Authentication required."))
                        .accessDeniedHandler((request, response, exception) ->
                                writeError(response, objectMapper, 403,
                                        "You do not have permission to perform this action."))
                )
                .authorizeHttpRequests(authorize -> authorize

                        .requestMatchers("/api/auth/**").permitAll()

                        // Health is public but returns status only. Prometheus requires either the
                        // dedicated bearer token or a trusted private Docker monitoring address.
                        .requestMatchers("/actuator/health", "/actuator/health/**")
                        .permitAll()
                        .requestMatchers("/actuator/prometheus")
                        .access((authentication, context) -> {
                            String authorization = context.getRequest().getHeader("Authorization");
                            boolean tokenMatches = prometheusMetricsToken != null
                                    && !prometheusMetricsToken.isBlank()
                                    && authorization != null
                                    && authorization.startsWith("Bearer ")
                                    && MessageDigest.isEqual(
                                            authorization.substring(7).getBytes(StandardCharsets.UTF_8),
                                            prometheusMetricsToken.getBytes(StandardCharsets.UTF_8)
                                    );
                            boolean trustedMonitoringNetwork = new IpAddressMatcher("172.16.0.0/12")
                                    .matches(context.getRequest());
                            return new AuthorizationDecision(tokenMatches || trustedMonitoringNetwork);
                        })

                        // Monitoring Center is a read-only operational view available to all workspace roles.
                        .requestMatchers(HttpMethod.GET, "/api/monitoring/**")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER", "DEVELOPER", "TESTER", "DEVOPS_ENGINEER")

                        .requestMatchers("/api/admin/**").hasRole("ADMIN")

                        .requestMatchers(HttpMethod.POST, "/api/projects")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.POST, "/api/projects/*/ci/provision")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.PUT, "/api/projects/*/manager")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/manager")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.PUT, "/api/projects/*")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/status")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.DELETE, "/api/projects/*")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/acknowledge")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/assignment-response")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.POST, "/api/projects/*/members")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.DELETE, "/api/projects/*/members/*")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.POST, "/api/tasks")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.PUT, "/api/tasks/*")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.PUT, "/api/tasks/*/assignee")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.DELETE, "/api/tasks/*")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.PATCH, "/api/tasks/*/response")
                        .hasRole("DEVELOPER")

                        .requestMatchers(HttpMethod.POST, "/api/tasks/*/assignment-response")
                        .hasRole("DEVELOPER")

                        .requestMatchers(HttpMethod.PATCH, "/api/tasks/*/status")
                        .hasAnyRole("PROJECT_MANAGER", "DEVELOPER")

                        .requestMatchers(HttpMethod.POST, "/api/sprints")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.PUT, "/api/sprints/*")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.PATCH, "/api/sprints/*/status")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.DELETE, "/api/sprints/*")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.POST, "/api/sprints/*/tasks")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.DELETE, "/api/sprints/*/tasks/*")
                        .hasRole("PROJECT_MANAGER")

                        .requestMatchers(HttpMethod.GET, "/api/sprints/**")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER", "DEVELOPER")

                        .requestMatchers("/api/developers")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER")

                        // SonarCloud quality metrics are visible to all five workspace roles.
                        // The service scopes results through ProjectService.visibleProjects().
                        .requestMatchers(HttpMethod.GET, "/api/quality/sonar")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER", "DEVELOPER", "TESTER", "DEVOPS_ENGINEER")

                        // CI/CD integration endpoints.
                        // The controller independently validates X-CICD-SECRET.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/cicd/builds/start",
                                "/api/cicd/builds/complete"
                        ).permitAll()

                        // CI/CD dashboard access.
                        .requestMatchers(HttpMethod.GET, "/api/cicd/builds/**")
                        .hasAnyRole("ADMIN", "DEVOPS_ENGINEER")

                        // Delivery telemetry is posted only by managed workflows using the repository secret.
                        .requestMatchers(HttpMethod.POST, "/api/cicd/delivery/stages", "/api/cicd/delivery/deployments")
                        .permitAll()

                        .requestMatchers(HttpMethod.GET, "/api/cicd/delivery/**")
                        .hasAnyRole("ADMIN", "PROJECT_MANAGER", "DEVELOPER", "TESTER", "DEVOPS_ENGINEER")

                        .requestMatchers(HttpMethod.POST, "/api/cicd/delivery/releases")
                        .hasRole("DEVELOPER")

                        .requestMatchers(HttpMethod.POST, "/api/cicd/delivery/releases/*/rollback")
                        .hasRole("DEVELOPER")

                        .requestMatchers(HttpMethod.POST, "/api/cicd/delivery/projects/*/deploy")
                        .hasRole("DEVELOPER")

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/cicd/github/verify",
                                "/api/cicd/github/provision"
                        ).hasRole("ADMIN")

                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origin}") String allowedOrigin
    ) {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of(allowedOrigin));

        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        );

        configuration.setAllowedHeaders(
                List.of("Authorization", "Content-Type")
        );

        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/api/**", configuration);
        // Allow the deployed Angular dashboard to read the public, status-only
        // Actuator health endpoint from the configured frontend origin.
        source.registerCorsConfiguration("/actuator/**", configuration);

        return source;
    }

    private static void writeError(
            HttpServletResponse response,
            ObjectMapper mapper,
            int status,
            String message
    ) throws java.io.IOException {

        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        mapper.writeValue(
                response.getOutputStream(),
                Map.of("message", message)
        );
    }
}