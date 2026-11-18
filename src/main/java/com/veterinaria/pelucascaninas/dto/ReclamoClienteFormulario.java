package com.veterinaria.pelucascaninas.dto;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class ReclamoClienteFormulario {
    @NotBlank @Size(max=36) private String token;
    @NotBlank(message="Escribe tu nombre completo.") @Size(max=160) private String nombres;
    @NotBlank(message="Escribe tu documento de identidad.") @Size(max=20) private String documento;
    @NotBlank(message="Escribe tu correo electrónico.") @Email @Size(max=120) private String correo;
    @Size(max=20) @Pattern(regexp="^$|\\+?[0-9][0-9 ()-]*", message="Revisa el teléfono.") private String telefono;
    @NotBlank @Pattern(regexp="RECLAMO|QUEJA") private String tipo="RECLAMO";
    @NotBlank(message="Describe lo ocurrido.") @Size(max=5000) private String descripcion;
    @NotBlank(message="Indica qué solución solicitas.") @Size(max=5000) private String solicitud;
}
