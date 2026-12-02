package com.veterinaria.pelucascaninas.security;

import com.veterinaria.pelucascaninas.service.CuentaGoogleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Convierte el inicio de sesión de Google en una sesión normal de la aplicación
 * (UsuarioAutenticado con ROLE_CLIENTE), de modo que el resto del sistema no cambia.
 */
@Component
@RequiredArgsConstructor
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {
    private final CuentaGoogleService cuentas;
    private final SecurityContextRepository repositorio = new HttpSessionSecurityContextRepository();

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication autenticacion) throws IOException {
        try {
            if (!(autenticacion.getPrincipal() instanceof OidcUser google))
                throw new CuentaGoogleService.AccesoGoogleException("Respuesta de Google no válida.");
            var usuario = cuentas.iniciar(google.getSubject(), google.getEmail(),
                    Boolean.TRUE.equals(google.getEmailVerified()), google.getFullName());
            var principal = new UsuarioAutenticado(usuario);
            if (!principal.isEnabled())
                throw new CuentaGoogleService.AccesoGoogleException("Cuenta desactivada.");
            var contexto = SecurityContextHolder.createEmptyContext();
            contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    principal, null, principal.getAuthorities()));
            SecurityContextHolder.setContext(contexto);
            repositorio.saveContext(contexto, request, response);
            response.sendRedirect(request.getContextPath() + "/mi-cuenta");
        } catch (RuntimeException ex) {
            SecurityContextHolder.clearContext();
            var sesion = request.getSession(false);
            if (sesion != null) sesion.invalidate();
            response.sendRedirect(request.getContextPath() + "/login?google");
        }
    }
}
