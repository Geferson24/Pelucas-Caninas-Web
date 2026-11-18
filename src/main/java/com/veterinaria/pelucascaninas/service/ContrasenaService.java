package com.veterinaria.pelucascaninas.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** BCrypt para nuevas contraseñas y compatibilidad con las cuentas del tercer avance. */
@Service
public class ContrasenaService implements PasswordEncoder {
    private static final String PREFIJO_ANTERIOR = "pbkdf2_sha256$600000$";
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);

    public String generarHash(String contrasena) { return encode(contrasena); }

    @Override
    public String encode(CharSequence rawPassword) {
        // Las claves anteriores podían superar 72 bytes. Se conservan hasta cambiarlas.
        if (rawPassword.toString().getBytes(StandardCharsets.UTF_8).length > 72) {
            byte[] sal = new byte[16];
            new SecureRandom().nextBytes(sal);
            return PREFIJO_ANTERIOR + Base64.getEncoder().encodeToString(sal) + "$"
                    + Base64.getEncoder().encodeToString(pbkdf2(rawPassword, sal));
        }
        return bcrypt.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) return false;
        if (!encodedPassword.startsWith(PREFIJO_ANTERIOR)) {
            if (!encodedPassword.matches("\\$2[aby]\\$(0[4-9]|1[0-6])\\$[./A-Za-z0-9]{53}")) return false;
            // No aceptar dos claves diferentes por el límite de BCrypt.
            if (rawPassword.toString().getBytes(StandardCharsets.UTF_8).length > 72) return false;
            return bcrypt.matches(rawPassword, encodedPassword);
        }
        try {
            String[] partes = encodedPassword.split("\\$", -1);
            if (partes.length != 4) return false;
            byte[] sal = Base64.getDecoder().decode(partes[2]);
            byte[] hash = Base64.getDecoder().decode(partes[3]);
            return sal.length == 16 && hash.length == 32
                    && MessageDigest.isEqual(hash, pbkdf2(rawPassword, sal));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return encodedPassword != null && (encodedPassword.startsWith(PREFIJO_ANTERIOR)
                || bcrypt.upgradeEncoding(encodedPassword));
    }

    private byte[] pbkdf2(CharSequence contrasena, byte[] sal) {
        char[] caracteres = contrasena.toString().toCharArray();
        var especificacion = new PBEKeySpec(caracteres, sal, 600_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(especificacion).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("No se pudo verificar la contraseña.", ex);
        } finally {
            especificacion.clearPassword();
            Arrays.fill(caracteres, '\0');
        }
    }
}
