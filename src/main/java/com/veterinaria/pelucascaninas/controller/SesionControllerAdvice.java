package com.veterinaria.pelucascaninas.controller;

import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@ControllerAdvice
@RequiredArgsConstructor
public class SesionControllerAdvice {
    private final ObjectProvider<ClientRegistrationRepository> clientesOAuth;

    /** El botón de Google solo aparece si hay credenciales configuradas. */
    @ModelAttribute("googleHabilitado")
    public boolean googleHabilitado() {
        return clientesOAuth.getIfAvailable() != null;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.CONTENT_TOO_LARGE)
    public String fotoDemasiadoGrande(Authentication autenticacion, Model model) {
        sesion(autenticacion, null, model);
        return "error/413";
    }

    @ModelAttribute
    public void sesion(Authentication autenticacion, CsrfToken csrf, Model model) {
        // Thymeleaf puede enviar parte de una página larga antes de llegar al formulario.
        // Materializar el token aquí crea la sesión antes de comprometer la respuesta.
        if (csrf != null) csrf.getToken();
        boolean iniciada = autenticacion != null && autenticacion.getPrincipal() instanceof UsuarioAutenticado;
        model.addAttribute("sesionIniciada", iniciada);
        model.addAttribute("sesionAdmin", iniciada && autenticacion.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
        if (iniciada) model.addAttribute("nombreSesion", ((UsuarioAutenticado) autenticacion.getPrincipal()).getNombre());
    }
}
