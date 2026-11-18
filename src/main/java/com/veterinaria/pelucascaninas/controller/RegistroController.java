package com.veterinaria.pelucascaninas.controller;

import com.veterinaria.pelucascaninas.dto.RegistroClienteFormulario;
import com.veterinaria.pelucascaninas.service.FormularioInvalidoException;
import com.veterinaria.pelucascaninas.service.RegistroClienteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/registro")
public class RegistroController {
    private final RegistroClienteService service;

    @InitBinder("formulario")
    public void campos(WebDataBinder binder) {
        binder.setAllowedFields("nombres", "apellidos", "telefono", "correo", "contrasena", "confirmarContrasena");
        for (String campo : new String[]{"nombres", "apellidos", "telefono", "correo"})
            binder.registerCustomEditor(String.class, campo, new StringTrimmerEditor(false));
    }

    @ModelAttribute
    public void pagina(Model model) { model.addAttribute("paginaActiva", "login"); }

    @GetMapping
    public String nuevo(Authentication auth, Model model) {
        if (auth != null && auth.isAuthenticated()) return "redirect:/mi-cuenta";
        model.addAttribute("formulario", new RegistroClienteFormulario());
        return "registro";
    }

    @PostMapping
    public String registrar(Authentication auth,
            @Valid @ModelAttribute("formulario") RegistroClienteFormulario form, BindingResult errors,
            RedirectAttributes redirect) {
        if (auth != null && auth.isAuthenticated()) return "redirect:/mi-cuenta";
        if (!errors.hasErrors()) {
            try {
                service.registrar(form);
                redirect.addFlashAttribute("cuentaCreada", true);
                return "redirect:/login";
            } catch (FormularioInvalidoException ex) {
                errors.rejectValue(ex.getCampo(), "invalido", ex.getMessage());
            } catch (DataIntegrityViolationException ex) {
                // También cubre dos registros simultáneos del mismo correo.
                errors.reject("registro", "No se pudo crear la cuenta. El correo puede estar registrado; revisa los datos o inicia sesión.");
            }
        }
        // Las contraseñas nunca se vuelven a renderizar, tampoco al fallar la validación.
        form.setContrasena(null);
        form.setConfirmarContrasena(null);
        return "registro";
    }
}
