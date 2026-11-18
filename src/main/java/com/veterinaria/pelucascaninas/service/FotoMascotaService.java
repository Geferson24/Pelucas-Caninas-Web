package com.veterinaria.pelucascaninas.service;

import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FotoMascotaService {
    private static final Logger log = LoggerFactory.getLogger(FotoMascotaService.class);
    public static final long MAX_BYTES = 5L * 1024 * 1024;
    private final Path directorio;

    public FotoMascotaService(@Value("${app.fotos-mascotas.directorio}") String directorio) {
        this.directorio = Path.of(directorio).toAbsolutePath().normalize();
    }

    public String guardar(MultipartFile foto, String anterior) {
        byte[] imagen = normalizar(foto);
        if (!TransactionSynchronizationManager.isSynchronizationActive())
            throw new IllegalStateException("La foto debe guardarse dentro de una transacción.");
        String nombre = UUID.randomUUID() + ".jpg";
        Path destino = ruta(nombre);
        boolean creada = false;
        try {
            Files.createDirectories(directorio);
            Files.createFile(destino);
            creada = true;
            Files.write(destino, imagen, StandardOpenOption.WRITE);
        } catch (IOException ex) {
            if (creada) eliminar(nombre);
            log.warn("No se pudo guardar una foto de mascota.", ex);
            throw new FormularioInvalidoException("foto", "No pudimos guardar la foto. Vuelve a intentarlo.");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                // No perder la foto anterior si la escritura en MySQL falla.
                eliminar(status == STATUS_COMMITTED ? anterior : nombre);
            }
        });
        return nombre;
    }

    public byte[] normalizar(MultipartFile foto) {
        if (foto.getSize() == 0 || foto.getSize() > MAX_BYTES)
            throw invalida("Selecciona una foto de hasta 5 MB.");
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(foto.getBytes()))) {
            if (input == null) throw invalida("Selecciona una imagen JPG o PNG válida.");
            var lectores = ImageIO.getImageReaders(input);
            if (!lectores.hasNext()) throw invalida("Selecciona una imagen JPG o PNG válida.");
            var lector = lectores.next();
            BufferedImage original = null;
            try {
                String formato = lector.getFormatName();
                if (!formato.equalsIgnoreCase("JPEG") && !formato.equalsIgnoreCase("PNG"))
                    throw invalida("Solo se admiten fotos JPG y PNG.");
                lector.setInput(input, true, true);
                int ancho = lector.getWidth(0), alto = lector.getHeight(0);
                if (ancho <= 0 || alto <= 0 || ancho > 8192 || alto > 8192 || (long) ancho * alto > 20_000_000)
                    throw invalida("La foto tiene demasiada resolución. Elige una versión más pequeña (hasta 20 megapíxeles).");
                original = lector.read(0);
                double escala = Math.min(1, 1600.0 / Math.max(ancho, alto));
                var salida = new BufferedImage(Math.max(1, (int) (ancho * escala)),
                        Math.max(1, (int) (alto * escala)), BufferedImage.TYPE_INT_RGB);
                var dibujo = salida.createGraphics();
                try {
                    dibujo.setColor(Color.WHITE); dibujo.fillRect(0, 0, salida.getWidth(), salida.getHeight());
                    dibujo.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    dibujo.drawImage(original, 0, 0, salida.getWidth(), salida.getHeight(), null);
                } finally { dibujo.dispose(); }
                try (var bytes = new ByteArrayOutputStream()) {
                    if (!ImageIO.write(salida, "jpg", bytes)) throw new IOException("No hay codificador JPEG.");
                    // Se vuelve a codificar: no se almacena el original ni sus metadatos.
                    return bytes.toByteArray();
                } finally { salida.flush(); }
            } finally { lector.dispose(); if (original != null) original.flush(); }
        } catch (IOException ex) {
            throw invalida("No pudimos leer la imagen. Selecciona otra foto JPG o PNG.");
        }
    }

    public byte[] leer(String nombre) {
        if (nombre == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        try { return Files.readAllBytes(ruta(nombre)); }
        catch (IOException ex) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
    }

    public void eliminarAlConfirmar(String nombre) {
        if (nombre == null) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) { if (status == STATUS_COMMITTED) eliminar(nombre); }
        });
    }

    private Path ruta(String nombre) {
        if (!nombre.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.jpg"))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return directorio.resolve(nombre);
    }
    private void eliminar(String nombre) {
        if (nombre == null) return;
        try { Files.deleteIfExists(ruta(nombre)); }
        catch (IOException ex) { log.warn("No se pudo retirar una foto de mascota anterior.", ex); }
    }
    private FormularioInvalidoException invalida(String mensaje) { return new FormularioInvalidoException("foto", mensaje); }
}
