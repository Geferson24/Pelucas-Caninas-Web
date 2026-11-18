package com.veterinaria.pelucascaninas.config;

import com.veterinaria.pelucascaninas.security.SesionVigenteFilter;
import com.veterinaria.pelucascaninas.security.LimiteIntentosLogin;
import com.veterinaria.pelucascaninas.security.LimiteLoginFilter;
import com.veterinaria.pelucascaninas.service.ContrasenaService;
import com.veterinaria.pelucascaninas.service.UsuarioDetallesService;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SeguridadConfig {
        @Bean
        public DaoAuthenticationProvider autenticacion(UsuarioDetallesService usuarios, ContrasenaService contrasenas) {
                var provider = new DaoAuthenticationProvider(usuarios);
                provider.setPasswordEncoder(contrasenas);
                provider.setUserDetailsPasswordService(usuarios);
                return provider;
        }

        @Bean
        public SecurityFilterChain seguridad(HttpSecurity http, DaoAuthenticationProvider autenticacion,
                        UsuarioDetallesService usuarios, LimiteIntentosLogin limite) throws Exception {
                http.authenticationProvider(autenticacion)
                                .authorizeHttpRequests(auth -> auth
                                                .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD)
                                                .permitAll()
                                                .requestMatchers("/admin", "/admin/**").hasRole("ADMIN")
                                                .requestMatchers("/mi-cuenta").authenticated()
                                                .requestMatchers("/mi-cuenta/**").hasRole("CLIENTE")
                                                .requestMatchers("/registro").permitAll()
                                                .requestMatchers(HttpMethod.GET, "/", "/login", "/productos",
                                                                "/servicios", "/nosotros",
                                                                "/contacto", "/libro-reclamaciones",
                                                                "/politica-privacidad", "/terminos",
                                                                "/css/**", "/js/**", "/img/**", "/favicon.ico")
                                                .permitAll()
                                                // Las rutas inexistentes mantienen el 404; Actuator no queda expuesto.
                                                .requestMatchers("/actuator", "/actuator/**").hasRole("ADMIN")
                                                .anyRequest().permitAll())
                                .formLogin(login -> login.loginPage("/login").loginProcessingUrl("/login")
                                                .failureHandler((request, response, ex) -> {
                                                        limite.fallo(request.getParameter("username"),
                                                                        request.getRemoteAddr());
                                                        response.sendRedirect(request.getContextPath() + (limite
                                                                        .bloqueado(request.getParameter("username"),
                                                                                        request.getRemoteAddr())
                                                                                                        ? "/login?espera"
                                                                                                        : "/login?error"));
                                                }).successHandler((request, response, auth) -> {
                                                        limite.exito(request.getParameter("username"));
                                                        response.sendRedirect(request.getContextPath() + "/mi-cuenta");
                                                })
                                                .permitAll())
                                .logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/login?logout")
                                                .invalidateHttpSession(true).clearAuthentication(true)
                                                .deleteCookies("JSESSIONID").permitAll())
                                .addFilterBefore(new SesionVigenteFilter(usuarios), AuthorizationFilter.class);
                http.addFilterBefore(new LimiteLoginFilter(limite),
                                org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class);
                // CSRF, renovación del identificador de sesión y cabeceras seguras permanecen
                // habilitados.
                return http.build();
        }
}
