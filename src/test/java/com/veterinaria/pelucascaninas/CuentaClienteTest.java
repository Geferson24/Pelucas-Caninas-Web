package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.service.ContrasenaService;
import java.net.*;
import java.net.http.*;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.beans.factory.annotation.Value;
import com.veterinaria.pelucascaninas.service.CuentaClienteService;
import com.veterinaria.pelucascaninas.service.MascotaService;
import com.veterinaria.pelucascaninas.dto.MascotaClienteFormulario;
import java.nio.file.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CuentaClienteTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ContrasenaService contrasenas;
    @Autowired CuentaClienteService cuenta;
    @Autowired MascotaService mantenimientoMascotas;
    @Autowired PlatformTransactionManager transacciones;
    @Value("${app.fotos-mascotas.directorio}") String directorioFotos;
    final List<Integer> usuarios = new ArrayList<>();
    int u1, u2;
    Integer servicioInactivo;
    Navegador uno, dos;
    final String clave = "ClienteDePrueba2026!";

    @BeforeEach void preparar() throws Exception {
        u1 = usuario("CLIENTE"); u2 = usuario("CLIENTE");
        uno = new Navegador(); uno.login(u1); dos = new Navegador(); dos.login(u2);
    }
    int usuario(String rol) {
        String correo = "portal-" + UUID.randomUUID() + "@example.com";
        jdbc.update("INSERT INTO usuario(nombre,correo,password_hash,rol,activo) VALUES (?,?,?,?,true)", "Familia " + correo.substring(7,15), correo, contrasenas.encode(clave), rol);
        int id = jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE correo=?", Integer.class, correo);
        usuarios.add(id); return id;
    }
    @AfterEach void limpiar() throws Exception {
        for (int u : usuarios) {
            for (String foto : jdbc.queryForList("SELECT m.foto FROM mascota m JOIN cliente c ON m.id_cliente=c.id_cliente WHERE c.id_usuario=? AND m.foto IS NOT NULL", String.class, u))
                Files.deleteIfExists(Path.of(directorioFotos).resolve(foto));
            jdbc.update("DELETE c FROM cita c JOIN mascota m ON c.id_mascota=m.id_mascota JOIN cliente cl ON m.id_cliente=cl.id_cliente WHERE cl.id_usuario=?", u);
            jdbc.update("DELETE m FROM mascota m JOIN cliente cl ON m.id_cliente=cl.id_cliente WHERE cl.id_usuario=?", u);
            jdbc.update("DELETE FROM cliente WHERE id_usuario=?", u);
            jdbc.update("DELETE FROM usuario WHERE id_usuario=?", u);
        }
        if (servicioInactivo != null) jdbc.update("DELETE FROM servicio WHERE id_servicio=?", servicioInactivo);
    }
    Map<String,String> perfil(String nombre) { return Map.of("nombres", nombre, "apellidos", "Canina", "telefono", "987654321", "correo", "contacto@example.com"); }
    Map<String,String> mascota(String nombre) { return Map.of("nombre", nombre, "especie", "PERRO", "raza", "Mestiza", "fechaNacimiento", "2020-02-03", "observaciones", "Tranquila"); }
    void completar(Navegador n, String nombre) throws Exception { assertThat(n.post("/mi-cuenta/perfil", perfil(nombre)).statusCode()).isEqualTo(302); n.get("/mi-cuenta/perfil"); }
    int registrar(Navegador n, int u, String nombre) throws Exception {
        assertThat(n.post("/mi-cuenta/mascotas", mascota(nombre)).statusCode()).isEqualTo(302); n.get("/mi-cuenta/mascotas");
        return jdbc.queryForObject("SELECT m.id_mascota FROM mascota m JOIN cliente c ON m.id_cliente=c.id_cliente WHERE c.id_usuario=? AND m.nombre=?", Integer.class, u, nombre);
    }
    String futuro() { return LocalDateTime.now().plusDays(3).withSecond(0).withNano(0).toString(); }
    Map<String,String> solicitud(int mascota, String fecha) { return Map.of("idMascota", ""+mascota, "idServicio", "1", "fecha", fecha, "observaciones", "Primera visita"); }
    int cita(int m, String estado, LocalDateTime fecha) {
        jdbc.update("INSERT INTO cita(id_mascota,id_servicio,fecha,estado) VALUES (?,1,?,?)", m, fecha, estado);
        return jdbc.queryForObject("SELECT MAX(id_cita) FROM cita WHERE id_mascota=?", Integer.class, m);
    }

    @Test void pantallasPrivadasYFlujoSinPerfilSonClaros() throws Exception {
        for (String ruta : List.of("/mi-cuenta", "/mi-cuenta/perfil", "/mi-cuenta/mascotas", "/mi-cuenta/citas")) {
            var r = uno.get(ruta); assertThat(r.statusCode()).isEqualTo(200);
            assertThat(r.body()).contains("Mis mascotas", "Mis citas", "Mi perfil", "Cerrar sesión").doesNotContain("th:replace", "password_hash");
            var anonimo = new Navegador().get(ruta); assertThat(anonimo.statusCode()).isEqualTo(302);
        }
        assertThat(uno.get("/mi-cuenta").body()).contains("Completar mi perfil", "Aún no tienes una próxima visita");
        assertThat(uno.get("/mi-cuenta/mascotas/nueva").headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta/perfil");
        assertThat(uno.post("/mi-cuenta/mascotas", mascota("Sin perfil")).headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta/perfil");
        completar(uno, "Primera familia");
        assertThat(uno.get("/mi-cuenta/citas/nueva").body()).contains("Primero registra a la mascota");
    }

    @Test void perfilCreaUnaSolaFichaPropiaIgnorandoIdentidadRolesYCorreoDeAccesoInyectados() throws Exception {
        completar(dos, "Segunda familia");
        int otro = jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?", Integer.class, u2);
        var datos = new HashMap<>(perfil("Primera familia")); datos.put("idUsuario", ""+u2); datos.put("id", ""+otro); datos.put("rol", "ADMIN"); datos.put("activo", "false"); datos.put("passwordHash", "insegura");
        String correoAcceso = jdbc.queryForObject("SELECT correo FROM usuario WHERE id_usuario=?", String.class, u1);
        assertThat(uno.post("/mi-cuenta/perfil", datos).statusCode()).isEqualTo(302);
        int id = jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?", Integer.class, u1);
        completar(uno, "Primera familia editada");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cliente WHERE id_usuario=?", Integer.class, u1)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?", Integer.class, u1)).isEqualTo(id);
        assertThat(jdbc.queryForObject("SELECT nombres FROM cliente WHERE id_cliente=?", String.class, otro)).isEqualTo("Segunda familia");
        assertThat(jdbc.queryForObject("SELECT correo FROM usuario WHERE id_usuario=?", String.class, u1)).isEqualTo(correoAcceso);
        assertThat(jdbc.queryForObject("SELECT rol FROM usuario WHERE id_usuario=?", String.class, u1)).isEqualTo("CLIENTE");
        assertThat(uno.get("/mi-cuenta/perfil").body()).contains("Primera familia editada", "987654321", correoAcceso).doesNotContain("Segunda familia");
    }

    @Test void reutilizaLaFichaQueVinculoElAdministrador() throws Exception {
        jdbc.update("INSERT INTO cliente(id_usuario,nombres,apellidos,telefono,correo) VALUES (?,?,?,?,?)", u1, "Ficha existente", "Canina", "999888777", "existente@example.com");
        int id = jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?", Integer.class, u1);
        assertThat(uno.get("/mi-cuenta/perfil").body()).contains("Ficha existente", "999888777", "existente@example.com");
        completar(uno, "Ficha actualizada");
        assertThat(jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?", Integer.class, u1)).isEqualTo(id);
    }

    @Test void perfilYMascotasValidanDatosYConservanLosValores() throws Exception {
        var mal = new HashMap<>(perfil("Conservar nombre")); mal.put("telefono", "letras"); mal.put("correo", "correo-invalido");
        var r = uno.post("/mi-cuenta/perfil", mal); assertThat(r.statusCode()).isEqualTo(200); assertThat(r.body()).contains("Conservar nombre", "Escribe un teléfono válido", "Escribe un correo válido");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cliente WHERE id_usuario=?", Integer.class, u1)).isZero();
        completar(uno, "Primera familia");
        var pet = new HashMap<>(mascota("Luna")); pet.put("fechaNacimiento", "2999-01-01");
        assertThat(uno.post("/mi-cuenta/mascotas", pet).body()).contains("no puede ser futura", "Luna");
        pet.put("fechaNacimiento", "fecha-invalida"); assertThat(uno.post("/mi-cuenta/mascotas", pet).body()).contains("Ingresa una fecha válida");
        pet.put("fechaNacimiento", ""); pet.put("nombre", " "); assertThat(uno.post("/mi-cuenta/mascotas", pet).body()).contains("Escribe el nombre");
        pet.put("nombre", "Luna sin fecha"); assertThat(uno.post("/mi-cuenta/mascotas", pet).statusCode()).isEqualTo(302);
    }

    @Test void mascotaSoloPuedeSerConsultadaYEditadaPorSuDueno() throws Exception {
        completar(uno, "Primera familia"); completar(dos, "Segunda familia");
        int m1 = registrar(uno, u1, "Luna propia"), m2 = registrar(dos, u2, "Toby privado");
        assertThat(uno.get("/mi-cuenta/mascotas").body()).contains("Luna propia").doesNotContain("Toby privado");
        assertThat(uno.get("/mi-cuenta/mascotas/"+m1+"/editar").body()).contains("Luna propia", "Mestiza", "2020-02-03", "Tranquila");
        assertThat(uno.get("/mi-cuenta/mascotas/"+m2+"/editar").statusCode()).isEqualTo(404);
        assertThat(uno.post("/mi-cuenta/mascotas/"+m2, mascota("Robada")).statusCode()).isEqualTo(404);
        assertThat(uno.post("/mi-cuenta/mascotas/"+m2, Map.of()).statusCode()).isEqualTo(404);
        var edit = new HashMap<>(mascota("Luna editada")); edit.put("idCliente", ""+jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?", Integer.class, u2));
        assertThat(uno.post("/mi-cuenta/mascotas/"+m1, edit).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT c.id_usuario FROM mascota m JOIN cliente c ON m.id_cliente=c.id_cliente WHERE m.id_mascota=?", Integer.class, m1)).isEqualTo(u1);
        assertThat(jdbc.queryForObject("SELECT nombre FROM mascota WHERE id_mascota=?", String.class, m2)).isEqualTo("Toby privado");
    }

    @Test void especieSeMantieneEnPerroAunqueElNavegadorEnvieOtroValor() throws Exception {
        completar(uno, "Familia canina");
        var form = new HashMap<>(mascota("Luna canina")); form.put("especie", "GATO");
        assertThat(uno.post("/mi-cuenta/mascotas", form).statusCode()).isEqualTo(302);
        int m = jdbc.queryForObject("SELECT m.id_mascota FROM mascota m JOIN cliente c ON m.id_cliente=c.id_cliente WHERE c.id_usuario=?", Integer.class, u1);
        assertThat(jdbc.queryForObject("SELECT especie FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo("PERRO");
        assertThat(uno.get("/mi-cuenta/mascotas/"+m+"/editar").body()).contains("value=\"PERRO\" readonly");
        form.put("especie", "CONEJO");
        assertThat(uno.post("/mi-cuenta/mascotas/"+m, form).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT especie FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo("PERRO");
    }

    @Test void citaPermiteUnPlanConVariosAdicionalesYConservaSeleccionAlFallar() throws Exception {
        completar(uno, "Familia con cuidados"); int m = registrar(uno, u1, "Luna con cuidados");
        var pagina = uno.get("/mi-cuenta/citas/nueva").body();
        assertThat(pagina).contains("Servicio principal", "Cuidados adicionales", "type=\"checkbox\"");
        var form = new HashMap<>(solicitud(m, futuro()));
        form.put("idServicio", "4");
        assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("ya no está disponible");
        form.put("idServicio", "1"); form.put("idAdicionales[0]", "1");
        assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("Un servicio adicional ya no está disponible");
        form.put("idAdicionales[0]", "999999");
        assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("Un servicio adicional ya no está disponible");
        form.put("idAdicionales[0]", "4"); form.put("idAdicionales[1]", "4");
        assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("sin repetirlos");
        form.put("idAdicionales[1]", "5"); form.put("fecha", "2000-01-01T10:00");
        assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("checked=\"checked\"", "fecha y hora futuras");
        form.put("fecha", futuro());
        assertThat(uno.post("/mi-cuenta/citas", form).statusCode()).isEqualTo(302);
        String extras = jdbc.queryForObject("SELECT adicionales_solicitados FROM cita WHERE id_mascota=?", String.class, m);
        assertThat(extras).isEqualTo("Cepillado de dientes\nLimpieza de oídos");
        assertThat(uno.get("/mi-cuenta/citas").body()).contains("Cepillado de dientes", "Limpieza de oídos");
        int admin = usuario("ADMIN"); var n = new Navegador(); n.login(admin);
        assertThat(n.get("/admin/citas").body()).contains("Cepillado de dientes", "Limpieza de oídos");
        int id = jdbc.queryForObject("SELECT id_cita FROM cita WHERE id_mascota=?", Integer.class, m);
        assertThat(n.get("/admin/citas/"+id+"/editar").body()).contains("Adicionales solicitados", "Cepillado de dientes");
    }

    @Test void citaSoloConAdicionalesExigeUnoYGuardaServiciosRealesSinRepetirlos() throws Exception {
        completar(uno, "Familia de adicionales"); int m = registrar(uno, u1, "Luna adicional");
        assertThat(uno.get("/mi-cuenta/citas/nueva").body()).contains("Solo servicios adicionales");
        var form = new HashMap<>(solicitud(m, futuro())); form.put("idServicio", "0");
        assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("Selecciona al menos un servicio adicional");
        form.put("idAdicionales[0]", "4"); form.put("idAdicionales[1]", "5");
        assertThat(uno.post("/mi-cuenta/citas", form).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT id_servicio FROM cita WHERE id_mascota=?", Integer.class, m)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT adicionales_solicitados FROM cita WHERE id_mascota=?", String.class, m)).isEqualTo("Limpieza de oídos");
        assertThat(uno.get("/mi-cuenta/citas").body()).contains("Cepillado de dientes", "Limpieza de oídos");
        form.remove("idAdicionales[1]"); form.put("fecha", LocalDateTime.now().plusDays(4).withNano(0).toString());
        assertThat(uno.post("/mi-cuenta/citas", form).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cita WHERE id_mascota=? AND adicionales_solicitados IS NULL", Integer.class, m)).isEqualTo(1);
    }

    @Test void reservarEnInicioOfreceElPanelSoloAlClienteConSesion() throws Exception {
        assertThat(uno.get("/").body()).contains("data-reserva-cuenta=\"true\"", "href=\"/mi-cuenta/citas/nueva\"");
        assertThat(new Navegador().get("/").body()).contains("data-reserva-cuenta=\"false\"").doesNotContain("data-reserva-cuenta=\"true\"");
    }

    @Test void solicitudEsPendienteSinPrecioImpuestoYVisibleParaElAdministrador() throws Exception {
        completar(uno, "Primera familia"); int m = registrar(uno, u1, "Luna reservada");
        var form = new HashMap<>(solicitud(m, futuro())); form.put("estado", "CONFIRMADA"); form.put("precioAcordado", "0.01"); form.put("idCliente", "99999");
        assertThat(uno.get("/mi-cuenta/citas/nueva").statusCode()).isEqualTo(200);
        assertThat(uno.post("/mi-cuenta/citas", form).statusCode()).isEqualTo(302);
        String estado = jdbc.queryForObject("SELECT estado FROM cita WHERE id_mascota=?", String.class, m);
        assertThat(estado).isEqualTo("PENDIENTE");
        assertThat(jdbc.queryForObject("SELECT precio_acordado FROM cita WHERE id_mascota=?", java.math.BigDecimal.class, m)).isNull();
        assertThat(uno.get("/mi-cuenta/citas").body()).contains("Luna reservada", "PENDIENTE", "Por confirmar", "Cancelar solicitud");
        assertThat(uno.get("/mi-cuenta").body()).contains("Luna reservada").doesNotContain("Aún no tienes una próxima visita");
        int admin = usuario("ADMIN"); var navegadorAdmin = new Navegador(); navegadorAdmin.login(admin);
        assertThat(navegadorAdmin.get("/admin/citas").body()).contains("Luna reservada");
        assertThat(navegadorAdmin.get("/mi-cuenta/perfil").statusCode()).isEqualTo(403);
    }

    @Test void solicitudRechazaMascotasAjenasServiciosInactivosPasadoDuplicadosYFormatosInvalidos() throws Exception {
        completar(uno, "Primera familia"); completar(dos, "Segunda familia");
        int m1 = registrar(uno, u1, "Luna propia"), m2 = registrar(dos, u2, "Toby privado");
        assertThat(uno.get("/mi-cuenta/citas/nueva").body()).contains("Luna propia").doesNotContain("Toby privado");
        assertThat(uno.post("/mi-cuenta/citas", solicitud(m2, futuro())).statusCode()).isEqualTo(404);
        assertThat(uno.post("/mi-cuenta/citas", solicitud(m1, "2000-01-01T10:00")).body()).contains("fecha y hora futuras");
        var form = new HashMap<>(solicitud(m1, futuro())); form.put("fecha", "no-fecha"); assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("fecha y hora válidas");
        form.put("fecha", futuro()); form.put("idServicio", "99999999"); assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("ya no está disponible");
        String nombreServicio = "Servicio inactivo " + UUID.randomUUID();
        jdbc.update("INSERT INTO servicio(nombre,tipo,estado) VALUES (?,'PLAN','INACTIVO')", nombreServicio);
        servicioInactivo = jdbc.queryForObject("SELECT id_servicio FROM servicio WHERE nombre=?", Integer.class, nombreServicio);
        form.put("idServicio", ""+servicioInactivo);
        assertThat(uno.get("/mi-cuenta/citas/nueva").body()).doesNotContain(nombreServicio);
        assertThat(uno.post("/mi-cuenta/citas", form).body()).contains("ya no está disponible");
        form.put("idServicio", "1"); form.put("idMascota", "texto"); assertThat(uno.post("/mi-cuenta/citas", form).statusCode()).isEqualTo(200);
        var duplicada = solicitud(m1, futuro());
        assertThat(uno.post("/mi-cuenta/citas", duplicada).statusCode()).isEqualTo(302);
        assertThat(uno.post("/mi-cuenta/citas", duplicada).body()).contains("ya tiene una solicitud");
        var fraccionaria = new HashMap<>(duplicada);
        fraccionaria.put("fecha", LocalDateTime.parse(duplicada.get("fecha")).withNano(100_000_000).toString());
        assertThat(uno.post("/mi-cuenta/citas", fraccionaria).body()).contains("ya tiene una solicitud");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cita WHERE id_mascota=?", Integer.class, m1)).isEqualTo(1);
    }

    @Test void cancelarSoloModificaLaSolicitudPropiaPendienteYFutura() throws Exception {
        completar(uno, "Primera familia"); completar(dos, "Segunda familia");
        int m1 = registrar(uno, u1, "Luna propia"), m2 = registrar(dos, u2, "Toby privado");
        var fecha = LocalDateTime.now().plusDays(3).withNano(0);
        int propia = cita(m1, "PENDIENTE", fecha), ajena = cita(m2, "PENDIENTE", fecha);
        int confirmada = cita(m1, "CONFIRMADA", fecha), pasada = cita(m1, "PENDIENTE", LocalDateTime.now().minusDays(1));
        assertThat(uno.get("/mi-cuenta/citas").body()).doesNotContain("Toby privado");
        assertThat(uno.post("/mi-cuenta/citas/"+ajena+"/cancelar", Map.of()).statusCode()).isEqualTo(404);
        assertThat(uno.post("/mi-cuenta/citas/9999999/cancelar", Map.of()).statusCode()).isEqualTo(404);
        for (int id : List.of(confirmada, pasada)) {
            assertThat(uno.post("/mi-cuenta/citas/"+id+"/cancelar", Map.of()).statusCode()).isEqualTo(302);
            assertThat(uno.get("/mi-cuenta/citas").body()).contains("Solo puedes cancelar solicitudes pendientes");
        }
        assertThat(uno.post("/mi-cuenta/citas/"+propia+"/cancelar", Map.of()).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT estado FROM cita WHERE id_cita=?", String.class, propia)).isEqualTo("CANCELADA");
        assertThat(jdbc.queryForObject("SELECT estado FROM cita WHERE id_cita=?", String.class, ajena)).isEqualTo("PENDIENTE");
        assertThat(jdbc.queryForObject("SELECT estado FROM cita WHERE id_cita=?", String.class, confirmada)).isEqualTo("CONFIRMADA");
        assertThat(uno.get("/mi-cuenta/citas/"+confirmada+"/cancelar").statusCode()).isEqualTo(405);
    }

    @Test void csrfSigueSiendoObligatorioEnTodosLosFormulariosDelCliente() throws Exception {
        completar(uno, "Primera familia"); int m = registrar(uno, u1, "Luna propia");
        for (String ruta : List.of("/mi-cuenta/perfil", "/mi-cuenta/mascotas", "/mi-cuenta/mascotas/"+m, "/mi-cuenta/citas", "/mi-cuenta/citas/1/cancelar"))
            assertThat(uno.enviar(ruta, Map.of()).statusCode()).isEqualTo(403);
        assertThat(uno.get("/admin/clientes").statusCode()).isEqualTo(403);
    }

    @Test void fotoSeSubeComoImagenRealSeMuestraEnTarjetaYSeConservaSiNoSeReemplaza() throws Exception {
        completar(uno, "Familia con foto");
        byte[] png = imagen(0x66aa55);
        var respuesta = uno.multipart("/mi-cuenta/mascotas", mascota("Luna con foto"), png, "../../archivo.php", "image/png", false, true);
        assertThat(respuesta.statusCode()).isEqualTo(302);
        int m = jdbc.queryForObject("SELECT m.id_mascota FROM mascota m JOIN cliente c ON m.id_cliente=c.id_cliente WHERE c.id_usuario=?", Integer.class, u1);
        String foto = jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m);
        assertThat(foto).matches("[0-9a-f-]{36}\\.jpg").doesNotContain("archivo", "..");
        assertThat(Files.exists(Path.of(directorioFotos).resolve(foto))).isTrue();
        var imagen = uno.foto("/mi-cuenta/mascotas/"+m+"/foto");
        assertThat(imagen.statusCode()).isEqualTo(200);
        assertThat(imagen.headers().firstValue("content-type").orElseThrow()).contains("image/jpeg");
        assertThat(imagen.headers().firstValue("cache-control").orElseThrow()).contains("no-store");
        assertThat(ImageIO.read(new ByteArrayInputStream(imagen.body()))).isNotNull();
        assertThat(uno.get("/mi-cuenta/mascotas").body()).contains("account-pet-cover", "/mi-cuenta/mascotas/"+m+"/foto", "Foto de Luna con foto");
        assertThat(uno.get("/mi-cuenta/mascotas/"+m+"/editar").body()).contains("petPhotoPreview", "/mi-cuenta/mascotas/"+m+"/foto");
        assertThat(uno.post("/mi-cuenta/mascotas/"+m, mascota("Luna editada")).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo(foto);
        assertThat(uno.foto("/mi-cuenta/mascotas/"+m+"/foto").body()).isEqualTo(imagen.body());
    }

    @Test void reemplazarFotoRetiraSoloLaAnteriorYErroresNoPierdenLaFotoGuardada() throws Exception {
        completar(uno, "Familia con foto"); int m = registrar(uno, u1, "Luna");
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), imagen(0x009999), "luna.png", "image/png", true).statusCode()).isEqualTo(302);
        String anterior = jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m);
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), "<svg></svg>".getBytes(), "falsa.jpg", "image/jpeg", true).body()).contains("JPG o PNG válida");
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo(anterior);
        assertThat(Files.exists(Path.of(directorioFotos).resolve(anterior))).isTrue();
        var invalido = new HashMap<>(mascota("Conservar datos")); invalido.put("fechaNacimiento", "2999-01-01");
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, invalido, imagen(0x444444), "nueva.png", "image/png", true).statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo(anterior);
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), imagen(0xcc7744), "luna.png", "image/png", true).statusCode()).isEqualTo(302);
        String nueva = jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m);
        assertThat(nueva).isNotEqualTo(anterior);
        assertThat(Files.exists(Path.of(directorioFotos).resolve(anterior))).isFalse();
        assertThat(Files.exists(Path.of(directorioFotos).resolve(nueva))).isTrue();
    }

    @Test void nadiePuedeVerNiReemplazarFotoDeOtraCuentaYCsrfEsObligatorio() throws Exception {
        completar(uno, "Familia uno"); completar(dos, "Familia dos"); int m = registrar(uno, u1, "Luna");
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), imagen(0x999999), "luna.png", "image/png", true).statusCode()).isEqualTo(302);
        String anterior = jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m);
        assertThat(dos.foto("/mi-cuenta/mascotas/"+m+"/foto").statusCode()).isEqualTo(404);
        assertThat(new Navegador().foto("/mi-cuenta/mascotas/"+m+"/foto").statusCode()).isEqualTo(302);
        assertThat(dos.multipart("/mi-cuenta/mascotas/"+m, mascota("Robada"), imagen(0xff9999), "otra.png", "image/png", true).statusCode()).isEqualTo(404);
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), imagen(0x111111), "otra.png", "image/png", false).statusCode()).isEqualTo(403);
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo(anterior);
        assertThat(uno.foto("/uploads/mascotas/"+anterior).statusCode()).isEqualTo(404);
    }

    @Test void fotosNoValidasNiDemasiadoGrandesSePersisten() throws Exception {
        completar(uno, "Familia uno"); int m = registrar(uno, u1, "Luna");
        assertThat(uno.foto("/mi-cuenta/mascotas/"+m+"/foto").statusCode()).isEqualTo(404);
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), new byte[5*1024*1024+1], "grande.jpg", "image/jpeg", true).body()).contains("hasta 5 MB");
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), new byte[0], "vacia.png", "image/png", true).body()).contains("hasta 5 MB");
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), new byte[8*1024*1024], "enorme.jpg", "image/jpeg", true).statusCode()).isEqualTo(413);
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m)).isNull();
    }

    @Test void rollbackDeMySqlConservaLaFotoAnteriorYNoDejaArchivosHuerfanos() throws Exception {
        completar(uno, "Familia uno"); int m = registrar(uno, u1, "Luna");
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), imagen(0x888888), "foto.png", "image/png", true).statusCode()).isEqualTo(302);
        String anterior = jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m);
        Set<String> archivosAntes;
        try (var archivos = Files.list(Path.of(directorioFotos))) { archivosAntes = archivos.map(p -> p.getFileName().toString()).collect(java.util.stream.Collectors.toSet()); }
        var form = new MascotaClienteFormulario(); form.setNombre("Luna");
        form.setFoto(new MockMultipartFile("foto", "otra.png", "image/png", imagen(0x444444)));
        assertThatThrownBy(() -> new TransactionTemplate(transacciones).executeWithoutResult(tx -> {
            cuenta.guardarMascota(u1, m, form);
            throw new IllegalStateException("Forzar rollback de prueba");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo(anterior);
        try (var archivos = Files.list(Path.of(directorioFotos))) {
            assertThat(archivos.map(p -> p.getFileName().toString()).collect(java.util.stream.Collectors.toSet())).isEqualTo(archivosAntes);
        }
        mantenimientoMascotas.eliminar(m);
        assertThat(Files.exists(Path.of(directorioFotos).resolve(anterior))).isFalse();
    }

    @Test void administradorPuedeVerYReemplazarLaFotoQueVeElCliente() throws Exception {
        completar(uno, "Familia con foto"); int m = registrar(uno, u1, "Luna");
        assertThat(uno.multipart("/mi-cuenta/mascotas/"+m, mascota("Luna"), imagen(0x336699), "cliente.png", "image/png", true).statusCode()).isEqualTo(302);
        String anterior = jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m);
        var admin = new Navegador(); admin.login(usuario("ADMIN"));
        assertThat(admin.get("/admin/mascotas/"+m+"/editar").body()).contains("multipart/form-data", "Foto de la mascota", "/admin/mascotas/"+m+"/foto", "/js/mascota-foto.js");
        assertThat(admin.foto("/admin/mascotas/"+m+"/foto").body()).isEqualTo(uno.foto("/mi-cuenta/mascotas/"+m+"/foto").body());
        assertThat(uno.foto("/admin/mascotas/"+m+"/foto").statusCode()).isEqualTo(403);
        assertThat(new Navegador().foto("/admin/mascotas/"+m+"/foto").statusCode()).isEqualTo(302);
        var datos = new HashMap<>(mascota("Luna"));
        datos.put("idCliente", ""+jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?", Integer.class, u1));
        assertThat(admin.multipart("/admin/mascotas/"+m, datos, "no es una imagen".getBytes(), "falsa.jpg", "image/jpeg", true).body()).contains("JPG o PNG válida");
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo(anterior);
        assertThat(admin.multipart("/admin/mascotas/"+m, datos, imagen(0xaa6622), "admin.png", "image/png", false, true).statusCode()).isEqualTo(302);
        String nueva = jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m);
        assertThat(nueva).isNotEqualTo(anterior);
        assertThat(Files.exists(Path.of(directorioFotos).resolve(anterior))).isFalse();
        assertThat(admin.foto("/admin/mascotas/"+m+"/foto").body()).isEqualTo(uno.foto("/mi-cuenta/mascotas/"+m+"/foto").body());
        assertThat(admin.post("/admin/mascotas/"+m, datos).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE id_mascota=?", String.class, m)).isEqualTo(nueva);
        assertThat(admin.multipart("/admin/mascotas/"+m, datos, imagen(0xffffff), "sin-csrf.png", "image/png", false).statusCode()).isEqualTo(403);
        datos.put("nombre", "Mascota creada por admin");
        assertThat(admin.multipart("/admin/mascotas", datos, imagen(0x44aa44), "nueva.png", "image/png", true).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT foto FROM mascota WHERE nombre=?", String.class, "Mascota creada por admin")).isNotBlank();
        assertThat(uno.get("/mi-cuenta/mascotas").body()).contains("Mascota creada por admin");
        var demasiadoGrande = admin.multipart("/admin/mascotas/"+m, datos, new byte[8*1024*1024], "grande.jpg", "image/jpeg", true);
        assertThat(demasiadoGrande.statusCode()).isEqualTo(413);
        assertThat(demasiadoGrande.body()).contains("href=\"/admin/mascotas\"");
    }

    static byte[] imagen(int color) throws Exception {
        var imagen = new BufferedImage(60,40, BufferedImage.TYPE_INT_RGB);
        for (int x=0;x<60;x++) for (int y=0;y<40;y++) imagen.setRGB(x,y,color);
        var bytes = new ByteArrayOutputStream(); ImageIO.write(imagen,"png",bytes); imagen.flush(); return bytes.toByteArray();
    }

    private class Navegador {
        final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        String csrf;
        URI uri(String ruta) { return URI.create("http://localhost:"+port+ruta); }
        HttpResponse<String> get(String ruta) throws Exception {
            var r = http.send(HttpRequest.newBuilder(uri(ruta)).header("Accept", "text/html").GET().build(), HttpResponse.BodyHandlers.ofString());
            if (r.body().contains("name=\"_csrf\"")) csrf = AdminHttpTest.token(r.body()); return r;
        }
        HttpResponse<String> post(String ruta, Map<String,String> datos) throws Exception {
            var campos = new HashMap<>(datos); campos.put("_csrf", csrf); return enviar(ruta, campos);
        }
        HttpResponse<String> enviar(String ruta, Map<String,String> datos) throws Exception {
            return http.send(HttpRequest.newBuilder(uri(ruta)).header("Accept", "text/html").header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(AdminHttpTest.codificar(datos))).build(), HttpResponse.BodyHandlers.ofString());
        }
        HttpResponse<byte[]> foto(String ruta) throws Exception {
            return http.send(HttpRequest.newBuilder(uri(ruta)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        }
        HttpResponse<String> multipart(String ruta, Map<String,String> datos, byte[] archivo, String nombre, String tipo, boolean proteger) throws Exception {
            return multipart(ruta, datos, archivo, nombre, tipo, proteger, false);
        }
        HttpResponse<String> multipart(String ruta, Map<String,String> datos, byte[] archivo, String nombre, String tipo, boolean proteger, boolean csrfCuerpo) throws Exception {
            if (csrfCuerpo) { datos = new HashMap<>(datos); datos.put("_csrf",csrf); }
            String boundary = "FotoBoundary" + UUID.randomUUID();
            var bytes = new ByteArrayOutputStream();
            for (var campo : datos.entrySet()) {
                bytes.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\""+campo.getKey()+"\"\r\n\r\n"+campo.getValue()+"\r\n").getBytes(StandardCharsets.UTF_8));
            }
            bytes.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"foto\"; filename=\""+nombre+"\"\r\nContent-Type: "+tipo+"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            bytes.write(archivo); bytes.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));
            var request = HttpRequest.newBuilder(uri(ruta)).header("Accept", "text/html")
                    .header("Content-Type", "multipart/form-data; boundary="+boundary);
            if (proteger) request.header("X-CSRF-TOKEN",csrf);
            return http.send(request.POST(HttpRequest.BodyPublishers.ofByteArray(bytes.toByteArray())).build(), HttpResponse.BodyHandlers.ofString());
        }
        void login(int id) throws Exception {
            get("/login");
            String correo = jdbc.queryForObject("SELECT correo FROM usuario WHERE id_usuario=?", String.class, id);
            assertThat(post("/login", Map.of("username", correo, "password", clave)).statusCode()).isEqualTo(302);
            var r = get("/mi-cuenta"); if (r.statusCode()==302) get("/admin"); else assertThat(r.statusCode()).isEqualTo(200);
        }
    }
}
