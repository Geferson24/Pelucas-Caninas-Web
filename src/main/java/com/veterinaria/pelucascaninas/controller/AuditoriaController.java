package com.veterinaria.pelucascaninas.controller;

import com.veterinaria.pelucascaninas.service.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller @RequiredArgsConstructor @RequestMapping("/admin/auditoria")
public class AuditoriaController {
    private final AuditoriaService service;
    @GetMapping
    public String listar(@RequestParam(defaultValue="0") int pagina, Model model) {
        model.addAttribute("seccionAdmin", "auditoria");
        model.addAttribute("pagina", service.listar(pagina));
        return "admin/auditoria";
    }
}
