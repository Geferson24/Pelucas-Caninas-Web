package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.service.ContrasenaService;
import java.net.*;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={"app.login.max-intentos=3","app.login.max-intentos-ip=1000"})
class IntentosLoginHttpTest {
    @LocalServerPort int port; @Autowired JdbcTemplate jdbc; @Autowired ContrasenaService claves;
    String correo; static final String CLAVE="LoginTemporal2026!";
    @BeforeEach void preparar(){correo="limite-"+UUID.randomUUID()+"@example.com";jdbc.update("INSERT INTO usuario(nombre,correo,password_hash,rol,activo) VALUES ('Prueba',?,?,'CLIENTE',true)",correo,claves.encode(CLAVE));}
    @AfterEach void limpiar(){jdbc.update("DELETE FROM usuario WHERE correo=?",correo);}
    @Test void tresFallosBloqueanInclusoLaClaveCorrectaYUnaSesionNueva()throws Exception{
        var n=new Navegador();n.get("/login");
        for(int i=0;i<2;i++)assertThat(n.login(correo,"Incorrecta2026!",true).headers().firstValue("location").orElseThrow()).endsWith("/login?error");
        assertThat(n.login(correo,"Incorrecta2026!",true).headers().firstValue("location").orElseThrow()).endsWith("/login?espera");
        var otro=new Navegador();otro.get("/login");
        assertThat(otro.login(" "+correo.toUpperCase(Locale.ROOT)+" ",CLAVE,true).headers().firstValue("location").orElseThrow()).endsWith("/login?espera");
        assertThat(otro.get("/login?espera").body()).contains("Demasiados intentos");
        assertThat(otro.get("/mi-cuenta").statusCode()).isEqualTo(302);
    }
    @Test void exitoReiniciaLosFallosDeLaCuenta()throws Exception{
        var n=new Navegador();n.get("/login");
        for(int i=0;i<2;i++)n.login(correo,"Incorrecta2026!",true);
        assertThat(n.login(correo,CLAVE,true).headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta");
        var otro=new Navegador();otro.get("/login");
        for(int i=0;i<2;i++)assertThat(otro.login(correo,"Incorrecta2026!",true).headers().firstValue("location").orElseThrow()).endsWith("/login?error");
        assertThat(otro.login(correo,CLAVE,true).headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta");
    }
    @Test void csrfRechazadoNoConsumeIntentos()throws Exception{
        var n=new Navegador();n.get("/login");
        for(int i=0;i<4;i++)assertThat(n.login(correo,"Incorrecta2026!",false).statusCode()).isEqualTo(403);
        assertThat(n.login(correo,CLAVE,true).headers().firstValue("location").orElseThrow()).endsWith("/mi-cuenta");
    }
    class Navegador{
        final HttpClient http=HttpClient.newBuilder().cookieHandler(new CookieManager()).build();String csrf;
        URI uri(String path){return URI.create("http://localhost:"+port+path);}
        HttpResponse<String> get(String path)throws Exception{var r=http.send(HttpRequest.newBuilder(uri(path)).GET().build(),HttpResponse.BodyHandlers.ofString());if(r.body().contains("name=\"_csrf\""))csrf=AdminHttpTest.token(r.body());return r;}
        HttpResponse<String> login(String c,String clave,boolean proteger)throws Exception{var f=new HashMap<>(Map.of("username",c,"password",clave));if(proteger)f.put("_csrf",csrf);return http.send(HttpRequest.newBuilder(uri("/login")).header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(AdminHttpTest.codificar(f))).build(),HttpResponse.BodyHandlers.ofString());}
    }
}
