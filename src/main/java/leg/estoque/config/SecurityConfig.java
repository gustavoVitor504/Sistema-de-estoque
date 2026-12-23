package leg.estoque.config;

import leg.estoque.security.JwtUserConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http , JwtUserConverter jwtUserConverter) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(
                        s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST,
                                "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/users").permitAll()
                        .requestMatchers(
                                "/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/users/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/produtos/**").authenticated()
                        .requestMatchers(
                                "/api/produtos/**").hasAnyRole("FUNC", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/pedidos/**").hasAnyRole("FUNC", "ADMIN")
                        .requestMatchers(HttpMethod.POST,
                                "/api/pedidos/**").hasAnyRole("FUNC", "ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/pedidos/**").hasAnyRole("FUNC", "ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/financeiro/**").hasAnyRole("FUNC", "ADMIN")
                        .requestMatchers(
                                "/api/notas_fiscais/**").hasAnyRole("FUNC", "ADMIN")
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtUserConverter)));

        return http.build();
    }
}
