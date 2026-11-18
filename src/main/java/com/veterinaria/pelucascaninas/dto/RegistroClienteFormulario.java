package com.veterinaria.pelucascaninas.dto;

import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import lombok.Getter;
import lombok.Setter;

/** Solo datos públicos de registro; el rol y el estado los asigna el servidor. */
@Getter
@Setter
public class RegistroClienteFormulario {
    @NotBlank(message = "Escribe tus nombres.")
    @Size(max = 80, message = "Los nombres admiten hasta 80 caracteres.")
    private String nombres;

    @Size(max = 80, message = "Los apellidos admiten hasta 80 caracteres.")
    private String apellidos;

    @NotBlank(message = "Escribe un teléfono de contacto.")
    @Size(max = 20, message = "El teléfono admite hasta 20 caracteres.")
    @Pattern(regexp = "\\+?[0-9][0-9 ()-]*", message = "Escribe un teléfono válido.")
    private String telefono;

    @NotBlank(message = "Escribe tu correo electrónico.")
    @Email(message = "Escribe un correo válido.")
    @Size(max = 120, message = "El correo admite hasta 120 caracteres.")
    private String correo;

    @NotBlank(message = "Escribe una contraseña.")
    @Size(min = 8, max = 72, message = "Usa entre 8 y 72 caracteres.")
    private String contrasena;

    @NotBlank(message = "Repite tu contraseña.")
    @Size(max = 72, message = "La confirmación admite hasta 72 caracteres.")
    private String confirmarContrasena;

    @AssertTrue(message = "La contraseña admite hasta 72 bytes; las tildes y otros caracteres pueden ocupar más de un byte.")
    public boolean isContrasenaCompatible() {
        return contrasena == null || contrasena.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @AssertTrue(message = "Las contraseñas deben coincidir.")
    public boolean isContrasenasCoinciden() {
        return Objects.equals(contrasena, confirmarContrasena);
    }
}
