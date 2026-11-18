package com.veterinaria.pelucascaninas.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Immutable;

/** Solo metadatos: nunca se guardan formularios, claves ni hashes. */
@Entity
@Table(name = "auditoria_administrativa")
@Immutable
@Getter @Setter @NoArgsConstructor
public class AuditoriaEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    // Datos del actor en ese momento. Sin FK para conservarlos al eliminar su cuenta.
    @NotNull @Positive @Column(name="id_administrador", nullable=false, updatable=false)
    private Integer idAdministrador;
    @NotBlank @Size(max=120) @Column(name="nombre_administrador", nullable=false, updatable=false, length=120)
    private String nombreAdministrador;
    @NotBlank @Email @Size(max=120) @Column(name="correo_administrador", nullable=false, updatable=false, length=120)
    private String correoAdministrador;
    @NotBlank @Size(max=40) @Column(nullable=false, updatable=false, length=40)
    private String modulo;
    @NotBlank @Pattern(regexp="CREAR|ACTUALIZAR|ELIMINAR|DESACTIVAR|CAMBIAR_CONTRASENA")
    @Column(nullable=false, updatable=false, length=30)
    private String accion;
    @NotNull @Positive @Column(name="id_registro", nullable=false, updatable=false)
    private Integer idRegistro;
    @NotNull @PastOrPresent @Column(nullable=false, updatable=false)
    private LocalDateTime fecha = LocalDateTime.now().withNano(0);
}
