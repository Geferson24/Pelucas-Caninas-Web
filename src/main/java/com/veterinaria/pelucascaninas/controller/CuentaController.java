package com.veterinaria.pelucascaninas.controller;

import com.veterinaria.pelucascaninas.dto.*;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import com.veterinaria.pelucascaninas.service.*;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@Controller
@RequiredArgsConstructor
@RequestMapping("/mi-cuenta")
public class CuentaController {
    private final CuentaClienteService cuenta;

    @InitBinder("formulario")
    public void especieFija(org.springframework.web.bind.WebDataBinder binder) {
        binder.setDisallowedFields("especie");
    }

    @GetMapping
    public String resumen(@AuthenticationPrincipal UsuarioAutenticado sesion, Model model) {
        if (esAdmin(sesion)) return "redirect:/admin";
        var citas = cuenta.citas(sesion.getId()).stream()
                .filter(c -> c.getFecha().isAfter(LocalDateTime.now()) && List.of("PENDIENTE", "CONFIRMADA", "EN_ATENCION").contains(c.getEstado()))
                .sorted(java.util.Comparator.comparing(com.veterinaria.pelucascaninas.entity.CitaEntity::getFecha)).toList();
        model.addAttribute("totalMascotas", cuenta.mascotas(sesion.getId()).size());
        model.addAttribute("totalCitas", citas.size());
        model.addAttribute("proximaCita", citas.isEmpty() ? null : citas.getFirst());
        return "cuenta";
    }

    @GetMapping("/perfil")
    public String perfil(@AuthenticationPrincipal UsuarioAutenticado sesion, Model model) {
        model.addAttribute("formulario", cuenta.perfil(sesion.getId()));
        model.addAttribute("seccionCuenta", "perfil");
        return "cuenta/perfil";
    }

    @PostMapping("/perfil")
    public String guardarPerfil(@AuthenticationPrincipal UsuarioAutenticado sesion,
            @Valid @ModelAttribute("formulario") PerfilClienteFormulario form, BindingResult errores,
            Model model, RedirectAttributes redirect) {
        model.addAttribute("seccionCuenta", "perfil");
        if (errores.hasErrors()) return "cuenta/perfil";
        cuenta.guardarPerfil(sesion.getId(), form);
        redirect.addFlashAttribute("exito", "Tu perfil se guardó correctamente.");
        return "redirect:/mi-cuenta/perfil";
    }

    @GetMapping("/mascotas")
    public String mascotas(@AuthenticationPrincipal UsuarioAutenticado sesion, Model model) {
        model.addAttribute("mascotas", cuenta.mascotas(sesion.getId()));
        model.addAttribute("seccionCuenta", "mascotas");
        return "cuenta/mascotas";
    }

    @GetMapping("/mascotas/nueva")
    public String nuevaMascota(@AuthenticationPrincipal UsuarioAutenticado sesion, Model model) {
        if (!Boolean.TRUE.equals(model.getAttribute("perfilCompleto"))) return "redirect:/mi-cuenta/perfil";
        model.addAttribute("formulario", new MascotaClienteFormulario());
        return formularioMascota(sesion, null, model);
    }

    @GetMapping("/mascotas/{id}/editar")
    public String editarMascota(@AuthenticationPrincipal UsuarioAutenticado sesion, @PathVariable Integer id, Model model) {
        model.addAttribute("formulario", cuenta.mascota(sesion.getId(), id));
        return formularioMascota(sesion, id, model);
    }

    @PostMapping("/mascotas")
    public String crearMascota(@AuthenticationPrincipal UsuarioAutenticado sesion,
            @Valid @ModelAttribute("formulario") MascotaClienteFormulario form, BindingResult errores,
            Model model, RedirectAttributes redirect) {
        return guardarMascota(sesion, null, form, errores, model, redirect);
    }

    @PostMapping("/mascotas/{id}")
    public String actualizarMascota(@AuthenticationPrincipal UsuarioAutenticado sesion, @PathVariable Integer id,
            @Valid @ModelAttribute("formulario") MascotaClienteFormulario form, BindingResult errores,
            Model model, RedirectAttributes redirect) {
        cuenta.comprobarMascota(sesion.getId(), id);
        return guardarMascota(sesion, id, form, errores, model, redirect);
    }

