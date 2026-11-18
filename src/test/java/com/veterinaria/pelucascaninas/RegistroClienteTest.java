package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.dto.RegistroClienteFormulario;
import com.veterinaria.pelucascaninas.service.ContrasenaService;
import com.veterinaria.pelucascaninas.service.RegistroClienteService;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RegistroClienteTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ContrasenaService claves;
    @Autowired RegistroClienteService registro;
    final List<String> correos = new ArrayList<>();
    final List<Integer> fichas = new ArrayList<>();
    static final String CLAVE = "RegistroDePrueba2026!";

    String correo() {
        String c = "registro-" + UUID.randomUUID() + "@example.com";
        correos.add(c);
        return c;
    }

    Map<String,String> datos(String correo) {
        return new HashMap<>(Map.of("nombres", "Camila", "apellidos", "García", "telefono", "987654321",
                "correo", correo, "contrasena", CLAVE, "confirmarContrasena", CLAVE));
    }

    @AfterEach void limpiar() {
        for (String correo : correos) {
            jdbc.update("DELETE c FROM cliente c JOIN usuario u ON c.id_usuario=u.id_usuario WHERE u.correo=?", correo);
            jdbc.update("DELETE FROM usuario WHERE correo=?", correo);
        }
        fichas.forEach(id -> jdbc.update("DELETE FROM cliente WHERE id_cliente=?", id));
    }

    @Test void loginEnlazaElRegistroPublicoConCsrfYEstiloCompartido() throws Exception {
        var n = new Navegador();
        assertThat(n.get("/login").body()).contains("href=\"/registro\"", "Crear cuenta").doesNotContain("Solicítala al administrador");
        var r = n.get("/registro");
        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.body()).contains("img-login.webp", "style-registro.css", "action=\"/registro\"", "name=\"_csrf\"", "new-password")
                .doesNotContain("th:replace", "name=\"rol\"", "name=\"activo\"");
    }

    @Test void creaUsuarioBcryptYPerfilPropioIgnoraPrivilegiosYPermiteIniciarSesion() throws Exception {
        String c = correo(); var n = new Navegador(); n.get("/registro");
        var form = datos("  " + c.toUpperCase(Locale.ROOT) + "  ");
        form.put("nombres", "  Camila  "); form.put("rol", "ADMIN"); form.put("activo", "false");
        form.put("id", "1"); form.put("idUsuario", "1"); form.put("passwordHash", "inyectado");
        var r = n.post("/registro", form, true);
        assertThat(r.statusCode()).isEqualTo(302);
        assertThat(r.headers().firstValue("location").orElseThrow()).endsWith("/login");
        var u = jdbc.queryForMap("SELECT * FROM usuario WHERE correo=?", c);
        assertThat(u.get("nombre")).isEqualTo("Camila");
        assertThat(u.get("rol")).isEqualTo("CLIENTE");
        assertThat((Boolean)u.get("activo")).isTrue();
        String hash = (String)u.get("password_hash");
        assertThat(hash).startsWith("$2a$12$").isNotEqualTo(CLAVE);
        assertThat(claves.matches(CLAVE, hash)).isTrue();
        var perfil = jdbc.queryForMap("SELECT * FROM cliente WHERE id_usuario=?", u.get("id_usuario"));
        assertThat(perfil.get("nombres")).isEqualTo("Camila");
        assertThat(perfil.get("apellidos")).isEqualTo("García");
        assertThat(perfil.get("correo")).isEqualTo(c);
        assertThat(perfil.get("telefono")).isEqualTo("987654321");
        assertThat(n.get("/login").body()).contains("Tu cuenta fue creada").doesNotContain(hash, CLAVE);
        assertThat(n.post("/login", Map.of("username", c, "password", CLAVE), true).statusCode()).isEqualTo(302);
        assertThat(org.springframework.web.util.HtmlUtils.htmlUnescape(n.get("/mi-cuenta/perfil").body()))
                .contains("García", "987654321");
        assertThat(n.get("/admin").statusCode()).isEqualTo(403);
    }

    @Test void correoDuplicadoInclusoInactivoNoReemplazaLaCuentaNiCreaPerfilExtra() throws Exception {
        String c = correo(); var n = new Navegador(); n.get("/registro");
        assertThat(n.post("/registro", datos(c), true).statusCode()).isEqualTo(302);
        String hash = jdbc.queryForObject("SELECT password_hash FROM usuario WHERE correo=?", String.class, c);
        jdbc.update("UPDATE usuario SET activo=false WHERE correo=?", c);
        var otro = new Navegador(); otro.get("/registro");
        var r = otro.post("/registro", datos(c.toUpperCase(Locale.ROOT)), true);
        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.body()).contains("Ya existe una cuenta").doesNotContain(CLAVE, hash);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE correo=?", Integer.class, c)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cliente c JOIN usuario u ON c.id_usuario=u.id_usuario WHERE u.correo=?", Integer.class, c)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM usuario WHERE correo=?", String.class, c)).isEqualTo(hash);
        assertThat(jdbc.queryForObject("SELECT activo FROM usuario WHERE correo=?", Boolean.class, c)).isFalse();
    }

    static Stream<Map.Entry<String,String>> invalidos() {
        return Stream.of(Map.entry("nombres", " "), Map.entry("nombres", "n".repeat(81)),
                Map.entry("apellidos", "a".repeat(81)), Map.entry("telefono", "abc"), Map.entry("telefono", ""),
                Map.entry("correo", "no-es-correo"), Map.entry("contrasena", "corta"),
                Map.entry("contrasena", " ".repeat(8)), Map.entry("contrasena", "á".repeat(37)),
                Map.entry("contrasena", "a".repeat(73)), Map.entry("confirmarContrasena", "OtraClave2026!"),
                Map.entry("confirmarContrasena", ""));
    }

    @ParameterizedTest @MethodSource("invalidos")
    void validacionesDelServidorRechazanDatosSinCrearUsuario(Map.Entry<String,String> invalido) throws Exception {
        String c = correo(); var n = new Navegador(); n.get("/registro");
        var form = datos(c); form.put(invalido.getKey(), invalido.getValue());
        if (invalido.getKey().equals("contrasena")) form.put("confirmarContrasena", invalido.getValue());
        long antes = jdbc.queryForObject("SELECT COUNT(*) FROM usuario", Long.class);
        var r = n.post("/registro", form, true);
        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.body()).contains("Revisa los datos para crear tu cuenta").doesNotContain("value=\"" + CLAVE + "\"");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario", Long.class)).isEqualTo(antes);
    }

    @Test void csrfEsObligatorio() throws Exception {
        String c = correo(); var n = new Navegador(); n.get("/registro");
        assertThat(n.post("/registro", datos(c), false).statusCode()).isEqualTo(403);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE correo=?", Integer.class, c)).isZero();
    }

    @Test void noVinculaClientesExistentesPorCorreoDeContacto() throws Exception {
        String c = correo();
        jdbc.update("INSERT INTO cliente(nombres,telefono,correo) VALUES ('Ficha antigua','987654321',?)", c);
        int antiguo = jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE correo=?", Integer.class, c);
        fichas.add(antiguo);
        var n = new Navegador(); n.get("/registro");
        assertThat(n.post("/registro", datos(c), true).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT id_usuario FROM cliente WHERE id_cliente=?", Integer.class, antiguo)).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cliente WHERE correo=?", Integer.class, c)).isEqualTo(2);
    }

    @Test void usuarioAutenticadoNoPuedeCrearOtraCuentaDesdeElRegistro() throws Exception {
        String c = correo(), otro = correo(); var n = new Navegador(); n.get("/registro");
        n.post("/registro", datos(c), true); n.get("/login");
        n.post("/login", Map.of("username", c, "password", CLAVE), true); n.get("/mi-cuenta");
        assertThat(n.get("/registro").headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta");
        assertThat(n.post("/registro", datos(otro), true).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE correo=?", Integer.class, otro)).isZero();
    }

    @Test void dosRegistrosSimultaneosDelMismoCorreoSoloCreanUnaCuenta() throws Exception {
        String c = correo(); var uno = new Navegador(); var dos = new Navegador();
        uno.get("/registro"); dos.get("/registro");
        var inicio = new CyclicBarrier(2);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = executor.submit(() -> { inicio.await(); return uno.post("/registro", datos(c), true); });
            var b = executor.submit(() -> { inicio.await(); return dos.post("/registro", datos(c), true); });
            assertThat(List.of(a.get(30, TimeUnit.SECONDS).statusCode(), b.get(30, TimeUnit.SECONDS).statusCode()))
                    .containsExactlyInAnyOrder(200, 302);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE correo=?", Integer.class, c)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cliente c JOIN usuario u ON c.id_usuario=u.id_usuario WHERE u.correo=?", Integer.class, c)).isEqualTo(1);
    }

    @Test void falloAlGuardarPerfilRevierteTambienLaCuenta() {
        String c = correo(); var form = new RegistroClienteFormulario();
        form.setNombres("Cliente de prueba"); form.setCorreo(c); form.setContrasena(CLAVE);
        // Simula un fallo de persistencia del perfil tras insertar el usuario.
        form.setTelefono("teléfono inválido");
        assertThatThrownBy(() -> registro.registrar(form)).isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE correo=?", Integer.class, c)).isZero();
    }

    class Navegador {
        final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        String csrf;
        URI uri(String ruta) { return URI.create("http://localhost:" + port + ruta); }
        HttpResponse<String> get(String ruta) throws Exception {
            var r = http.send(HttpRequest.newBuilder(uri(ruta)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (r.body().contains("name=\"_csrf\"")) csrf = AdminHttpTest.token(r.body());
            return r;
        }
        HttpResponse<String> post(String ruta, Map<String,String> datos, boolean proteger) throws Exception {
            var campos = new HashMap<>(datos);
            if (proteger) campos.put("_csrf", csrf);
            return http.send(HttpRequest.newBuilder(uri(ruta)).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(AdminHttpTest.codificar(campos))).build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
