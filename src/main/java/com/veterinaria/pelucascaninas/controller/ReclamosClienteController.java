package com.veterinaria.pelucascaninas.controller;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import com.veterinaria.pelucascaninas.service.ReclamosClienteService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
@Controller @RequiredArgsConstructor @RequestMapping("/mi-cuenta/reclamos")
public class ReclamosClienteController {
    private final ReclamosClienteService reclamos;
    @ModelAttribute public void seccion(Model m) { m.addAttribute("seccionCuenta","reclamos"); }
    @GetMapping public String lista(@AuthenticationPrincipal UsuarioAutenticado u,Model m) {
        m.addAttribute("reclamos",reclamos.listar(u.getId()));return "cuenta/reclamos";
    }
    @GetMapping("/{id}") public String detalle(@AuthenticationPrincipal UsuarioAutenticado u,@PathVariable Integer id,Model m) {
        m.addAttribute("reclamo",reclamos.propio(u.getId(),id));return "cuenta/reclamo-detalle";
    }
}
