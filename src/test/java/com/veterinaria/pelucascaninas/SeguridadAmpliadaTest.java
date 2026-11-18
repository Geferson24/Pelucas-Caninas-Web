package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.dto.CategoriaFormulario;
import com.veterinaria.pelucascaninas.repository.UsuarioRepository;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import com.veterinaria.pelucascaninas.service.*;
import java.net.*;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties="app.login.max-intentos-ip=1000")
class SeguridadAmpliadaTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ContrasenaService claves;
    @Autowired UsuarioRepository usuarios;
    @Autowired CategoriaProductoService categorias;
    @Autowired PlatformTransactionManager transacciones;
    final List<Integer> ids = new ArrayList<>();
    final List<Integer> categoriaIds = new ArrayList<>();
    static final String CLAVE="ClaveTemporal2026!", NUEVA="NuevaClaveTemporal2026!";
    int adminId, usuarioId, clienteId;
    Navegador admin, cliente;
    @BeforeEach void preparar() throws Exception {
        adminId=usuario("ADMIN"); usuarioId=usuario("CLIENTE");
        jdbc.update("INSERT INTO cliente(id_usuario,nombres,telefono) VALUES (?,'Cliente de prueba','987654321')",usuarioId);
        clienteId=jdbc.queryForObject("SELECT id_cliente FROM cliente WHERE id_usuario=?",Integer.class,usuarioId);
        admin=new Navegador();admin.login(adminId,CLAVE);cliente=new Navegador();cliente.login(usuarioId,CLAVE);
    }
    int usuario(String rol) {
        String c="ampliada-"+UUID.randomUUID()+"@example.com";
        jdbc.update("INSERT INTO usuario(nombre,correo,password_hash,rol,activo) VALUES ('Cuenta de prueba',?,?,?,true)",c,claves.encode(CLAVE),rol);
        int id=jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE correo=?",Integer.class,c);ids.add(id);return id;
    }
    String correo(int id) {return jdbc.queryForObject("SELECT correo FROM usuario WHERE id_usuario=?",String.class,id);}
    String hash(int id) {return jdbc.queryForObject("SELECT password_hash FROM usuario WHERE id_usuario=?",String.class,id);}
    @AfterEach void limpiar() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE c FROM cita c JOIN mascota m ON c.id_mascota=m.id_mascota WHERE m.id_cliente=?",clienteId);
        jdbc.update("DELETE FROM mascota WHERE id_cliente=?",clienteId);
        jdbc.update("DELETE FROM pedido WHERE id_cliente=?",clienteId);jdbc.update("DELETE FROM reclamo WHERE id_cliente=?",clienteId);
        jdbc.update("DELETE FROM cliente WHERE id_cliente=?",clienteId);
        categoriaIds.forEach(id->jdbc.update("DELETE FROM categoria_producto WHERE id_categoria=?",id));
        ids.forEach(id->jdbc.update("DELETE FROM usuario WHERE id_usuario=?",id));
    }
    Map<String,String> adminForm() {return new HashMap<>(Map.of("nombre","Cuenta de prueba","correo",correo(adminId),"rol","ADMIN","activo","true","contrasena",NUEVA));}

    @Test void cambiarClavePropiaAdminExigeActualYRevocaTodasLasSesionesAnteriores() throws Exception {
        var otraSesion=new Navegador();otraSesion.login(adminId,CLAVE);
        String viejo=hash(adminId);var form=adminForm();
        assertThat(admin.post("/admin/usuarios/"+adminId,form).body()).contains("La contraseña actual no es correcta");
        form.put("contrasenaActual","Incorrecta2026!");form.put("nombre","No guardar");
        var error=admin.post("/admin/usuarios/"+adminId,form);
        assertThat(error.statusCode()).isEqualTo(200);assertThat(error.body()).doesNotContain("value=\"Incorrecta2026!\"","value=\""+NUEVA+"\"");
        assertThat(hash(adminId)).isEqualTo(viejo);
        assertThat(jdbc.queryForObject("SELECT nombre FROM usuario WHERE id_usuario=?",String.class,adminId)).isEqualTo("Cuenta de prueba");
        form.put("contrasenaActual",CLAVE);
        var r=admin.post("/admin/usuarios/"+adminId,form);
        assertThat(r.headers().firstValue("location").orElseThrow()).endsWith("/login?claveActualizada");
        assertThat(claves.matches(NUEVA,hash(adminId))).isTrue();
        assertThat(admin.get("/admin").statusCode()).isEqualTo(302);
        assertThat(otraSesion.get("/admin").headers().firstValue("location").orElseThrow()).endsWith("/login?sesion");
        new Navegador().login(adminId,NUEVA);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_administrativa WHERE id_administrador=? AND accion='CAMBIAR_CONTRASENA'",Integer.class,adminId)).isEqualTo(1);
    }

    @Test void clienteCambiaSoloSuClaveConActualConfirmacionYCsrf() throws Exception {
        String anterior=hash(usuarioId),adminHash=hash(adminId);
        var form=new HashMap<>(Map.of("actual","Incorrecta2026!","nueva",NUEVA,"confirmacion",NUEVA,"idUsuario",""+adminId));
        cliente.get("/mi-cuenta/seguridad");
        assertThat(cliente.post("/mi-cuenta/seguridad",form,false).statusCode()).isEqualTo(403);
        assertThat(cliente.post("/mi-cuenta/seguridad",form).body()).contains("La contraseña actual no es correcta");
        form.put("actual",CLAVE);form.put("confirmacion","NoCoincide2026!");
        assertThat(cliente.post("/mi-cuenta/seguridad",form).body()).contains("deben coincidir");
        assertThat(hash(usuarioId)).isEqualTo(anterior);
        form.put("confirmacion",NUEVA);
        assertThat(cliente.post("/mi-cuenta/seguridad",form).headers().firstValue("location").orElseThrow()).endsWith("/login?claveActualizada");
        assertThat(cliente.get("/mi-cuenta").statusCode()).isEqualTo(302);
        assertThat(hash(adminId)).isEqualTo(adminHash);new Navegador().login(usuarioId,NUEVA);
    }

    @ParameterizedTest @ValueSource(strings={"cita","pedido","reclamo"})
    void eliminarCuentaConHistorialLaDesactivaYConservaLasRelaciones(String tipo) throws Exception {
        if (tipo.equals("cita")) {
            jdbc.update("INSERT INTO mascota(id_cliente,nombre,especie) VALUES (?,'Luna de prueba','PERRO')",clienteId);
            int m=jdbc.queryForObject("SELECT id_mascota FROM mascota WHERE id_cliente=?",Integer.class,clienteId);
            jdbc.update("INSERT INTO cita(id_mascota,id_servicio,fecha) VALUES (?,1,NOW())",m);
        } else if (tipo.equals("pedido")) jdbc.update("INSERT INTO pedido(id_cliente) VALUES (?)",clienteId);
        else jdbc.update("INSERT INTO reclamo(id_cliente,nombres,documento,correo,tipo,descripcion,solicitud) VALUES (?,'Prueba','PRUEBA','test@example.com','QUEJA','Prueba','Revisión')",clienteId);
        var cambioVinculo=Map.of("nombres","Cliente de prueba","telefono","987654321","idUsuario",""+adminId);
        assertThat(admin.post("/admin/clientes/"+clienteId,cambioVinculo).body()).contains("Este cliente tiene historial");
        assertThat(admin.post("/admin/usuarios/"+usuarioId+"/eliminar",Map.of()).statusCode()).isEqualTo(302);
        assertThat(admin.get("/admin/usuarios").body()).contains("Cuenta desactivada");
        assertThat(jdbc.queryForObject("SELECT activo FROM usuario WHERE id_usuario=?",Boolean.class,usuarioId)).isFalse();
        assertThat(jdbc.queryForObject("SELECT id_usuario FROM cliente WHERE id_cliente=?",Integer.class,clienteId)).isEqualTo(usuarioId);
        assertThat(cliente.get("/mi-cuenta").headers().firstValue("location").orElseThrow()).endsWith("/login?sesion");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_administrativa WHERE id_administrador=? AND id_registro=? AND accion='DESACTIVAR'",Integer.class,adminId,usuarioId)).isEqualTo(1);
        admin.post("/admin/usuarios/"+usuarioId+"/eliminar",Map.of());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_administrativa WHERE id_administrador=? AND id_registro=? AND accion='DESACTIVAR'",Integer.class,adminId,usuarioId)).isEqualTo(1);
    }

    @Test void auditoriaRegistraCrudYNoGuardaClavesNiOperacionesFallidas() throws Exception {
        String codigo="audit-"+UUID.randomUUID().toString().substring(0,20);
        var form=Map.of("nombre",codigo,"codigo",codigo,"descripcion","Descripción privada que no debe registrarse en auditoría");
        admin.get("/admin/categorias");assertThat(admin.post("/admin/categorias",form).statusCode()).isEqualTo(302);
        int id=jdbc.queryForObject("SELECT id_categoria FROM categoria_producto WHERE codigo=?",Integer.class,codigo);categoriaIds.add(id);
        assertThat(admin.post("/admin/categorias/"+id,form).statusCode()).isEqualTo(302);
        assertThat(admin.post("/admin/categorias",form).statusCode()).isEqualTo(200); // duplicado
        assertThat(admin.post("/admin/categorias/"+id+"/eliminar",Map.of()).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForList("SELECT accion FROM auditoria_administrativa WHERE id_administrador=? AND modulo='categorias' AND id_registro=? ORDER BY id",String.class,adminId,id))
                .containsExactly("CREAR","ACTUALIZAR","ELIMINAR");
        String pagina=admin.get("/admin/auditoria").body();
        assertThat(pagina).contains(correo(adminId),"Cuenta de prueba","categorias","ELIMINAR","solo lectura")
                .doesNotContain(CLAVE,NUEVA,hash(adminId),form.get("descripcion"));
        assertThat(cliente.get("/admin/auditoria").statusCode()).isEqualTo(403);
        assertThat(new Navegador().get("/admin/auditoria").statusCode()).isEqualTo(302);
        assertThat(admin.post("/admin/auditoria/1/eliminar",Map.of()).statusCode()).isEqualTo(404);
    }

    @Test void auditoriaSeRevierteConLaTransaccionDelCambio() {
        var actor=new UsuarioAutenticado(usuarios.findById(adminId).orElseThrow());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor,null,actor.getAuthorities()));
        String codigo="rollback-"+UUID.randomUUID().toString().substring(0,20);
        var form=new CategoriaFormulario();form.setNombre(codigo);form.setCodigo(codigo);
        new TransactionTemplate(transacciones).executeWithoutResult(tx->{categorias.guardar(null,form);tx.setRollbackOnly();});
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM categoria_producto WHERE codigo=?",Integer.class,codigo)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_administrativa WHERE id_administrador=?",Integer.class,adminId)).isZero();
    }

    @Test void auditoriaConservaElAutorAunqueOtroAdminElimineSuCuenta() throws Exception {
        String codigo="autor-"+UUID.randomUUID().toString().substring(0,20);
        admin.get("/admin/categorias");admin.post("/admin/categorias",Map.of("nombre",codigo,"codigo",codigo));
        categoriaIds.add(jdbc.queryForObject("SELECT id_categoria FROM categoria_producto WHERE codigo=?",Integer.class,codigo));
        String autorCorreo=correo(adminId);int otro=usuario("ADMIN");var n=new Navegador();n.login(otro,CLAVE);
        assertThat(n.post("/admin/usuarios/"+adminId+"/eliminar",Map.of()).statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE id_usuario=?",Integer.class,adminId)).isZero();
        assertThat(n.get("/admin/auditoria").body()).contains(autorCorreo,"categorias","ELIMINAR");
    }

    class Navegador {
        final HttpClient http=HttpClient.newBuilder().cookieHandler(new CookieManager()).build();String csrf;
        URI uri(String path){return URI.create("http://localhost:"+port+path);}
        HttpResponse<String> get(String path)throws Exception{var r=http.send(HttpRequest.newBuilder(uri(path)).GET().build(),HttpResponse.BodyHandlers.ofString());if(r.body().contains("name=\"_csrf\""))csrf=AdminHttpTest.token(r.body());return r;}
        HttpResponse<String> post(String path,Map<String,String> data)throws Exception{return post(path,data,true);}
        HttpResponse<String> post(String path,Map<String,String> data,boolean proteger)throws Exception{var f=new HashMap<>(data);if(proteger)f.put("_csrf",csrf);return http.send(HttpRequest.newBuilder(uri(path)).header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(AdminHttpTest.codificar(f))).build(),HttpResponse.BodyHandlers.ofString());}
        void login(int id,String clave)throws Exception{get("/login");assertThat(post("/login",Map.of("username",correo(id),"password",clave)).headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta");get(jdbc.queryForObject("SELECT rol FROM usuario WHERE id_usuario=?",String.class,id).equals("ADMIN")?"/admin":"/mi-cuenta");}
    }
}
