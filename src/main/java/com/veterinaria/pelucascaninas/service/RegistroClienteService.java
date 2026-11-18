package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.dto.RegistroClienteFormulario;
import com.veterinaria.pelucascaninas.entity.ClienteEntity;
import com.veterinaria.pelucascaninas.entity.UsuarioEntity;
import com.veterinaria.pelucascaninas.repository.ClienteRepository;
import com.veterinaria.pelucascaninas.repository.UsuarioRepository;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RegistroClienteService {
    private final UsuarioRepository usuarios;
    private final ClienteRepository clientes;
    private final ContrasenaService contrasenas;

    @Transactional
    public void registrar(RegistroClienteFormulario form) {
        String correo = form.getCorreo().trim().toLowerCase(Locale.ROOT);
        if (usuarios.findByCorreoIgnoreCase(correo).isPresent())
            throw new FormularioInvalidoException("correo", "Ya existe una cuenta con ese correo. Inicia sesión con ella.");

        var usuario = new UsuarioEntity();
        usuario.setNombre(form.getNombres().trim());
        usuario.setCorreo(correo);
        usuario.setPasswordHash(contrasenas.generarHash(form.getContrasena()));
        usuario.setRol("CLIENTE");
        usuario.setActivo(true);
        usuarios.saveAndFlush(usuario);

        // Nunca apropiarse de un cliente existente por coincidencia de correo.
        var cliente = new ClienteEntity();
        cliente.setUsuario(usuario);
        cliente.setNombres(form.getNombres().trim());
        cliente.setApellidos(form.getApellidos() == null || form.getApellidos().isBlank()
                ? null : form.getApellidos().trim());
        cliente.setTelefono(form.getTelefono().trim());
        cliente.setCorreo(correo);
        clientes.saveAndFlush(cliente);
    }
}
