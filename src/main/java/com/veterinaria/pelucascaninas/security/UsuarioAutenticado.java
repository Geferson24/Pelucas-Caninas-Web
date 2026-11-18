package com.veterinaria.pelucascaninas.security;

import com.veterinaria.pelucascaninas.entity.UsuarioEntity;
import java.nio.charset.StandardCharsets;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.authority.AuthorityUtils;

/** Datos de la sesión, sin conservar la entidad JPA ni sus relaciones. */
public class UsuarioAutenticado extends User {
    private static final long serialVersionUID = 1L;
    private final Integer id;
    private final String nombre;
    private String huella;

    public UsuarioAutenticado(UsuarioEntity usuario) {
        super(usuario.getCorreo(), usuario.getPasswordHash() == null ? "" : usuario.getPasswordHash(),
                usuario.isActivo() && usuario.getPasswordHash() != null,
                true, true, true, AuthorityUtils.createAuthorityList("ROLE_" + usuario.getRol()));
        id = usuario.getId();
        nombre = usuario.getNombre();
        huella = huella(usuario.getPasswordHash());
    }

    public Integer getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void renovarHuella(String hash) {
        huella = huella(hash);
    }

    public boolean coincideCon(UsuarioEntity usuario) {
        return usuario.isActivo() && getUsername().equals(usuario.getCorreo())
                && getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + usuario.getRol()))
                && huella.equals(huella(usuario.getPasswordHash()));
    }

    private static String huella(String hash) {
        // Solo detecta cambios; no se utiliza para almacenar ni verificar contraseñas.
        return java.util.HexFormat.of().formatHex(sha256(hash == null ? "" : hash));
    }

    private static byte[] sha256(String value) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
