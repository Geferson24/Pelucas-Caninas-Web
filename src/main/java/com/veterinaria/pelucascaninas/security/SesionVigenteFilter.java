package com.veterinaria.pelucascaninas.security;

import com.veterinaria.pelucascaninas.service.UsuarioDetallesService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Revoca sesiones si se elimina/desactiva la cuenta o cambian el rol, correo o
 * contraseña.
 */
@RequiredArgsConstructor
public class SesionVigenteFilter extends OncePerRequestFilter {
    private final UsuarioDetallesService usuarios;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getServletPath().matches("/(css|js|img|webjars)/.*");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado usuario
                && !usuarios.sesionVigente(usuario)) {
            new SecurityContextLogoutHandler().logout(request, response, auth);
            response.sendRedirect(request.getContextPath() + "/login?sesion");
            return;
        }
        chain.doFilter(request, response);
    }
}
