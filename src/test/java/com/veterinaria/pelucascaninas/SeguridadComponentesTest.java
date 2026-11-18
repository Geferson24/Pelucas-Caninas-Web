package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.config.AdministradorInicialConfig;
import com.veterinaria.pelucascaninas.dto.UsuarioFormulario;
import com.veterinaria.pelucascaninas.entity.UsuarioEntity;
import com.veterinaria.pelucascaninas.repository.UsuarioRepository;
import com.veterinaria.pelucascaninas.service.ContrasenaService;
import com.veterinaria.pelucascaninas.service.UsuarioService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.Optional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SeguridadComponentesTest {
    private static ValidatorFactory factory;
    @BeforeAll static void preparar() { factory = Validation.buildDefaultValidatorFactory(); }
    @AfterAll static void cerrar() { factory.close(); }

    @Test void bcryptUsaSalAleatoriaYNoPermiteTruncamientoDeClaves() {
        var contrasenas = new ContrasenaService();
        String raw = "a".repeat(72);
        String hash = contrasenas.encode(raw);
        assertThat(hash).startsWith("$2a$12$").hasSize(60).isNotEqualTo(contrasenas.encode(raw));
        assertThat(contrasenas.matches(raw, hash)).isTrue();
        assertThat(contrasenas.matches(raw + "b", hash)).isFalse();
        assertThat(contrasenas.matches("otra-clave", hash)).isFalse();
        assertThat(contrasenas.upgradeEncoding(hash)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "texto-plano", "{noop}clave", "pbkdf2_sha256$600000$invalido$invalido",
            "pbkdf2_sha256$1$sal$hash", "$2a$99$....................................................."})
    void hashesInvalidosNoAutentican(String hash) {
        assertThat(new ContrasenaService().matches("clave", hash)).isFalse();
    }

    @Test void formularioRechazaClaveQueSupera72BytesAunqueTengaMenosCaracteres() {
        var form = formulario("á".repeat(37));
        assertThat(factory.getValidator().validate(form)).extracting(v -> v.getPropertyPath().toString())
                .contains("contrasenaCompatible");
        form.setContrasena("á".repeat(36));
        assertThat(factory.getValidator().validate(form)).isEmpty();
    }

    @Test void altaInicialEstaDeshabilitadaPorDefecto() {
        var usuarios = mock(UsuarioRepository.class);
        var servicio = mock(UsuarioService.class);
        var config = new AdministradorInicialConfig(usuarios, servicio, factory.getValidator());
        config.run(new DefaultApplicationArguments());
        verifyNoInteractions(usuarios, servicio);
    }

    @Test void altaInicialNoCambiaUnAdminActivoAunqueLasVariablesNoSeanValidas() {
        var usuarios = mock(UsuarioRepository.class);
        var servicio = mock(UsuarioService.class);
        when(usuarios.existsByRolAndActivoTrue("ADMIN")).thenReturn(true);
        var config = configurar(usuarios, servicio, "");
        config.run(new DefaultApplicationArguments());
        verifyNoInteractions(servicio);
        verify(usuarios, never()).findByCorreoIgnoreCase(anyString());
    }

    @Test void altaInicialCreaSoloUnAdminConLosDatosIndicados() {
        var usuarios = mock(UsuarioRepository.class);
        var servicio = mock(UsuarioService.class);
        when(usuarios.findByCorreoIgnoreCase("admin@example.com")).thenReturn(Optional.empty());
        configurar(usuarios, servicio, "ClaveInicial2026!").run(new DefaultApplicationArguments());
        var form = ArgumentCaptor.forClass(UsuarioFormulario.class);
        verify(servicio).guardar(isNull(), form.capture());
        assertThat(form.getValue().getCorreo()).isEqualTo("admin@example.com");
        assertThat(form.getValue().getRol()).isEqualTo("ADMIN");
        assertThat(form.getValue().getActivo()).isTrue();
    }

    @Test void altaInicialPuedeActivarElAdminDesactivadoDelScript() {
        var usuarios = mock(UsuarioRepository.class);
        var servicio = mock(UsuarioService.class);
        var existente = new UsuarioEntity(); existente.setId(42); existente.setRol("ADMIN");
        when(usuarios.findByCorreoIgnoreCase("admin@example.com")).thenReturn(Optional.of(existente));
        configurar(usuarios, servicio, "ClaveInicial2026!").run(new DefaultApplicationArguments());
        verify(servicio).guardar(eq(42), any(UsuarioFormulario.class));
    }

    @Test void altaInicialNuncaElevaUnaCuentaDeCliente() {
        var usuarios = mock(UsuarioRepository.class);
        var servicio = mock(UsuarioService.class);
        var existente = new UsuarioEntity(); existente.setRol("CLIENTE");
        when(usuarios.findByCorreoIgnoreCase("admin@example.com")).thenReturn(Optional.of(existente));
        var config = configurar(usuarios, servicio, "ClaveInicial2026!");
        assertThatThrownBy(() -> config.run(new DefaultApplicationArguments())).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(servicio);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "corta", "       ", "ááááááááááááááááááááááááááááááááááááá"})
    void altaInicialRechazaCredencialesInvalidasSinImprimirLaClave(String clave) {
        var usuarios = mock(UsuarioRepository.class);
        var servicio = mock(UsuarioService.class);
        var config = configurar(usuarios, servicio, clave);
        var error = catchThrowable(() -> config.run(new DefaultApplicationArguments()));
        assertThat(error).isInstanceOf(IllegalStateException.class);
        if (!clave.isBlank()) assertThat(error.getMessage()).doesNotContain(clave);
        verifyNoInteractions(servicio);
    }

    private AdministradorInicialConfig configurar(UsuarioRepository usuarios, UsuarioService servicio, String clave) {
        var config = new AdministradorInicialConfig(usuarios, servicio, factory.getValidator());
        ReflectionTestUtils.setField(config, "habilitado", true);
        ReflectionTestUtils.setField(config, "nombre", "Administrador");
        ReflectionTestUtils.setField(config, "correo", "admin@example.com");
        ReflectionTestUtils.setField(config, "contrasena", clave);
        return config;
    }

    private UsuarioFormulario formulario(String clave) {
        var form = new UsuarioFormulario();
        form.setNombre("Familia de pruebas"); form.setCorreo("familia@example.com");
        form.setContrasena(clave); form.setActivo(true);
        return form;
    }
}
