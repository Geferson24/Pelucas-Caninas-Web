package com.veterinaria.pelucascaninas.controller;

import com.veterinaria.pelucascaninas.dto.UsuarioFormulario;
import com.veterinaria.pelucascaninas.service.*;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/admin/usuarios")
public class UsuarioController {
    private final UsuarioService service;


    @ModelAttribute
    public void seccion(Model model, @AuthenticationPrincipal UsuarioAutenticado sesion) {
        model.addAttribute("seccionAdmin", "usuarios");
        model.addAttribute("usuarioSesionId", sesion.getId());
        model.addAttribute("totalAdminsActivos", service.contarAdministradoresActivos());
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("registros", service.listar());
        return "admin/usuarios/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("formulario", new UsuarioFormulario());
        return formulario(null, model);
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Integer id, Model model) {
        model.addAttribute("formulario", service.formulario(id));
        return formulario(id, model);
    }

    @PostMapping
    public String crear(@Valid @ModelAttribute("formulario") UsuarioFormulario form, BindingResult errors,
            Model model, RedirectAttributes redirect) {
        return guardar(null, form, errors, model, redirect);
    }

    @PostMapping("/{id}")
    public String actualizar(@PathVariable Integer id, @Valid @ModelAttribute("formulario") UsuarioFormulario form,
            BindingResult errors, Model model, RedirectAttributes redirect,
            org.springframework.security.core.Authentication auth,
            jakarta.servlet.http.HttpServletRequest request, jakarta.servlet.http.HttpServletResponse response) {
        service.buscar(id);
        String destino = guardar(id, form, errors, model, redirect);
        if (destino.equals("redirect:/admin/usuarios") && id.equals(model.getAttribute("usuarioSesionId"))
                && form.getContrasena() != null && !form.getContrasena().isEmpty()) {
            new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler().logout(request, response, auth);
            return "redirect:/login?claveActualizada";
        }
        return destino;
    }

    private String guardar(Integer id, UsuarioFormulario form, BindingResult errors,
            Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                service.guardar(id, form);
                redirect.addFlashAttribute("exito", id == null ? "Registro creado." : "Registro actualizado.");
                return "redirect:/admin/usuarios";
            } catch (FormularioInvalidoException ex) {
                errors.rejectValue(ex.getCampo(), "invalido", ex.getMessage());
            } catch (DataIntegrityViolationException ex) {
                errors.reject("integridad", "No se pudo guardar. Revisa los datos duplicados y los registros relacionados.");
            }
        }
        return formulario(id, model);
    }

    private String formulario(Integer id, Model model) {
        model.addAttribute("tituloFormulario", id == null ? "Nuevo usuario" : "Editar usuario");
        model.addAttribute("accion", id == null ? "/admin/usuarios" : "/admin/usuarios/" + id);
        if (id != null) {
            var registro = service.buscar(id);
            model.addAttribute("registro", registro);
            model.addAttribute("accesoProtegido", id.equals(model.getAttribute("usuarioSesionId"))
                    || ("ADMIN".equals(registro.getRol()) && registro.isActivo()
                    && Long.valueOf(1).equals(model.getAttribute("totalAdminsActivos"))));
        } else model.addAttribute("accesoProtegido", false);

        return "admin/usuarios/formulario";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Integer id, RedirectAttributes redirect) {
        try {
            boolean eliminado = service.eliminar(id);
            redirect.addFlashAttribute("exito", eliminado ? "Registro eliminado."
                    : "Cuenta desactivada. Se conservan sus citas, pedidos, reclamos y su vinculación con el cliente.");
        } catch (FormularioInvalidoException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            redirect.addFlashAttribute("error", "No se puede eliminar el usuario porque está asociado a un cliente. Puedes desactivar la cuenta para conservar sus datos.");
        }
        return "redirect:/admin/usuarios";
    }
}
