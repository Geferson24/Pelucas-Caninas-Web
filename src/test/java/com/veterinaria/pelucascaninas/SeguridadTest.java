package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.service.ContrasenaService;
import java.net.*;
import java.net.http.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SeguridadTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ContrasenaService contrasenas;
    private final List<String> correos = new ArrayList<>();
    private static final String CLAVE = "UnaClaveDePrueba2026!";

    private String cuenta(String rol, boolean activa, String hash) {
        String correo = "seguridad-" + UUID.randomUUID() + "@example.com";
        jdbc.update("INSERT INTO usuario(nombre,correo,password_hash,rol,activo) VALUES (?,?,?,?,?)",
                "Familia de pruebas", correo, hash, rol, activa);
        correos.add(correo);
        return correo;
    }

    @AfterEach void limpiar() {
        correos.forEach(c -> jdbc.update("DELETE FROM usuario WHERE correo=?", c));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/productos", "/servicios", "/nosotros", "/contacto", "/libro-reclamaciones",
            "/politica-privacidad", "/terminos", "/login", "/css/style-admin.css", "/js/theme.js", "/img/img-login.webp"})
    void paginasYRecursosPublicosSonAccesiblesSinSesion(String ruta) throws Exception {
        assertThat(new Navegador().get(ruta).statusCode()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin", "/admin/usuarios", "/admin/clientes", "/admin/mascotas", "/admin/citas",
            "/admin/pedidos", "/admin/detalles-pedido", "/admin/reclamos", "/admin/categorias", "/admin/productos",
            "/admin/servicios", "/mi-cuenta", "/actuator/health"})
    void visitanteEsRedirigidoAlLogin(String ruta) throws Exception {
        var respuesta = new Navegador().get(ruta);
        assertThat(respuesta.statusCode()).isEqualTo(302);
        assertThat(respuesta.headers().firstValue("location").orElseThrow()).endsWith("/login");
    }

    @Test void adminAccedeATodosLosModulosConSesionRenovadaYCierraSesion() throws Exception {
        String correo = cuenta("ADMIN", true, contrasenas.encode(CLAVE));
        var navegador = new Navegador();
        navegador.get("/login");
        String anterior = navegador.idSesion();
        var login = navegador.login("  " + correo.toUpperCase(Locale.ROOT) + "  ", CLAVE);
        assertThat(login.statusCode()).isEqualTo(302);
        assertThat(navegador.idSesion()).isNotBlank().isNotEqualTo(anterior);
        for (String ruta : List.of("", "usuarios", "clientes", "mascotas", "citas", "pedidos", "detalles-pedido",
                "reclamos", "categorias", "productos", "servicios")) {
            var pagina = navegador.get("/admin" + (ruta.isEmpty() ? "" : "/" + ruta));
            assertThat(pagina.statusCode()).isEqualTo(200);
            assertThat(pagina.body()).contains("Cerrar sesión", "name=\"_csrf\"", "Familia de pruebas").doesNotContain("password_hash");
        }
        // GET no puede cerrar la sesión.
        navegador.get("/logout");
        assertThat(navegador.get("/admin").statusCode()).isEqualTo(200);
        var logout = navegador.post("/logout", Map.of(), true);
        assertThat(logout.statusCode()).isEqualTo(302);
        assertThat(logout.headers().firstValue("location").orElseThrow()).endsWith("/login?logout");
        assertThat(navegador.get("/admin").statusCode()).isEqualTo(302);
        assertThat(navegador.get("/login?logout").body()).contains("Cerraste sesión correctamente");
    }

    @Test void clienteVeSoloSuCuentaYNoPuedeLeerNiModificarNingunModuloAdmin() throws Exception {
        String correo = cuenta("CLIENTE", true, contrasenas.encode(CLAVE));
        String otro = cuenta("CLIENTE", true, contrasenas.encode(CLAVE));
        var navegador = new Navegador(); navegador.login(correo, CLAVE);
        var propia = navegador.get("/mi-cuenta?id=1");
        assertThat(propia.statusCode()).isEqualTo(200);
        assertThat(propia.body()).contains(correo, "Cerrar sesión", "Cliente").doesNotContain(otro, "password_hash", "$2a$");
        long cantidad = jdbc.queryForObject("SELECT COUNT(*) FROM usuario", Long.class);
        for (String ruta : List.of("usuarios", "clientes", "mascotas", "citas", "pedidos", "detalles-pedido", "reclamos", "categorias", "productos", "servicios")) {
            assertThat(navegador.get("/admin/" + ruta).statusCode()).isEqualTo(403);
            assertThat(navegador.post("/admin/" + ruta, Map.of(), true).statusCode()).isEqualTo(403);
            assertThat(navegador.post("/admin/" + ruta + "/1", Map.of(), true).statusCode()).isEqualTo(403);
            assertThat(navegador.post("/admin/" + ruta + "/1/eliminar", Map.of(), true).statusCode()).isEqualTo(403);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario", Long.class)).isEqualTo(cantidad);
        assertThat(navegador.get("/actuator/health").statusCode()).isEqualTo(403);
        assertThat(navegador.get("/login").statusCode()).isEqualTo(302);
    }

    @Test void credencialesIncorrectasCuentasDesactivadasYSinHashNoInicianSesion() throws Exception {
        String hash = contrasenas.encode(CLAVE);
        String activa = cuenta("ADMIN", true, hash);
        String inactiva = cuenta("ADMIN", false, hash);
        String sinHash = cuenta("CLIENTE", false, null);
        String invalida = cuenta("CLIENTE", true, "formato-no-admitido");
        for (var par : List.of(Map.entry(activa, "OtraClaveIncorrecta"), Map.entry(inactiva, CLAVE),
                Map.entry(sinHash, CLAVE), Map.entry(invalida, CLAVE), Map.entry("no-existe@example.com", CLAVE))) {
            var navegador = new Navegador();
            var login = navegador.login(par.getKey(), par.getValue());
            assertThat(login.headers().firstValue("location").orElseThrow()).endsWith("/login?error");
            assertThat(navegador.get("/login?error").body()).contains("No pudimos iniciar sesión").doesNotContain(par.getKey(), hash, CLAVE);
            assertThat(navegador.get("/admin").statusCode()).isEqualTo(302);
        }
    }

    @Test void csrfProtegeLoginCrudYCierreDeSesion() throws Exception {
        var anonimo = new Navegador();
        assertThat(anonimo.post("/login", Map.of("username", "a@example.com", "password", CLAVE), false).statusCode()).isEqualTo(403);
        String correo = cuenta("ADMIN", true, contrasenas.encode(CLAVE));
        var navegador = new Navegador(); navegador.login(correo, CLAVE);
        long cantidad = jdbc.queryForObject("SELECT COUNT(*) FROM categoria_producto", Long.class);
        assertThat(navegador.post("/admin/categorias", Map.of("nombre", "Invalida", "codigo", "invalida"), false).statusCode()).isEqualTo(403);
        assertThat(navegador.post("/logout", Map.of(), false).statusCode()).isEqualTo(403);
        assertThat(navegador.get("/admin").statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM categoria_producto", Long.class)).isEqualTo(cantidad);
    }

    @Test void loginAnteriorMigraPBKDF2ABcryptSinRequerirCambiarLaClave() throws Exception {
        String viejo = pbkdf2(CLAVE);
        String correo = cuenta("ADMIN", true, viejo);
        var navegador = new Navegador(); navegador.login(correo, CLAVE);
        assertThat(navegador.get("/admin").statusCode()).isEqualTo(200);
        String nuevo = jdbc.queryForObject("SELECT password_hash FROM usuario WHERE correo=?", String.class, correo);
        assertThat(nuevo).startsWith("$2a$12$").isNotEqualTo(viejo);
        assertThat(contrasenas.matches(CLAVE, nuevo)).isTrue();
        assertThat(new Navegador().login(correo, CLAVE).headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta");
    }

    @Test void claveAnteriorMayorDe72BytesConservaAcceso() throws Exception {
        String larga = "á".repeat(50);
        String correo = cuenta("CLIENTE", true, pbkdf2(larga));
        var navegador = new Navegador(); navegador.login(correo, larga);
        assertThat(navegador.get("/mi-cuenta").statusCode()).isEqualTo(200);
        assertThat(contrasenas.matches(larga, jdbc.queryForObject("SELECT password_hash FROM usuario WHERE correo=?", String.class, correo))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"activo", "rol", "correo", "password_hash", "eliminado"})
    void cambiarLaSeguridadDeLaCuentaRevocaSuSesionAnterior(String campo) throws Exception {
        String correo = cuenta("ADMIN", true, contrasenas.encode(CLAVE));
        var navegador = new Navegador(); navegador.login(correo, CLAVE);
        switch (campo) {
            case "activo" -> jdbc.update("UPDATE usuario SET activo=false WHERE correo=?", correo);
            case "rol" -> jdbc.update("UPDATE usuario SET rol='CLIENTE' WHERE correo=?", correo);
            case "correo" -> {
                String nuevo = "cambiado-" + correo; correos.add(nuevo);
                jdbc.update("UPDATE usuario SET correo=? WHERE correo=?", nuevo, correo);
            }
            case "password_hash" -> jdbc.update("UPDATE usuario SET password_hash=? WHERE correo=?", contrasenas.encode("NuevaClave2026!"), correo);
            default -> jdbc.update("DELETE FROM usuario WHERE correo=?", correo);
        }
        var respuesta = navegador.get("/admin/usuarios");
        assertThat(respuesta.statusCode()).isEqualTo(302);
        assertThat(respuesta.headers().firstValue("location").orElseThrow()).endsWith("/login?sesion");
        assertThat(navegador.get("/admin").statusCode()).isEqualTo(302);
    }

    private String pbkdf2(String raw) throws Exception {
        byte[] sal = new byte[16]; new java.security.SecureRandom().nextBytes(sal);
        var spec = new PBEKeySpec(raw.toCharArray(), sal, 600_000, 256);
        try {
            return "pbkdf2_sha256$600000$" + Base64.getEncoder().encodeToString(sal) + "$"
                    + Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());
        } finally { spec.clearPassword(); }
    }

    private class Navegador {
        final CookieManager cookies = new CookieManager();
        final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
        String csrf;
        URI uri(String path) { return URI.create("http://localhost:" + port + path); }
        HttpResponse<String> get(String path) throws Exception {
            var respuesta = http.send(HttpRequest.newBuilder(uri(path)).header("Accept", "text/html").GET().build(), HttpResponse.BodyHandlers.ofString());
            if (respuesta.body().contains("name=\"_csrf\"")) csrf = AdminHttpTest.token(respuesta.body());
            return respuesta;
        }
        HttpResponse<String> post(String path, Map<String, String> datos, boolean proteger) throws Exception {
            var campos = new HashMap<>(datos);
            if (proteger) campos.put("_csrf", csrf);
            return http.send(HttpRequest.newBuilder(uri(path)).header("Accept", "text/html")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(AdminHttpTest.codificar(campos))).build(), HttpResponse.BodyHandlers.ofString());
        }
        HttpResponse<String> login(String correo, String clave) throws Exception {
            get("/login");
            var respuesta = post("/login", Map.of("username", correo, "password", clave), true);
            String destino = respuesta.headers().firstValue("location").orElse("");
            if (destino.endsWith("/mi-cuenta")) {
                var cuenta = get("/mi-cuenta");
                if (cuenta.statusCode() == 302) get("/admin");
            }
            return respuesta;
        }
        String idSesion() {
            return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("JSESSIONID"))
                    .map(HttpCookie::getValue).findFirst().orElse("");
        }
    }
}
