package com.mesatech.bff.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.*;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${app.security.entra.tenant-id}")
    private String tenantId;

    @Value("${app.security.entra.issuer-uri}")
    private String issuerUri;

    @Value("${app.security.entra.jwk-set-uri}")
    private String jwkSetUri;

    @Value("${app.security.entra.audience}")
    private String expectedAudience;

    @Value("${app.cors.allowed-origins:http://localhost:3000}")
    private String allowedOrigins;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/v1/me").authenticated()

                        // Catálogo: lectura para todos los roles autenticados; escritura solo ADMINISTRADOR
                        .requestMatchers(HttpMethod.GET, "/v1/catalogo", "/v1/catalogo/categorias", "/v1/catalogo/prioridades")
                        .hasAnyRole("CLIENTE", "OPERADOR", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/v1/catalogo/auditoria-prioridades")
                        .hasAnyRole("OPERADOR", "ADMINISTRADOR")
                        .requestMatchers("/v1/catalogo/**").hasRole("ADMINISTRADOR")

                        // Solicitudes: categorías locales y creación/mis solicitudes para todos; gestión global solo OPERADOR/ADMIN
                        .requestMatchers(HttpMethod.GET, "/v1/solicitudes/categorias-locales")
                        .hasAnyRole("CLIENTE", "OPERADOR", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST, "/v1/solicitudes")
                        .hasAnyRole("CLIENTE", "OPERADOR", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/v1/solicitudes/mias", "/v2/solicitudes/mias")
                        .hasAnyRole("CLIENTE", "OPERADOR", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/v1/solicitudes", "/v2/solicitudes",
                                "/v1/solicitudes/seguimiento", "/v1/solicitudes/historial-estados")
                        .hasAnyRole("OPERADOR", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PATCH, "/v1/solicitudes/*/estado")
                        .hasAnyRole("OPERADOR", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PUT, "/v1/solicitudes/*/estado")
                        .hasAnyRole("OPERADOR", "ADMINISTRADOR")

                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                );

        return http.build();
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();

        OAuth2TokenValidator<Jwt> timestampValidator = new JwtTimestampValidator();
        OAuth2TokenValidator<Jwt> issuerValidator = jwt -> {
            String iss = jwt.getIssuer() != null ? jwt.getIssuer().toString() : "";
            String v2Issuer = "https://login.microsoftonline.com/" + tenantId + "/v2.0";
            String v1Issuer = "https://sts.windows.net/" + tenantId + "/";
            if (iss.equals(issuerUri) || iss.equals(v2Issuer) || iss.equals(v1Issuer)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Issuer JWT no autorizado: " + iss, null)
            );
        };

        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> {
            List<String> audiences = jwt.getAudience();
            String bareAudience = expectedAudience.startsWith("api://")
                    ? expectedAudience.substring("api://".length())
                    : expectedAudience;
            String prefixedAudience = expectedAudience.startsWith("api://")
                    ? expectedAudience
                    : "api://" + expectedAudience;

            if (audiences != null && (audiences.contains(expectedAudience)
                    || audiences.contains(bareAudience)
                    || audiences.contains(prefixedAudience))) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Audience JWT no coincide con la API protegida", null)
            );
        };

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                timestampValidator,
                issuerValidator,
                audienceValidator
        ));
        return decoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> authorities = new ArrayList<>();

            // Extraer App Roles de Microsoft Entra ID (claim "roles")
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles != null) {
                for (String role : roles) {
                    String normalized = role.trim().toUpperCase(Locale.ROOT);
                    if (!normalized.startsWith("ROLE_")) {
                        normalized = "ROLE_" + normalized;
                    }
                    authorities.add(new SimpleGrantedAuthority(normalized));
                }
            }

            // Extraer Scopes delegados (claim "scp")
            String scp = jwt.getClaimAsString("scp");
            if (scp != null && !scp.isBlank()) {
                for (String scope : scp.split("\\s+")) {
                    authorities.add(new SimpleGrantedAuthority("SCOPE_" + scope.trim()));
                }
            }

            return authorities;
        });
        return converter;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("Content-Type"));
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
