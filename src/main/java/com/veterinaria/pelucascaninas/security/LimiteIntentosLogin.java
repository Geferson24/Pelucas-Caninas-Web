package com.veterinaria.pelucascaninas.security;

import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Límite por instancia, tanto para cuentas existentes como inexistentes. */
@Component
public class LimiteIntentosLogin {
    private record Intentos(int cantidad, Instant inicio, Instant bloqueoHasta) {
    }

    private final Map<String, Intentos> cuentas = new LinkedHashMap<>(16, 0.75f, true);
    private final Map<String, Intentos> direcciones = new LinkedHashMap<>(16, 0.75f, true);
    private final int maximo, maximoIp;
    private final Duration ventana, bloqueo;
    private final Clock reloj;
    private static final int CAPACIDAD = 10000;

    @Autowired
    public LimiteIntentosLogin(@Value("${app.login.max-intentos:5}") int maximo,
            @Value("${app.login.max-intentos-ip:20}") int maximoIp,
            @Value("${app.login.ventana-segundos:900}") long ventana,
            @Value("${app.login.bloqueo-segundos:300}") long bloqueo) {
        this(maximo, maximoIp, Duration.ofSeconds(ventana), Duration.ofSeconds(bloqueo), Clock.systemUTC());
    }

    public LimiteIntentosLogin(int maximo, int maximoIp, Duration ventana, Duration bloqueo, Clock reloj) {
        if (maximo < 1 || maximoIp < 1 || ventana.isNegative() || ventana.isZero() || bloqueo.isNegative()
                || bloqueo.isZero())
            throw new IllegalArgumentException("Los límites del login deben ser positivos.");
        this.maximo = maximo;
        this.maximoIp = maximoIp;
        this.ventana = ventana;
        this.bloqueo = bloqueo;
        this.reloj = reloj;
    }

    public synchronized boolean bloqueado(String correo, String ip) {
        limpiar();
        return bloqueado(cuentas.get(clave(correo))) || bloqueado(direcciones.get(ip));
    }

    public synchronized void fallo(String correo, String ip) {
        limpiar();
        incrementar(cuentas, clave(correo), maximo);
        incrementar(direcciones, ip, maximoIp);
    }

    public synchronized void exito(String correo) {
        cuentas.remove(clave(correo));
    }

    private boolean bloqueado(Intentos i) {
        return i != null && i.bloqueoHasta() != null && reloj.instant().isBefore(i.bloqueoHasta());
    }

    private void incrementar(Map<String, Intentos> mapa, String clave, int limite) {
        var actual = mapa.get(clave);
        if (bloqueado(actual))
            return; // Los intentos durante la espera no la prolongan.
        int n = actual == null ? 1 : actual.cantidad() + 1;
        mapa.put(clave, new Intentos(n, actual == null ? reloj.instant() : actual.inicio(),
                n >= limite ? reloj.instant().plus(bloqueo) : null));
        if (mapa.size() > CAPACIDAD)
            mapa.remove(mapa.keySet().iterator().next());
    }

    private void limpiar() {
        var ahora = reloj.instant();
        for (var mapa : List.of(cuentas, direcciones))
            mapa.values().removeIf(i -> i.bloqueoHasta() != null
                    ? !ahora.isBefore(i.bloqueoHasta())
                    : !ahora.isBefore(i.inicio().plus(ventana)));
    }

    private String clave(String correo) {
        String normalizado = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(normalizado.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
