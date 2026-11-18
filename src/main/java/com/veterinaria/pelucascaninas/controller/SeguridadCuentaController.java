package com.veterinaria.pelucascaninas.controller;

import com.veterinaria.pelucascaninas.dto.CambioContrasenaFormulario;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import com.veterinaria.pelucascaninas.service.*;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller @RequiredArgsConstructor @RequestMapping("/mi-cuenta/seguridad")
public class SeguridadCuentaController {
    private final CambioContrasenaService service;
    @ModelAttribute public void seccion(Model model) { model.addAttribute("seccionCuenta", "seguridad"); }
    @GetMapping public String formulario(Model model) {
        model.addAttribute("formulario", new CambioContrasenaFormulario());
        return "cuenta/seguridad";
    }
    @PostMapping public String cambiar(@AuthenticationPrincipal UsuarioAutenticado actor,
            @Valid @ModelAttribute("formulario") CambioContrasenaFormulario form, BindingResult errors,
            Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        if (!errors.hasErrors()) {
            try {
                service.cambiar(actor, form);
                new SecurityContextLogoutHandler().logout(request, response, auth);
                return "redirect:/login?claveActualizada";
            } catch (FormularioInvalidoException ex) { errors.rejectValue(ex.getCampo(), "invalido", ex.getMessage()); }
        }
        form.setActual(null); form.setNueva(null); form.setConfirmacion(null);
        return "cuenta/seguridad";
    }
}
