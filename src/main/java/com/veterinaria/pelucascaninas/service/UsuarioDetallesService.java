package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.repository.UsuarioRepository;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioDetallesService implements UserDetailsService, UserDetailsPasswordService {
    private final UsuarioRepository usuarios;

    @Override
    public UserDetails loadUserByUsername(String correo) {
        return new UsuarioAutenticado(usuarios.findByCorreoIgnoreCase(correo.trim())
                .orElseThrow(() -> new UsernameNotFoundException("Cuenta no disponible.")));
    }

    @Override
    @Transactional
    public UserDetails updatePassword(UserDetails user, String password) {
        var usuario = usuarios.findById(((UsuarioAutenticado) user).getId())
                .orElseThrow(() -> new UsernameNotFoundException("Cuenta no disponible."));
        usuario.setPasswordHash(password);
        usuarios.saveAndFlush(usuario);
        // DaoAuthenticationProvider conserva el principal original al construir la sesión.
        // La migración de su hash no debe revocar la sesión que acaba de iniciar.
        ((UsuarioAutenticado) user).renovarHuella(password);
        return new UsuarioAutenticado(usuario);
    }

    public boolean sesionVigente(UsuarioAutenticado usuario) {
        return usuarios.findById(usuario.getId()).map(usuario::coincideCon).orElse(false);
    }
}
