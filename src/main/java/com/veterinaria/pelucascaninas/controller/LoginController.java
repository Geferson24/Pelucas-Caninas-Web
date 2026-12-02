package com.veterinaria.pelucascaninas.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.Map;

@Controller
public class LoginController {
    @GetMapping("/login")
    public String login(Authentication autenticacion, @RequestParam Map<String, String> parametros, Model model) {
        if (autenticacion != null && autenticacion.isAuthenticated()) return "redirect:/mi-cuenta";
        model.addAttribute("paginaActiva", "login");
        model.addAttribute("errorLogin", parametros.containsKey("error"));
        model.addAttribute("sesionCerrada", parametros.containsKey("logout"));
        model.addAttribute("sesionRevocada", parametros.containsKey("sesion"));
        model.addAttribute("errorGoogle", parametros.containsKey("google"));
        model.addAttribute("esperaLogin", parametros.containsKey("espera"));
        model.addAttribute("claveActualizada", parametros.containsKey("claveActualizada"));
        return "login";
    }

}
