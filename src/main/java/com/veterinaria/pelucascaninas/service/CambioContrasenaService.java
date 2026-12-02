package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.dto.CambioContrasenaFormulario;
import com.veterinaria.pelucascaninas.repository.UsuarioRepository;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service @RequiredArgsConstructor
public class CambioContrasenaService {
    private final UsuarioRepository usuarios;
    private final ContrasenaService claves;
    @Transactional
    public void cambiar(UsuarioAutenticado actor, CambioContrasenaFormulario form) {
        var u = usuarios.bloquearPorId(actor.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!actor.coincideCon(u) || !"CLIENTE".equals(u.getRol())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        // Una cuenta creada con Google no tiene contraseña propia que cambiar.
        if ("GOOGLE".equals(u.getProveedor())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (!claves.matches(form.getActual(), u.getPasswordHash()))
            throw new FormularioInvalidoException("actual", "La contraseña actual no es correcta.");
        u.setPasswordHash(claves.generarHash(form.getNueva()));
        usuarios.saveAndFlush(u);
    }
}
