package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.entity.UsuarioEntity;
import com.veterinaria.pelucascaninas.repository.UsuarioRepository;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea o recupera la cuenta local asociada a un inicio de sesión con Google.
 * De Google solo se toman el identificador (sub), el correo verificado y el nombre.
 */
@Service
@RequiredArgsConstructor
public class CuentaGoogleService {
    private final UsuarioRepository usuarios;
    private final ContrasenaService contrasenas;

    public static class AccesoGoogleException extends RuntimeException {
        public AccesoGoogleException(String mensaje) { super(mensaje); }
    }

    @Transactional
    public UsuarioEntity iniciar(String googleId, String correo, boolean correoVerificado, String nombre) {
        if (googleId == null || googleId.isBlank() || correo == null || correo.isBlank() || !correoVerificado)
            throw new AccesoGoogleException("Google no entregó un correo verificado.");
        String correoNormalizado = correo.trim().toLowerCase(Locale.ROOT);

        // 1. Ya inició sesión antes con Google.
        var vinculado = usuarios.findByGoogleId(googleId);
        if (vinculado.isPresent()) return validar(vinculado.get());

        // 2. Existe una cuenta con ese correo: solo se vincula si es un cliente activo.
        //    Las cuentas ADMIN nunca se vinculan; entran únicamente con su contraseña.
        var existente = usuarios.findByCorreoIgnoreCase(correoNormalizado);
        if (existente.isPresent()) {
            var u = validar(existente.get());
            if (u.getGoogleId() != null && !u.getGoogleId().equals(googleId))
                throw new AccesoGoogleException("La cuenta ya está vinculada a otra cuenta de Google.");
            u.setGoogleId(googleId);
            return usuarios.saveAndFlush(u);
        }

        // 3. Cuenta nueva de tipo CLIENTE. El hash es aleatorio y nadie lo conoce:
        //    mantiene la regla "toda cuenta activa tiene hash" sin crear una contraseña usable.
        var nuevo = new UsuarioEntity();
        nuevo.setNombre(nombreSeguro(nombre, correoNormalizado));
        nuevo.setCorreo(correoNormalizado);
        nuevo.setPasswordHash(contrasenas.generarHash(secretoAleatorio()));
        nuevo.setRol("CLIENTE");
        nuevo.setActivo(true);
        nuevo.setProveedor("GOOGLE");
        nuevo.setGoogleId(googleId);
        return usuarios.saveAndFlush(nuevo);
    }

    private UsuarioEntity validar(UsuarioEntity u) {
        if (!u.isActivo() || !"CLIENTE".equals(u.getRol()))
            throw new AccesoGoogleException("Esta cuenta no puede iniciar sesión con Google.");
        return u;
    }

    private String nombreSeguro(String nombre, String correo) {
        String base = nombre == null || nombre.isBlank() ? correo.substring(0, correo.indexOf('@')) : nombre.trim();
        return base.length() <= 120 ? base : base.substring(0, 120);
    }

    private String secretoAleatorio() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
