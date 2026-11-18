package com.veterinaria.pelucascaninas.controller;
import com.veterinaria.pelucascaninas.dto.PedidoClienteFormulario;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import com.veterinaria.pelucascaninas.service.*;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
@Controller @RequiredArgsConstructor @RequestMapping("/mi-cuenta/pedidos")
public class PedidosClienteController {
    private final PedidosClienteService pedidos;
    private final CuentaClienteService cuenta;
    @ModelAttribute public void seccion(@AuthenticationPrincipal UsuarioAutenticado u,Model model) { model.addAttribute("seccionCuenta","pedidos"); model.addAttribute("contacto",cuenta.perfil(u.getId())); }
    @GetMapping public String lista(@AuthenticationPrincipal UsuarioAutenticado u,Model m) {
        m.addAttribute("pedidos",pedidos.listar(u.getId()));return "cuenta/pedidos";
    }
    @GetMapping("/nuevo") public String nuevo(@AuthenticationPrincipal UsuarioAutenticado u,@RequestParam(defaultValue="") String productos,HttpSession sesion,Model m) {
        if(!Boolean.TRUE.equals(m.getAttribute("perfilCompleto"))) return "redirect:/mi-cuenta/perfil";
        try {
            var borrador=pedidos.preparar(u.getId(),productos);
            sesion.setAttribute("pedidoBorrador",borrador);
            var f=new PedidoClienteFormulario();f.setToken(borrador.token());m.addAttribute("formulario",f);m.addAttribute("borrador",borrador);
        } catch(FormularioInvalidoException ex) { m.addAttribute("error",ex.getMessage()); }
        return "cuenta/pedido-formulario";
    }
    @PostMapping public String enviar(@AuthenticationPrincipal UsuarioAutenticado u,@Valid @ModelAttribute("formulario") PedidoClienteFormulario f,BindingResult errores,HttpSession sesion,Model m,RedirectAttributes flash) {
        synchronized(sesion) {
            if(f.getToken()!=null && f.getToken().equals(sesion.getAttribute("ultimoPedidoToken")))
                return "redirect:/mi-cuenta/pedidos/"+sesion.getAttribute("ultimoPedidoId");
            var borrador=(PedidosClienteService.Borrador)sesion.getAttribute("pedidoBorrador");
            if(borrador==null || !borrador.usuarioId().equals(u.getId()) || !borrador.token().equals(f.getToken())) {
                m.addAttribute("error","El resumen ya no está disponible. Vuelve al carrito y revisa tu pedido.");return "cuenta/pedido-formulario";
            }
            if(!errores.hasErrors()) {
                try {
                    Integer id=pedidos.enviar(u.getId(),borrador,f.getObservaciones());
                    sesion.removeAttribute("pedidoBorrador");sesion.setAttribute("ultimoPedidoToken",f.getToken());sesion.setAttribute("ultimoPedidoId",id);
                    flash.addFlashAttribute("exito","Pedido #"+id+" recibido. Coordinaremos la disponibilidad, el pago y la entrega por WhatsApp.");
                    flash.addFlashAttribute("carritoEnviado",borrador.carrito());
                    return "redirect:/mi-cuenta/pedidos/"+id;
                } catch(FormularioInvalidoException ex) { errores.reject("pedido",ex.getMessage()); }
            }
            m.addAttribute("borrador",borrador);return "cuenta/pedido-formulario";
        }
    }
    @GetMapping("/{id}") public String detalle(@AuthenticationPrincipal UsuarioAutenticado u,@PathVariable Integer id,Model m) {
        m.addAttribute("pedido",pedidos.propio(u.getId(),id));m.addAttribute("detalles",pedidos.detalle(u.getId(),id));return "cuenta/pedido-detalle";
    }
}
