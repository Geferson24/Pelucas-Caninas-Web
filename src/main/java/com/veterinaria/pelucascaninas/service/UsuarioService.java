package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.dto.UsuarioFormulario;
import com.veterinaria.pelucascaninas.entity.UsuarioEntity;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import com.veterinaria.pelucascaninas.repository.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioService {
    private final UsuarioRepository repository;
    private final ContrasenaService contrasenas;
    private final ClienteRepository clientes;
    private final AuditoriaService auditoria;

    public List<UsuarioEntity> listar() { return repository.findAllByOrderByIdDesc(); }
    public long contar() { return repository.count(); }
    public long contarAdministradoresActivos() { return repository.countByRolAndActivoTrue("ADMIN"); }

    public UsuarioEntity buscar(Integer id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public UsuarioFormulario formulario(Integer id) {
        var registro = buscar(id);
        var form = new UsuarioFormulario();
        form.setNombre(registro.getNombre());
        form.setCorreo(registro.getCorreo());
        form.setRol(registro.getRol());
        form.setActivo(registro.isActivo());
        return form;
    }

    @Transactional
    public void guardar(Integer id, UsuarioFormulario form) {
        var administradores = repository.bloquearAdministradoresActivos();
        var actor = comprobarSesion(administradores);
        var registro = id == null ? new UsuarioEntity() : bloquear(id);
        if (actor != null && actor.getId().equals(id)) {
            if (!"ADMIN".equals(form.getRol()))
                throw new FormularioInvalidoException("rol", "No puedes cambiar tu propio rol de administrador.");
            if (!Boolean.TRUE.equals(form.getActivo()))
                throw new FormularioInvalidoException("activo", "No puedes desactivar tu propia cuenta.");
        }
        if (esAdministradorActivo(registro) && administradores.size() <= 1
                && (!"ADMIN".equals(form.getRol()) || !Boolean.TRUE.equals(form.getActivo())))
            throw new FormularioInvalidoException(!"ADMIN".equals(form.getRol()) ? "rol" : "activo",
                    "Debe quedar al menos un administrador activo. No puedes retirar el acceso del último administrador.");
        if (repository.existsByCorreoIgnoreCaseAndIdNot(form.getCorreo().trim(), id == null ? 0 : id))
            throw new FormularioInvalidoException("correo", "Ya existe una cuenta con ese correo.");
        boolean cambiaClave = form.getContrasena() != null && !form.getContrasena().isEmpty();
        if (cambiaClave && actor != null && actor.getId().equals(id)
                && !contrasenas.matches(form.getContrasenaActual(), registro.getPasswordHash()))
            throw new FormularioInvalidoException("contrasenaActual", "La contraseña actual no es correcta.");
        boolean desactiva = registro.isActivo() && !Boolean.TRUE.equals(form.getActivo());
        if (cambiaClave)
            registro.setPasswordHash(contrasenas.generarHash(form.getContrasena()));
        if (Boolean.TRUE.equals(form.getActivo()) && (registro.getPasswordHash() == null || registro.getPasswordHash().isBlank()))
            throw new FormularioInvalidoException("contrasena", "Escribe una contraseña para activar esta cuenta.");
        registro.setNombre(form.getNombre().trim());
        registro.setCorreo(form.getCorreo().trim().toLowerCase(java.util.Locale.ROOT));
        registro.setRol(form.getRol());
        registro.setActivo(form.getActivo());

        repository.saveAndFlush(registro);
        auditoria.registrar("usuarios", id == null ? "CREAR" : desactiva ? "DESACTIVAR"
                : cambiaClave && actor != null && actor.getId().equals(id) ? "CAMBIAR_CONTRASENA" : "ACTUALIZAR", registro.getId());

    }

    @Transactional
    public boolean eliminar(Integer id) {
        var administradores = repository.bloquearAdministradoresActivos();
        var actor = comprobarSesion(administradores);
        var registro = bloquear(id);
        if (actor != null && actor.getId().equals(id))
            throw new FormularioInvalidoException("", "No puedes eliminar tu propia cuenta de administrador.");
        if (esAdministradorActivo(registro) && administradores.size() <= 1)
            throw new FormularioInvalidoException("", "No puedes eliminar al último administrador activo.");
        if (clientes.contarConHistorial(id) > 0) {
            if (registro.isActivo()) {
                registro.setActivo(false);
                repository.saveAndFlush(registro);
                auditoria.registrar("usuarios", "DESACTIVAR", id);
            }
            return false;
        }
        repository.delete(registro);
        repository.flush();
        auditoria.registrar("usuarios", "ELIMINAR", id);
        return true;
    }

    private UsuarioEntity bloquear(Integer id) {
        return repository.bloquearPorId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private boolean esAdministradorActivo(UsuarioEntity usuario) {
        return usuario.isActivo() && "ADMIN".equals(usuario.getRol());
    }

    private UsuarioAutenticado comprobarSesion(List<UsuarioEntity> administradores) {
        var autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !(autenticacion.getPrincipal() instanceof UsuarioAutenticado actor))
            return null; // Arranque inicial u operaciones internas sin sesión web.
        // La sesión pudo perder permisos mientras esperaba el bloqueo de otra petición.
        if (administradores.stream().noneMatch(u -> u.getId().equals(actor.getId()) && actor.coincideCon(u)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return actor;
    }

}
