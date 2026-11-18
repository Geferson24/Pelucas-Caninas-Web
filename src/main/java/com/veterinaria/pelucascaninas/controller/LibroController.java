package com.veterinaria.pelucascaninas.controller;
import com.veterinaria.pelucascaninas.dto.ReclamoClienteFormulario;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import com.veterinaria.pelucascaninas.service.*;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
@Controller @RequiredArgsConstructor
public class LibroController {
    private final ReclamosClienteService reclamos;
    @GetMapping("/libro-reclamaciones") public String formulario(HttpSession sesion,Model model) {
        String token=UUID.randomUUID().toString();sesion.setAttribute("reclamoToken",token);
        var f=new ReclamoClienteFormulario();f.setToken(token);model.addAttribute("formulario",f);return "libro";
    }
    @PostMapping("/libro-reclamaciones") public String enviar(@AuthenticationPrincipal UsuarioAutenticado usuario,
            @Valid @ModelAttribute("formulario") ReclamoClienteFormulario f,BindingResult errores,HttpSession sesion,Model model,RedirectAttributes flash) {
        synchronized(sesion) {
            if(f.getToken()!=null && f.getToken().equals(sesion.getAttribute("ultimoReclamoToken"))) {
                flash.addFlashAttribute("numeroReclamo",sesion.getAttribute("ultimoReclamoId"));return "redirect:/libro-reclamaciones";
            }
            if(f.getToken()==null || !f.getToken().equals(sesion.getAttribute("reclamoToken")))
                errores.reject("token","El formulario venció. Recarga la página antes de enviarlo.");
            if(!errores.hasErrors()) {
                Integer uid=usuario!=null && usuario.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_CLIENTE")) ? usuario.getId():null;
                try {
                    Integer id=reclamos.enviar(uid,f);sesion.removeAttribute("reclamoToken");sesion.setAttribute("ultimoReclamoToken",f.getToken());sesion.setAttribute("ultimoReclamoId",id);
                    flash.addFlashAttribute("numeroReclamo",id);return "redirect:/libro-reclamaciones";
                } catch(FormularioInvalidoException ex) { errores.reject("perfil",ex.getMessage()); }
            }
            return "libro";
        }
    }
}
