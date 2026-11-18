package com.veterinaria.pelucascaninas.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Setter
public class MascotaClienteFormulario {
    @NotBlank(message = "Escribe el nombre de tu mascota.")
    @Size(max = 80, message = "El nombre admite hasta 80 caracteres.")
    private String nombre;
    @NotBlank(message = "Indica la especie.")
    @Size(max = 30, message = "La especie admite hasta 30 caracteres.")
    private String especie = "PERRO";
    @Size(max = 80, message = "La raza admite hasta 80 caracteres.")
    private String raza;
    @PastOrPresent(message = "La fecha de nacimiento no puede ser futura.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaNacimiento;
    @Size(max = 500, message = "Las observaciones admiten hasta 500 caracteres.")
    private String observaciones;

    private MultipartFile foto;
}
