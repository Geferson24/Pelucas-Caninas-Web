package com.veterinaria.pelucascaninas.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SolicitudCitaFormulario {
    @NotNull(message = "Selecciona una de tus mascotas.")
    @Positive(message = "Selecciona una mascota válida.")
    private Integer idMascota;
    @NotNull(message = "Selecciona un servicio.")
    @PositiveOrZero(message = "Selecciona un servicio válido.")
    private Integer idServicio;
    @NotNull
    @Size(max = 20, message = "Selecciona como máximo 20 servicios adicionales.")
    private java.util.List<@NotNull @Positive Integer> idAdicionales = new java.util.ArrayList<>();
    @NotNull(message = "Indica la fecha y hora que prefieres.")
    @Future(message = "Selecciona una fecha y hora futuras.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fecha;
    @Size(max = 500, message = "Las observaciones admiten hasta 500 caracteres.")
    private String observaciones;
}
