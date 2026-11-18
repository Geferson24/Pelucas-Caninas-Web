package com.veterinaria.pelucascaninas.dto;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class PedidoClienteFormulario {
    @NotBlank @Size(max=36) private String token;
    @Size(max=500, message="Las observaciones admiten hasta 500 caracteres.") private String observaciones;
}
