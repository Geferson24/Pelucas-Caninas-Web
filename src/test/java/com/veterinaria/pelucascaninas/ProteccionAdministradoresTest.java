package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.dto.UsuarioFormulario;
import com.veterinaria.pelucascaninas.service.*;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProteccionAdministradoresTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ContrasenaService claves;
    @Autowired UsuarioService usuarios;
    final List<Integer> ids = new ArrayList<>();
    static final String CLAVE = "AdminDePrueba2026!";
    int propio;
    Navegador navegador;

    @BeforeEach void preparar() throws Exception {
        propio = crear("ADMIN", true);
        navegador = new Navegador(); navegador.login(propio);
    }
    @AfterEach void limpiar() { ids.forEach(id -> jdbc.update("DELETE FROM usuario WHERE id_usuario=?", id)); }

    int crear(String rol, boolean activo) {
        String correo = "proteccion-" + UUID.randomUUID() + "@example.com";
        jdbc.update("INSERT INTO usuario(nombre,correo,password_hash,rol,activo) VALUES (?,?,?,?,?)",
                "Administrador de prueba", correo, claves.encode(CLAVE), rol, activo);
        int id = jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE correo=?", Integer.class, correo);
        ids.add(id); return id;
    }
    Map<String,String> datos(int id) {
        var u = jdbc.queryForMap("SELECT * FROM usuario WHERE id_usuario=?", id);
        return new HashMap<>(Map.of("nombre", (String)u.get("nombre"), "correo", (String)u.get("correo"),
                "rol", (String)u.get("rol"), "activo", u.get("activo").toString(), "contrasena", ""));
    }
    long activos() { return jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE rol='ADMIN' AND activo=true", Long.class); }

    @Test void noPermiteEliminarLaCuentaPropiaAunqueExistaOtroAdministrador() throws Exception {
        crear("ADMIN", true);
        var r = navegador.post("/admin/usuarios/"+propio+"/eliminar", Map.of());
        assertThat(r.statusCode()).isEqualTo(302);
        assertThat(navegador.get("/admin/usuarios").body()).contains("No puedes eliminar tu propia cuenta");
        assertThat(activos()).isEqualTo(2);
        assertThat(navegador.get("/admin").statusCode()).isEqualTo(200);
    }

    @ParameterizedTest @ValueSource(strings={"rol", "activo", "ambos"})
    void noPermiteRetirarElAccesoPropioNiGuardaOtrosCamposDelPost(String cambio) throws Exception {
        crear("ADMIN", true);
        var original = jdbc.queryForMap("SELECT * FROM usuario WHERE id_usuario=?", propio);
        var form = datos(propio); form.put("nombre", "Cambio que debe revertirse");
        form.put("contrasena", "OtraClaveDePrueba2026!");
        if (!cambio.equals("activo")) form.put("rol", "CLIENTE");
        if (!cambio.equals("rol")) form.put("activo", "false");
        var r = navegador.post("/admin/usuarios/"+propio, form);
        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.body()).contains(cambio.equals("activo") ? "No puedes desactivar tu propia cuenta" : "No puedes cambiar tu propio rol");
        assertThat(jdbc.queryForMap("SELECT * FROM usuario WHERE id_usuario=?", propio)).isEqualTo(original);
        assertThat(navegador.get("/admin").statusCode()).isEqualTo(200);
    }

    @Test void panelProtegeLosControlesPropiosYPermiteActualizarOtrosDatos() throws Exception {
        var lista = navegador.get("/admin/usuarios").body();
        assertThat(lista).contains("Tu cuenta · protegida").doesNotContain("action=\"/admin/usuarios/"+propio+"/eliminar\"");
        String pagina = navegador.get("/admin/usuarios/"+propio+"/editar").body();
        assertThat(pagina).contains("Acceso protegido", "type=\"hidden\" name=\"rol\" value=\"ADMIN\"", "disabled=\"disabled\"");
        var form = datos(propio); form.put("nombre", "Nombre actualizado");
        assertThat(navegador.post("/admin/usuarios/"+propio, form).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT nombre FROM usuario WHERE id_usuario=?", String.class, propio)).isEqualTo("Nombre actualizado");
        assertThat(activos()).isEqualTo(1);
    }

    @ParameterizedTest @ValueSource(strings={"eliminar", "desactivar", "rol"})
    void ultimoAdminEstaProtegidoTambienEnElServicioSinSesionWeb(String cambio) {
        crear("ADMIN", false); crear("CLIENTE", true);
        var original = jdbc.queryForMap("SELECT * FROM usuario WHERE id_usuario=?", propio);
        var form = usuarios.formulario(propio);
        form.setNombre("No guardar este nombre");
        if (cambio.equals("rol")) form.setRol("CLIENTE");
        else form.setActivo(false);
        assertThatThrownBy(() -> {
            if (cambio.equals("eliminar")) usuarios.eliminar(propio);
            else usuarios.guardar(propio, form);
        }).isInstanceOf(FormularioInvalidoException.class).hasMessageContaining("último administrador");
        assertThat(jdbc.queryForMap("SELECT * FROM usuario WHERE id_usuario=?", propio)).isEqualTo(original);
        assertThat(activos()).isEqualTo(1);
    }

    @ParameterizedTest @ValueSource(strings={"eliminar", "desactivar", "rol"})
    void permiteGestionarOtroAdminSiQuedaElAdministradorDeLaSesion(String cambio) throws Exception {
        int otro = crear("ADMIN", true);
        if (cambio.equals("eliminar"))
            assertThat(navegador.post("/admin/usuarios/"+otro+"/eliminar", Map.of()).statusCode()).isEqualTo(302);
        else {
            var form = datos(otro);
            form.put(cambio.equals("rol") ? "rol" : "activo", cambio.equals("rol") ? "CLIENTE" : "false");
            assertThat(navegador.post("/admin/usuarios/"+otro, form).statusCode()).isEqualTo(302);
        }
        assertThat(activos()).isEqualTo(1);
        assertThat(navegador.get("/admin").statusCode()).isEqualTo(200);
    }

    @Test void puedeEliminarUnAdministradorInactivoSinAfectarAlUltimoActivo() throws Exception {
        int otro = crear("ADMIN", false);
        assertThat(navegador.post("/admin/usuarios/"+otro+"/eliminar", Map.of()).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE id_usuario=?", Integer.class, otro)).isZero();
        assertThat(activos()).isEqualTo(1);
    }

    @Test void puedeCrearElPrimerAdminDesdeElMecanismoInterno() {
        jdbc.update("DELETE FROM usuario WHERE id_usuario=?", propio);
        var form = new UsuarioFormulario();
        String correo = "primer-"+UUID.randomUUID()+"@example.com";
        form.setNombre("Primer administrador"); form.setCorreo(correo);
        form.setRol("ADMIN"); form.setActivo(true); form.setContrasena(CLAVE);
        usuarios.guardar(null, form);
        ids.add(jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE correo=?", Integer.class, correo));
        assertThat(activos()).isEqualTo(1);
    }

    @ParameterizedTest @ValueSource(strings={"eliminar", "desactivar", "rol"})
    void cambiosSimultaneosNoRetiranLosDosUltimosAccesos(String cambio) throws Exception {
        int otro = crear("ADMIN", true);
        var inicio = new CyclicBarrier(2);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = executor.submit(() -> retirar(propio, cambio, inicio));
            var b = executor.submit(() -> retirar(otro, cambio, inicio));
            assertThat(List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(activos()).isEqualTo(1);
    }
    boolean retirar(int id, String cambio, CyclicBarrier inicio) throws Exception {
        var form = usuarios.formulario(id);
        if (cambio.equals("rol")) form.setRol("CLIENTE"); else form.setActivo(false);
        inicio.await();
        try {
            if (cambio.equals("eliminar")) usuarios.eliminar(id); else usuarios.guardar(id, form);
            return true;
        } catch (FormularioInvalidoException ex) { return false; }
    }

    class Navegador {
        final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        String csrf;
        URI uri(String ruta) { return URI.create("http://localhost:"+port+ruta); }
        HttpResponse<String> get(String ruta) throws Exception {
            var r = http.send(HttpRequest.newBuilder(uri(ruta)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (r.body().contains("name=\"_csrf\"")) csrf = AdminHttpTest.token(r.body());
            return r;
        }
        HttpResponse<String> post(String ruta, Map<String,String> datos) throws Exception {
            var form = new HashMap<>(datos); form.put("_csrf", csrf);
            return http.send(HttpRequest.newBuilder(uri(ruta)).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(AdminHttpTest.codificar(form))).build(), HttpResponse.BodyHandlers.ofString());
        }
        void login(int id) throws Exception {
            get("/login");
            assertThat(post("/login", Map.of("username", jdbc.queryForObject("SELECT correo FROM usuario WHERE id_usuario=?", String.class, id),
                    "password", CLAVE)).statusCode()).isEqualTo(302);
            assertThat(get("/admin").statusCode()).isEqualTo(200);
        }
    }
}
