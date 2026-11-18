package com.veterinaria.pelucascaninas.config;

import com.veterinaria.pelucascaninas.dto.UsuarioFormulario;
import com.veterinaria.pelucascaninas.repository.UsuarioRepository;
import com.veterinaria.pelucascaninas.service.UsuarioService;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AdministradorInicialConfig implements ApplicationRunner {
    private final UsuarioRepository usuarios;
    private final UsuarioService servicio;
    private final Validator validator;

    @Value("${app.admin-inicial.habilitado:false}")
    private boolean habilitado;
    @Value("${app.admin-inicial.nombre:Administrador}")
    private String nombre;
    @Value("${app.admin-inicial.correo:admin@pelucascaninas.example}")
    private String correo;
    @Value("${app.admin-inicial.contrasena:}")
    private String contrasena;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!habilitado || usuarios.existsByRolAndActivoTrue("ADMIN"))
            return;
        var form = new UsuarioFormulario();
        form.setNombre(nombre);
        form.setCorreo(correo);
        form.setContrasena(contrasena);
        form.setRol("ADMIN");
        form.setActivo(true);
        if (contrasena.isBlank() || !validator.validate(form).isEmpty())
            throw new IllegalStateException(
                    "Configura ADMIN_NAME, ADMIN_EMAIL y ADMIN_PASSWORD válidos: Usa una contraseña de al menos 8 caracteres.");
        var existente = usuarios.findByCorreoIgnoreCase(correo.trim()).orElse(null);
        if (existente != null && !"ADMIN".equals(existente.getRol()))
            throw new IllegalStateException(
                    "ADMIN_EMAIL pertenece a un cliente. Usa otro correo para el administrador inicial.");
        servicio.guardar(existente == null ? null : existente.getId(), form);
    }
}
