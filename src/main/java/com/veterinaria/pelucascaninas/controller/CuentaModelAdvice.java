package com.veterinaria.pelucascaninas.controller;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import com.veterinaria.pelucascaninas.service.CuentaClienteService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
@ControllerAdvice(assignableTypes={CuentaController.class,PedidosClienteController.class,ReclamosClienteController.class,SeguridadCuentaController.class})
@RequiredArgsConstructor
public class CuentaModelAdvice {
    private final CuentaClienteService cuenta;
    @ModelAttribute
    public void contexto(@AuthenticationPrincipal UsuarioAutenticado sesion, Model model) {
        if (sesion.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) return;
        var datos = cuenta.datos(sesion.getId());
        model.addAttribute("nombreCuenta", datos.nombre()); model.addAttribute("correoCuenta", datos.correo());
        model.addAttribute("perfilCompleto", datos.perfilCompleto());
        model.addAttribute("cuentaGoogle", datos.cuentaGoogle());
        model.addAttribute("ahora", LocalDateTime.now());
        model.addAttribute("seccionCuenta", "resumen");
    }

}
