package com.veterinaria.pelucascaninas.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

@Getter @Setter
public class CambioContrasenaFormulario {
    @NotBlank(message="Escribe tu contraseña actual.") @Size(max=128)
    private String actual;
    @NotBlank(message="Escribe la nueva contraseña.") @Size(min=8,max=72, message="Usa entre 8 y 72 caracteres.")
    private String nueva;
    @NotBlank(message="Confirma la nueva contraseña.") @Size(max=72)
    private String confirmacion;
    @AssertTrue(message="Las contraseñas nuevas deben coincidir.")
    public boolean isCoinciden() { return Objects.equals(nueva, confirmacion); }
    @AssertTrue(message="La nueva contraseña admite como máximo 72 bytes.")
    public boolean isCompatible() { return nueva == null || nueva.getBytes(StandardCharsets.UTF_8).length <= 72; }
}
