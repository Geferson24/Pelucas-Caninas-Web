package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.service.ContrasenaService;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.assertThat;

/** Las pruebas CRUD usan una sesión real y el token de sus formularios. */
abstract class AdminHttpTest {
    @LocalServerPort private int seguridadPort;
    @Autowired private JdbcTemplate seguridadJdbc;
    @Autowired private ContrasenaService seguridadContrasenas;
    protected HttpClient client;
    private String correoAdmin;
    private String csrf;

    @BeforeEach
    void iniciarSesionAdmin() throws Exception {
        correoAdmin = "admin-test-" + UUID.randomUUID() + "@example.com";
        String clave = UUID.randomUUID().toString();
        seguridadJdbc.update("INSERT INTO usuario(nombre,correo,password_hash,rol,activo) VALUES (?,?,?,'ADMIN',true)",
                "Administrador de pruebas", correoAdmin, seguridadContrasenas.generarHash(clave));
        client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        csrf = token(enviarGet("/login").body());
        String body = codificar(conCsrf(Map.of("username", correoAdmin, "password", clave)));
        var login = client.send(HttpRequest.newBuilder(uri("/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(login.statusCode()).isEqualTo(302);
        assertThat(login.headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta");
        var panel = enviarGet("/admin");
        assertThat(panel.statusCode()).isEqualTo(200);
        csrf = token(panel.body());
    }

    @AfterEach
    void retirarAdminDePrueba() {
        if (correoAdmin != null) seguridadJdbc.update("DELETE FROM usuario WHERE correo=?", correoAdmin);
    }

    protected Map<String, String> conCsrf(Map<String, String> datos) {
        var campos = new HashMap<>(datos);
        campos.put("_csrf", csrf);
        return campos;
    }

    static String token(String html) {
        var input = Pattern.compile("<input[^>]*name=\"_csrf\"[^>]*>").matcher(html);
        assertThat(input.find()).withFailMessage("El formulario no contiene CSRF").isTrue();
        var value = Pattern.compile("value=\"([^\"]+)\"").matcher(input.group());
        assertThat(value.find()).isTrue();
        return value.group(1);
    }

    static String codificar(Map<String, String> datos) {
        return datos.entrySet().stream().map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)
                + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8)).collect(Collectors.joining("&"));
    }

    private URI uri(String path) { return URI.create("http://localhost:" + seguridadPort + path); }
    private HttpResponse<String> enviarGet(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
