package com.veterinaria.pelucascaninas;

import com.veterinaria.pelucascaninas.service.FotoMascotaService;
import com.veterinaria.pelucascaninas.service.FormularioInvalidoException;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import static org.assertj.core.api.Assertions.*;

class FotoMascotaServiceTest {
    @TempDir Path carpeta;
    FotoMascotaService servicio() { return new FotoMascotaService(carpeta.toString()); }

    @Test void verificaElContenidoRealYNoConfiaEnLaExtensionNiEnElTipoDeclarado() throws Exception {
        var png = new MockMultipartFile("foto", "falsa.html", "text/html", CuentaClienteTest.imagen(0x224488));
        byte[] jpeg = servicio().normalizar(png);
        assertThat(jpeg[0] & 255).isEqualTo(255); assertThat(jpeg[1] & 255).isEqualTo(216);
        assertThat(ImageIO.read(new ByteArrayInputStream(jpeg))).isNotNull();
        assertThatThrownBy(() -> servicio().normalizar(new MockMultipartFile("foto", "falsa.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes())))
                .isInstanceOf(FormularioInvalidoException.class);
    }

    @Test void rechazaFormatosNoPermitidosAunqueSeanImagenes() throws Exception {
        var imagen = new BufferedImage(20,20,BufferedImage.TYPE_INT_RGB);
        var bytes = new ByteArrayOutputStream(); ImageIO.write(imagen,"gif",bytes);
        assertThatThrownBy(() -> servicio().normalizar(new MockMultipartFile("foto", "foto.gif", "image/gif", bytes.toByteArray())))
                .isInstanceOf(FormularioInvalidoException.class).hasMessageContaining("Solo se admiten");
    }

    @Test void limitaResolucionAntesDeDecodificarYReduceLasFotosGrandes() throws Exception {
        var ancha = new BufferedImage(9000,1,BufferedImage.TYPE_INT_RGB);
        var bytes = new ByteArrayOutputStream(); ImageIO.write(ancha,"png",bytes); ancha.flush();
        assertThatThrownBy(() -> servicio().normalizar(new MockMultipartFile("foto", "foto.png", "image/png", bytes.toByteArray())))
                .isInstanceOf(FormularioInvalidoException.class).hasMessageContaining("resolución");
        var grande = new BufferedImage(3200,80,BufferedImage.TYPE_INT_RGB);
        bytes.reset(); ImageIO.write(grande,"png",bytes); grande.flush();
        byte[] normalizada = servicio().normalizar(new MockMultipartFile("foto", "foto.png", "image/png", bytes.toByteArray()));
        var salida = ImageIO.read(new ByteArrayInputStream(normalizada));
        assertThat(salida.getWidth()).isEqualTo(1600); assertThat(salida.getHeight()).isEqualTo(40);
    }

    @Test void unPngTransparenteSeGuardaSobreFondoBlanco() throws Exception {
        var imagen = new BufferedImage(10,10,BufferedImage.TYPE_INT_ARGB);
        var bytes = new ByteArrayOutputStream(); ImageIO.write(imagen,"png",bytes); imagen.flush();
        byte[] jpeg = servicio().normalizar(new MockMultipartFile("foto", "foto.png", "image/png", bytes.toByteArray()));
        var salida = ImageIO.read(new ByteArrayInputStream(jpeg));
        assertThat(salida.getRGB(5,5) & 0xffffff).isEqualTo(0xffffff);
    }

    @Test void noPermiteLeerRutasArbitrariasDelServidor() {
        assertThatThrownBy(() -> servicio().leer("../../pom.xml")).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThatThrownBy(() -> servicio().leer("C:\\Windows\\win.ini")).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
}
