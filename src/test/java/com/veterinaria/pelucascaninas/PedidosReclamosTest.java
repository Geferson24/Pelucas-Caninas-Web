package com.veterinaria.pelucascaninas;
import com.veterinaria.pelucascaninas.service.ContrasenaService;
import java.net.*;
import java.net.http.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;
@ActiveProfiles("test") @SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class PedidosReclamosTest extends AdminHttpTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ContrasenaService contrasenas;
    List<Integer> uids=new ArrayList<>(), productos=new ArrayList<>(), anonimos=new ArrayList<>();
    int u1,u2,c1,c2,p1,p2; Navegador uno,dos,admin;
    @BeforeEach void preparar() throws Exception {
        u1=usuario();u2=usuario(); c1=cliente(u1);c2=cliente(u2);
        p1=producto("Uno", "10.00",5);p2=producto("Dos","20.00",5);
        uno=new Navegador();uno.login(u1);dos=new Navegador();dos.login(u2);admin=new Navegador(client);admin.get("/admin");
    }
    @AfterEach void limpiar() {
        for(int u:uids) {
            jdbc.update("DELETE d FROM detalle_pedido d JOIN pedido p ON d.id_pedido=p.id_pedido JOIN cliente c ON p.id_cliente=c.id_cliente WHERE c.id_usuario=?",u);
            jdbc.update("DELETE p FROM pedido p JOIN cliente c ON p.id_cliente=c.id_cliente WHERE c.id_usuario=?",u);
            jdbc.update("DELETE r FROM reclamo r JOIN cliente c ON r.id_cliente=c.id_cliente WHERE c.id_usuario=?",u);
            jdbc.update("DELETE FROM cliente WHERE id_usuario=?",u);jdbc.update("DELETE FROM usuario WHERE id_usuario=?",u);
        }
        anonimos.forEach(id->jdbc.update("DELETE FROM reclamo WHERE id_reclamo=?",id));
        productos.forEach(id->jdbc.update("DELETE FROM producto WHERE id_producto=?",id));
    }
    int usuario() {
        String correo="pedido-"+UUID.randomUUID()+"@example.com";
        jdbc.update("INSERT INTO usuario(nombre,correo,password_hash,rol,activo) VALUES (?,?,?,'CLIENTE',true)","Familia de prueba",correo,contrasenas.encode("Cliente2026!"));
        int id=jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE correo=?",Integer.class,correo);uids.add(id);return id;
    }
    int cliente(int u) {
        jdbc.update("INSERT INTO cliente(id_usuario,nombres,telefono) VALUES (?,'Familia ficticia','999888777')",u);
        return jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?",Integer.class,u);
    }
    int producto(String nombre,String precio,int stock) {
        String n=nombre+UUID.randomUUID();jdbc.update("INSERT INTO producto(id_categoria,nombre,precio,stock,estado) VALUES (1,?,?,?,'ACTIVO')",n,precio,stock);
        int id=jdbc.queryForObject("SELECT id_producto FROM producto WHERE nombre=?",Integer.class,n);productos.add(id);return id;
    }
    String nonce(String html) {
        var input=Pattern.compile("<input[^>]*name=\"token\"[^>]*>").matcher(html);assertThat(input.find()).isTrue();
        var value=Pattern.compile("value=\"([^\"]+)\"").matcher(input.group());assertThat(value.find()).isTrue();return value.group(1);
    }
    String resumen(Navegador n,String productos) throws Exception { return n.get("/mi-cuenta/pedidos/nuevo?productos="+productos).body(); }
    int enviar(Navegador n,String productos) throws Exception {
        String t=nonce(resumen(n,productos));var respuesta=n.post("/mi-cuenta/pedidos",Map.of("token",t));assertThat(respuesta.statusCode()).withFailMessage(respuesta.body()).isEqualTo(302);
        return Integer.parseInt(respuesta.headers().firstValue("location").orElseThrow().replaceAll(".*/",""));
    }
    Map<String,String> estado(String estado,int cliente) { return Map.of("idCliente",""+cliente,"fecha",LocalDateTime.now().minusDays(1).withNano(0).toString(),"estado",estado,"canal","WEB"); }
    int stock(int id) {return jdbc.queryForObject("SELECT stock FROM producto WHERE id_producto=?",Integer.class,id);}
    Map<String,String> reclamo(String token) {return Map.of("token",token,"nombres","Persona ficticia","documento","PRUEBA123","correo","ficticio@example.com","tipo","RECLAMO","descripcion","Caso académico de prueba","solicitud","Solicito revisión ficticia");}

    @Test void resumenCalculaPreciosEnServidorYEnvioIdempotenteNoCobraNiDescuentaStock() throws Exception {
        String t=nonce(resumen(uno,p1+":2,"+p2+":1"));
        var form=new HashMap<>(Map.of("token",t,"total","0.01","idCliente",""+c2,"estado","ENTREGADO","precioUnitario","0.01"));
        var enviado=uno.post("/mi-cuenta/pedidos",form);assertThat(enviado.statusCode()).isEqualTo(302);
        String location=enviado.headers().firstValue("location").orElseThrow();int id=Integer.parseInt(location.replaceAll(".*/",""));
        assertThat(jdbc.queryForObject("SELECT total FROM pedido WHERE id_pedido=?",java.math.BigDecimal.class,id)).isEqualByComparingTo("40.00");
        assertThat(jdbc.queryForObject("SELECT id_cliente FROM pedido WHERE id_pedido=?",Integer.class,id)).isEqualTo(c1);
        assertThat(jdbc.queryForObject("SELECT estado FROM pedido WHERE id_pedido=?",String.class,id)).isEqualTo("PENDIENTE");
        assertThat(stock(p1)).isEqualTo(5);
        assertThat(uno.get("/mi-cuenta/pedidos/"+id).body()).contains("pedidoEnviado","Coordinaremos", "40.00");
        assertThat(uno.get("/mi-cuenta/pedidos/"+id).body()).doesNotContain("id=\"pedidoEnviado\"");
        assertThat(uno.post("/mi-cuenta/pedidos",form).headers().firstValue("location").orElseThrow()).endsWith("/"+id);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pedido WHERE id_cliente=?",Integer.class,c1)).isEqualTo(1);
        assertThat(dos.get("/mi-cuenta/pedidos/"+id).statusCode()).isEqualTo(404);
        assertThat(dos.get("/mi-cuenta/pedidos").body()).doesNotContain("#"+id+"<");
        assertThat(new Navegador().get("/mi-cuenta/pedidos/"+id).statusCode()).isEqualTo(302);
    }
    @Test void noAceptaCarritosInvalidosStockInsuficienteProductosInactivosNiCambiosDePrecio() throws Exception {
        for(String carrito:List.of("",p1+":0",p1+":100",p1+":1,"+p1+":2","999999999:1",p1+":a")) {
            String html=resumen(uno,carrito);assertThat(html).doesNotContain("Enviar pedido</button>");
        }
        String t=nonce(resumen(uno,p1+":1"));jdbc.update("UPDATE producto SET precio=12 WHERE id_producto=?",p1);
        assertThat(uno.post("/mi-cuenta/pedidos",Map.of("token",t)).body()).contains("Cambió el precio");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pedido WHERE id_cliente=?",Integer.class,c1)).isZero();
        jdbc.update("UPDATE producto SET estado='INACTIVO' WHERE id_producto=?",p1);assertThat(resumen(uno,p1+":1")).contains("No hay existencias");
        jdbc.update("UPDATE producto SET stock=0 WHERE id_producto=?",p2);assertThat(resumen(uno,p2+":1")).contains("No hay existencias");
        assertThat(uno.post("/mi-cuenta/pedidos",Map.of("token","inventado")).body()).contains("resumen ya no está disponible");
    }
    @Test void confirmarDescuentaUnaVezCancelarDevuelveUnaVezYBloqueaCambiosDeDetalles() throws Exception {
        int id=enviar(uno,p1+":2");
        assertThat(admin.post("/admin/pedidos/"+id,estado("CONFIRMADO",c1)).statusCode()).isEqualTo(302);assertThat(stock(p1)).isEqualTo(3);
        assertThat(admin.post("/admin/pedidos/"+id,estado("CONFIRMADO",c1)).statusCode()).isEqualTo(302);assertThat(stock(p1)).isEqualTo(3);
        int d=jdbc.queryForObject("SELECT id_detalle FROM detalle_pedido WHERE id_pedido=?",Integer.class,id);
        assertThat(admin.post("/admin/detalles-pedido/"+d,Map.of("idPedido",""+id,"idProducto",""+p1,"cantidad","1","precioUnitario","10.00")).body()).contains("pedido pendiente");
        assertThat(admin.post("/admin/detalles-pedido/"+d+"/eliminar",Map.of()).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM detalle_pedido WHERE id_detalle=?",Integer.class,d)).isEqualTo(1);
        assertThat(admin.post("/admin/pedidos/"+id,estado("CANCELADO",c1)).statusCode()).isEqualTo(302);assertThat(stock(p1)).isEqualTo(5);
        assertThat(admin.post("/admin/pedidos/"+id,estado("CANCELADO",c1)).statusCode()).isEqualTo(302);assertThat(stock(p1)).isEqualTo(5);
        assertThat(admin.post("/admin/pedidos/"+id,estado("PENDIENTE",c1)).body()).contains("no se puede reabrir");
    }
    @Test void entregadoRequiereConfirmacionYNoPuedeCancelarse() throws Exception {
        int id=enviar(uno,p1+":1");
        assertThat(admin.post("/admin/pedidos/"+id,estado("ENTREGADO",c1)).body()).contains("Confirma el pedido");
        assertThat(admin.post("/admin/pedidos/"+id,estado("CONFIRMADO",c1)).statusCode()).isEqualTo(302);
        assertThat(admin.post("/admin/pedidos/"+id,estado("ENTREGADO",c1)).statusCode()).isEqualTo(302);
        assertThat(admin.post("/admin/pedidos/"+id,estado("CANCELADO",c1)).body()).contains("no se puede reabrir");assertThat(stock(p1)).isEqualTo(4);
    }
    @Test void falloDeStockRevierteTodaLaConfirmacion() throws Exception {
        int id=enviar(uno,p1+":2,"+p2+":2");jdbc.update("UPDATE producto SET stock=1 WHERE id_producto=?",p2);
        assertThat(admin.post("/admin/pedidos/"+id,estado("CONFIRMADO",c1)).body()).contains("No hay stock disponible");
        assertThat(stock(p1)).isEqualTo(5);assertThat(stock(p2)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT estado FROM pedido WHERE id_pedido=?",String.class,id)).isEqualTo("PENDIENTE");
        assertThat(jdbc.queryForObject("SELECT stock_descontado FROM pedido WHERE id_pedido=?",Boolean.class,id)).isFalse();
    }
    @Test void confirmacionesConcurrentesNoVendenElMismoStockDosVeces() throws Exception {
        int a=enviar(uno,p1+":5"),b=enviar(dos,p1+":5"); assertThat(a).isNotEqualTo(b);
        var f1=java.util.concurrent.CompletableFuture.supplyAsync(()->{try{return admin.post("/admin/pedidos/"+a,estado("CONFIRMADO",c1));}catch(Exception ex){throw new RuntimeException(ex);}});
        var f2=java.util.concurrent.CompletableFuture.supplyAsync(()->{try{return admin.post("/admin/pedidos/"+b,estado("CONFIRMADO",c2));}catch(Exception ex){throw new RuntimeException(ex);}});
        var respuestas=List.of(f1.get(),f2.get());
        assertThat(respuestas.stream().map(HttpResponse::statusCode).toList()).withFailMessage("Respuestas %s, stock %s",respuestas.stream().map(r->r.statusCode()+" "+r.headers().firstValue("location").orElse("")).toList(),stock(p1)).containsExactlyInAnyOrder(302,200);assertThat(stock(p1)).isZero();
    }
    @Test void reclamoPublicoValidaDatosYNoDuplicaElEnvio() throws Exception {
        var visitante=new Navegador();String t=nonce(visitante.get("/libro-reclamaciones").body());
        var datos=new HashMap<>(reclamo(t));datos.put("documento", "");
        assertThat(visitante.post("/libro-reclamaciones",datos).body()).contains("Escribe tu documento de identidad.");
        datos.put("documento","PRUEBA123");assertThat(visitante.post("/libro-reclamaciones",datos).statusCode()).isEqualTo(302);
        int id=jdbc.queryForObject("SELECT MAX(id_reclamo) FROM reclamo",Integer.class);anonimos.add(id);
        assertThat(visitante.get("/libro-reclamaciones").body()).contains("#"+id);
        assertThat(visitante.post("/libro-reclamaciones",datos).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reclamo WHERE id_reclamo>=?",Integer.class,id)).isEqualTo(1);
        assertThat(uno.get("/mi-cuenta/reclamos/"+id).statusCode()).isEqualTo(404);
    }
    @Test void reclamoPropioConservaEstadoInicialYClientePuedeLeerLaRespuestaAdmin() throws Exception {
        String t=nonce(uno.get("/libro-reclamaciones").body());var datos=new HashMap<>(reclamo(t));datos.put("idCliente",""+c2);datos.put("estado","ATENDIDO");datos.put("respuesta","Inyectada");
        assertThat(uno.post("/libro-reclamaciones",datos).statusCode()).isEqualTo(302);
        int id=jdbc.queryForObject("SELECT id_reclamo FROM reclamo WHERE id_cliente=?",Integer.class,c1);
        assertThat(jdbc.queryForObject("SELECT estado FROM reclamo WHERE id_reclamo=?",String.class,id)).isEqualTo("PENDIENTE");
        assertThat(dos.get("/mi-cuenta/reclamos/"+id).statusCode()).isEqualTo(404);
        assertThat(uno.post("/mi-cuenta/reclamos/"+id,Map.of()).statusCode()).isEqualTo(405);
        var respuesta=new HashMap<>(datos);respuesta.put("idCliente",""+c1);respuesta.put("fecha",LocalDateTime.now().minusDays(1).withNano(0).toString());respuesta.put("respuesta","");
        assertThat(admin.post("/admin/reclamos/"+id,respuesta).body()).contains("Escribe una respuesta");
        respuesta.put("respuesta","Atención académica <script>prueba</script>");assertThat(admin.post("/admin/reclamos/"+id,respuesta).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT fecha_respuesta FROM reclamo WHERE id_reclamo=?",java.sql.Timestamp.class,id)).isNotNull();
        String pagina=uno.get("/mi-cuenta/reclamos/"+id).body();assertThat(pagina).contains("ATENDIDO","Atención académica","&lt;script&gt;").doesNotContain("<script>prueba");
    }
    @Test void pedidosAnterioresSinReservaNoGeneranDevolucionesDeStockFicticias() throws Exception {
        jdbc.update("INSERT INTO pedido(id_cliente,estado,total) VALUES (?,'CONFIRMADO',20)",c1);
        int id=jdbc.queryForObject("SELECT MAX(id_pedido) FROM pedido WHERE id_cliente=?",Integer.class,c1);
        jdbc.update("INSERT INTO detalle_pedido(id_pedido,id_producto,cantidad,precio_unitario) VALUES (?,?,2,10)",id,p1);
        assertThat(admin.post("/admin/pedidos/"+id,estado("CANCELADO",c1)).statusCode()).isEqualTo(302);
        assertThat(stock(p1)).isEqualTo(5);
    }
    @Test void unClienteSinPerfilNoPuedeEnviarUnPedidoNiVincularUnReclamoAjeno() throws Exception {
        int u=usuario();var nuevo=new Navegador();nuevo.login(u);
        assertThat(nuevo.get("/mi-cuenta/pedidos/nuevo?productos="+p1+":1").headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta/perfil");
        var pagina=nuevo.get("/libro-reclamaciones");
        assertThat(nuevo.post("/libro-reclamaciones",reclamo(nonce(pagina.body()))).body()).contains("Completa tu perfil");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reclamo",Integer.class)).isZero();
    }
    @Test void csrfEsObligatorioParaEnviarPedidosYReclamos() throws Exception {
        assertThat(uno.enviar("/mi-cuenta/pedidos",Map.of()).statusCode()).isEqualTo(403);
        assertThat(new Navegador().enviar("/libro-reclamaciones",Map.of()).statusCode()).isEqualTo(403);
    }
    class Navegador {
        HttpClient http;String csrf;
        Navegador(){this(HttpClient.newBuilder().cookieHandler(new CookieManager()).build());} Navegador(HttpClient http){this.http=http;}
        HttpResponse<String> get(String path)throws Exception {
            var r=http.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+path)).header("Accept","text/html").GET().build(),HttpResponse.BodyHandlers.ofString());
            if(r.body().contains("name=\"_csrf\""))csrf=AdminHttpTest.token(r.body());return r;
        }
        HttpResponse<String> post(String path,Map<String,String> datos)throws Exception {var campos=new HashMap<>(datos);campos.put("_csrf",csrf);return enviar(path,campos);}
        HttpResponse<String> enviar(String path,Map<String,String> datos)throws Exception {return http.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+path)).header("Accept","text/html").header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(AdminHttpTest.codificar(datos))).build(),HttpResponse.BodyHandlers.ofString());}
        void login(int u)throws Exception {get("/login");String correo=jdbc.queryForObject("SELECT correo FROM usuario WHERE id_usuario=?",String.class,u);assertThat(post("/login",Map.of("username",correo,"password","Cliente2026!")).statusCode()).isEqualTo(302);assertThat(get("/mi-cuenta").statusCode()).isEqualTo(200);}
    }
}
