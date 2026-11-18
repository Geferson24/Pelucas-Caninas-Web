package com.veterinaria.pelucascaninas.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PerfilClienteFormulario {
    @NotBlank(message = "Escribe tus nombres.")
    @Size(max = 80, message = "Los nombres admiten hasta 80 caracteres.")
    private String nombres;
    @Size(max = 80, message = "Los apellidos admiten hasta 80 caracteres.")
    private String apellidos;
    @NotBlank(message = "Escribe un teléfono de contacto.")
    @Size(max = 20, message = "El teléfono admite hasta 20 caracteres.")
    @Pattern(regexp = "\\+?[0-9][0-9 ()-]*", message = "Escribe un teléfono válido.")
    private String telefono;
    @Email(message = "Escribe un correo válido.")
    @Size(max = 120, message = "El correo admite hasta 120 caracteres.")
    private String correo;
}