    private String guardarMascota(UsuarioAutenticado sesion, Integer id, MascotaClienteFormulario form,
            BindingResult errores, Model model, RedirectAttributes redirect) {
        if (!Boolean.TRUE.equals(model.getAttribute("perfilCompleto"))) return "redirect:/mi-cuenta/perfil";
        if (!errores.hasErrors()) {
            try {
                cuenta.guardarMascota(sesion.getId(), id, form);
                redirect.addFlashAttribute("exito", "Los datos de tu mascota se guardaron correctamente.");
                return "redirect:/mi-cuenta/mascotas";
            } catch (FormularioInvalidoException ex) { rechazar(errores, ex); }
        }
        return formularioMascota(sesion, id, model);
    }

    private String formularioMascota(UsuarioAutenticado sesion, Integer id, Model model) {
        model.addAttribute("seccionCuenta", "mascotas");
        model.addAttribute("tituloFormulario", id == null ? "Una nueva compañía" : "Los datos de tu mascota");
        model.addAttribute("accion", id == null ? "/mi-cuenta/mascotas" : "/mi-cuenta/mascotas/" + id);
        model.addAttribute("idMascota", id);
        model.addAttribute("fotoActual", id != null && cuenta.tieneFoto(sesion.getId(), id));
        return "cuenta/mascota-formulario";
    }

    @GetMapping(value = "/mascotas/{id}/foto", produces = MediaType.IMAGE_JPEG_VALUE)
    @ResponseBody
    public ResponseEntity<byte[]> foto(@AuthenticationPrincipal UsuarioAutenticado sesion, @PathVariable Integer id) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore())
                .body(cuenta.foto(sesion.getId(), id));
    }


    @GetMapping("/citas")
    public String citas(@AuthenticationPrincipal UsuarioAutenticado sesion, Model model) {
        model.addAttribute("citas", cuenta.citas(sesion.getId()));
        model.addAttribute("seccionCuenta", "citas");
        return "cuenta/citas";
    }

    @GetMapping("/citas/nueva")
    public String nuevaCita(@AuthenticationPrincipal UsuarioAutenticado sesion, Model model) {
        if (!Boolean.TRUE.equals(model.getAttribute("perfilCompleto"))) return "redirect:/mi-cuenta/perfil";
        model.addAttribute("formulario", new SolicitudCitaFormulario());
        return formularioCita(sesion, model);
    }

    @PostMapping("/citas")
    public String solicitar(@AuthenticationPrincipal UsuarioAutenticado sesion,
            @Valid @ModelAttribute("formulario") SolicitudCitaFormulario form, BindingResult errores,
            Model model, RedirectAttributes redirect) {
        if (!Boolean.TRUE.equals(model.getAttribute("perfilCompleto"))) return "redirect:/mi-cuenta/perfil";
        if (!errores.hasErrors()) {
            try {
                cuenta.solicitar(sesion.getId(), form);
                redirect.addFlashAttribute("exito", "Recibimos tu solicitud. Te contactaremos para confirmar la disponibilidad.");
                return "redirect:/mi-cuenta/citas";
            } catch (FormularioInvalidoException ex) { rechazar(errores, ex); }
        }
        return formularioCita(sesion, model);
    }

    private String formularioCita(UsuarioAutenticado sesion, Model model) {
        model.addAttribute("seccionCuenta", "citas");
        model.addAttribute("mascotas", cuenta.mascotas(sesion.getId()));
        var disponibles = cuenta.serviciosDisponibles();
        model.addAttribute("servicios", disponibles.stream().filter(s -> "PLAN".equals(s.getTipo())).toList());
        model.addAttribute("adicionales", disponibles.stream().filter(s -> "ADICIONAL".equals(s.getTipo())).toList());
        return "cuenta/cita-formulario";
    }

    @PostMapping("/citas/{id}/cancelar")
    public String cancelar(@AuthenticationPrincipal UsuarioAutenticado sesion, @PathVariable Integer id, RedirectAttributes redirect) {
        try {
            cuenta.cancelar(sesion.getId(), id);
            redirect.addFlashAttribute("exito", "La solicitud se canceló correctamente.");
        } catch (IllegalArgumentException ex) { redirect.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/mi-cuenta/citas";
    }

    private void rechazar(BindingResult errores, FormularioInvalidoException ex) {
        if (ex.getCampo().isEmpty()) errores.reject("invalido", ex.getMessage());
        else errores.rejectValue(ex.getCampo(), "invalido", ex.getMessage());
    }
    private boolean esAdmin(UsuarioAutenticado sesion) {
        return sesion.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
