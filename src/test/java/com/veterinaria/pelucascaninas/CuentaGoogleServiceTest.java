package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.entity.UsuarioEntity;
import com.veterinaria.pelucascaninas.repository.UsuarioRepository;
import com.veterinaria.pelucascaninas.service.ContrasenaService;
import com.veterinaria.pelucascaninas.service.CuentaGoogleService;
import com.veterinaria.pelucascaninas.service.CuentaGoogleService.AccesoGoogleException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Pruebas unitarias del inicio de sesión con Google (sin base de datos ni red). */
class CuentaGoogleServiceTest {
    private UsuarioRepository usuarios;
    private CuentaGoogleService servicio;

    @BeforeEach void preparar() {
        usuarios = mock(UsuarioRepository.class);
        when(usuarios.saveAndFlush(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));
        servicio = new CuentaGoogleService(usuarios, new ContrasenaService());
    }

    private UsuarioEntity cuenta(String rol, boolean activo) {
        var u = new UsuarioEntity();
        u.setNombre("Ana Pérez");
        u.setCorreo("ana@gmail.com");
        u.setPasswordHash("$2a$12$hashexistente");
        u.setRol(rol);
        u.setActivo(activo);
        return u;
    }

    @Test void creaClienteNuevoConHashAleatorioYOrigenGoogle() {
        var u = servicio.iniciar("sub-123", "Ana@Gmail.com", true, "Ana Pérez");
        assertThat(u.getCorreo()).isEqualTo("ana@gmail.com");
        assertThat(u.getRol()).isEqualTo("CLIENTE");
        assertThat(u.getProveedor()).isEqualTo("GOOGLE");
        assertThat(u.getGoogleId()).isEqualTo("sub-123");
        assertThat(u.isActivo()).isTrue();
        assertThat(u.getPasswordHash()).startsWith("$2a$12$").hasSize(60);
    }

    @Test void dosCuentasNuevasNoComparteHashDeContrasena() {
        var a = servicio.iniciar("sub-1", "a@gmail.com", true, "A");
        var b = servicio.iniciar("sub-2", "b@gmail.com", true, "B");
        assertThat(a.getPasswordHash()).isNotEqualTo(b.getPasswordHash());
    }

    @Test void rechazaCorreoNoVerificadoPorGoogle() {
        assertThatThrownBy(() -> servicio.iniciar("sub-1", "ana@gmail.com", false, "Ana"))
                .isInstanceOf(AccesoGoogleException.class);
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test void rechazaDatosIncompletos() {
        assertThatThrownBy(() -> servicio.iniciar(null, "ana@gmail.com", true, "Ana"))
                .isInstanceOf(AccesoGoogleException.class);
        assertThatThrownBy(() -> servicio.iniciar("sub-1", " ", true, "Ana"))
                .isInstanceOf(AccesoGoogleException.class);
    }

    @Test void reingresoDevuelveLaMismaCuentaSinCrearOtra() {
        var existente = cuenta("CLIENTE", true);
        existente.setGoogleId("sub-123");
        when(usuarios.findByGoogleId("sub-123")).thenReturn(Optional.of(existente));
        assertThat(servicio.iniciar("sub-123", "ana@gmail.com", true, "Ana")).isSameAs(existente);
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test void vinculaClienteLocalActivoConElMismoCorreo() {
        var local = cuenta("CLIENTE", true);
        when(usuarios.findByCorreoIgnoreCase("ana@gmail.com")).thenReturn(Optional.of(local));
        var u = servicio.iniciar("sub-123", "ana@gmail.com", true, "Ana");
        assertThat(u).isSameAs(local);
        assertThat(u.getGoogleId()).isEqualTo("sub-123");
        assertThat(u.getPasswordHash()).isEqualTo("$2a$12$hashexistente");
    }

    @Test void nuncaVinculaCuentasAdministrador() {
        when(usuarios.findByCorreoIgnoreCase("ana@gmail.com")).thenReturn(Optional.of(cuenta("ADMIN", true)));
        assertThatThrownBy(() -> servicio.iniciar("sub-123", "ana@gmail.com", true, "Ana"))
                .isInstanceOf(AccesoGoogleException.class);
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test void rechazaCuentasDesactivadas() {
        when(usuarios.findByCorreoIgnoreCase("ana@gmail.com")).thenReturn(Optional.of(cuenta("CLIENTE", false)));
        assertThatThrownBy(() -> servicio.iniciar("sub-123", "ana@gmail.com", true, "Ana"))
                .isInstanceOf(AccesoGoogleException.class);
    }

    @Test void rechazaCuentaYaVinculadaAOtroGoogle() {
        var local = cuenta("CLIENTE", true);
        local.setGoogleId("otro-sub");
        when(usuarios.findByCorreoIgnoreCase("ana@gmail.com")).thenReturn(Optional.of(local));
        assertThatThrownBy(() -> servicio.iniciar("sub-123", "ana@gmail.com", true, "Ana"))
                .isInstanceOf(AccesoGoogleException.class);
    }

    @Test void recortaNombresMuyLargosAlLimiteDeLaTabla() {
        var u = servicio.iniciar("sub-9", "larga@gmail.com", true, "N".repeat(300));
        assertThat(u.getNombre()).hasSize(120);
    }

    @Test void usaLaParteLocalDelCorreoSiGoogleNoEntregaNombre() {
        var u = servicio.iniciar("sub-8", "maria.lopez@gmail.com", true, null);
        assertThat(u.getNombre()).isEqualTo("maria.lopez");
    }
}
