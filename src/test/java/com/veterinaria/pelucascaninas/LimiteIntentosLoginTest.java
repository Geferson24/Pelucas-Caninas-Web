package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.security.LimiteIntentosLogin;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class LimiteIntentosLoginTest {
    static class Reloj extends Clock {
        Instant ahora = Instant.parse("2026-10-31T12:00:00Z");
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return ahora; }
    }
    @Test void cuentaNormalizadaQuedaBloqueadaYLaEsperaNoSeProlonga() {
        var reloj = new Reloj(); var limite = new LimiteIntentosLogin(5, 20, Duration.ofMinutes(15), Duration.ofMinutes(5), reloj);
        for (int i=0;i<5;i++) limite.fallo(" Familia@Example.com ", "ip-uno");
        assertThat(limite.bloqueado("familia@example.com", "ip-dos")).isTrue();
        reloj.ahora = reloj.ahora.plusSeconds(299);
        limite.fallo("familia@example.com", "ip-uno");
        assertThat(limite.bloqueado("familia@example.com", "ip-dos")).isTrue();
        reloj.ahora = reloj.ahora.plusSeconds(1);
        assertThat(limite.bloqueado("familia@example.com", "ip-dos")).isFalse();
    }
    @Test void cambiarDeCorreoNoEvitaElLimiteDeIpYUnExitoNoLimpiaLaIp() {
        var reloj = new Reloj(); var limite = new LimiteIntentosLogin(5, 3, Duration.ofMinutes(15), Duration.ofMinutes(5), reloj);
        for (int i=0;i<3;i++) limite.fallo("inexistente"+i+"@example.com", "misma-ip");
        limite.exito("inexistente0@example.com");
        assertThat(limite.bloqueado("otra@example.com", "misma-ip")).isTrue();
        assertThat(limite.bloqueado("otra@example.com", "ip-diferente")).isFalse();
    }
    @Test void exitoReiniciaElContadorDeLaCuentaYLaVentanaCaduca() {
        var reloj = new Reloj(); var limite = new LimiteIntentosLogin(3, 100, Duration.ofMinutes(15), Duration.ofMinutes(5), reloj);
        limite.fallo("a@example.com", "ip"); limite.fallo("a@example.com", "ip"); limite.exito("A@example.com");
        limite.fallo("a@example.com", "ip"); limite.fallo("a@example.com", "ip");
        assertThat(limite.bloqueado("a@example.com", "ip")).isFalse();
        reloj.ahora = reloj.ahora.plusSeconds(901);
        limite.fallo("a@example.com", "ip");
        assertThat(limite.bloqueado("a@example.com", "ip")).isFalse();
    }
}
