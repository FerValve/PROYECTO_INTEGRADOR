package com.aisa.almacenapi.config;

import com.aisa.almacenapi.security.JsonErrorWriter;
import com.aisa.almacenapi.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CorsConfigurationSource corsConfigurationSource;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/kardex", "/api/kardex/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/reportes", "/api/reportes/**").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/api/dashboard")
                        .hasAnyRole("ADMINISTRADOR", "ALMACENERO")
                        .requestMatchers(HttpMethod.POST, "/api/chat")
                        .hasAnyRole("ADMINISTRADOR", "ALMACENERO")
                        .requestMatchers(HttpMethod.POST,
                                "/api/inventario/saldo-inicial",
                                "/api/inventario/movimientos/*/anular")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET,
                                "/api/inventario/**", "/api/existencias", "/api/existencias/**")
                        .hasAnyRole("ADMINISTRADOR", "ALMACENERO")
                        .requestMatchers(HttpMethod.POST,
                                "/api/inventario/ingresos", "/api/inventario/salidas")
                        .hasAnyRole("ADMINISTRADOR", "ALMACENERO")
                        .requestMatchers("/api/inventario/**", "/api/existencias", "/api/existencias/**")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET,
                                "/api/categorias", "/api/categorias/**",
                                "/api/productos", "/api/productos/**",
                                "/api/proveedores", "/api/proveedores/**")
                        .hasAnyRole("ADMINISTRADOR", "ALMACENERO")
                        .requestMatchers(HttpMethod.GET,
                                "/api/unidades-medida", "/api/unidades-medida/**")
                        .hasAnyRole("ADMINISTRADOR", "ALMACENERO")
                        .requestMatchers(HttpMethod.POST,
                                "/api/unidades-medida", "/api/unidades-medida/**")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/unidades-medida", "/api/unidades-medida/**")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(
                                "/api/categorias", "/api/categorias/**",
                                "/api/productos", "/api/productos/**",
                                "/api/proveedores", "/api/proveedores/**")
                        .hasRole("ADMINISTRADOR")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            String message = (String) request.getAttribute("jwtError");
                            if (message == null) {
                                message = "Autenticación requerida o token inválido";
                            }
                            JsonErrorWriter.write(response, 401, "Unauthorized", message, request.getRequestURI());
                        })
                        .accessDeniedHandler((request, response, denied) -> JsonErrorWriter.write(
                                response, 403, "Forbidden", "No tienes permisos para acceder a este recurso",
                                request.getRequestURI())))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
