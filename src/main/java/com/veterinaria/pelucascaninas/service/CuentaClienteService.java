package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.dto.*;
import com.veterinaria.pelucascaninas.entity.*;
import com.veterinaria.pelucascaninas.repository.*;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CuentaClienteService {
    private final UsuarioRepository usuarios;
    private final ClienteRepository clientes;
    private final MascotaRepository mascotas;
    private final CitaRepository citas;
    private final ServicioRepository servicios;
    private final FotoMascotaService fotos;
    private static final List<String> ACTIVAS = List.of("PENDIENTE", "CONFIRMADA", "EN_ATENCION");

    public record DatosCuenta(String nombre, String correo, boolean perfilCompleto, boolean cuentaGoogle) { }

    public DatosCuenta datos(Integer usuarioId) {
        var u = usuarios.findById(usuarioId).orElseThrow(this::noEncontrado);
        var perfil = clientes.findByUsuarioId(usuarioId);
        return new DatosCuenta(perfil.map(ClienteEntity::getNombres).orElse(u.getNombre()),
                u.getCorreo(), perfil.isPresent(), "GOOGLE".equals(u.getProveedor()));
    }

    public PerfilClienteFormulario perfil(Integer usuarioId) {
        var u = usuarios.findById(usuarioId).orElseThrow(this::noEncontrado);
        var form = new PerfilClienteFormulario();
        clientes.findByUsuarioId(usuarioId).ifPresentOrElse(c -> {
            form.setNombres(c.getNombres()); form.setApellidos(c.getApellidos());
            form.setTelefono(c.getTelefono()); form.setCorreo(c.getCorreo());
        }, () -> {
            form.setNombres(u.getNombre().length() <= 80 ? u.getNombre() : "");
            form.setCorreo(u.getCorreo());
        });
        return form;
    }

    @Transactional
    public void guardarPerfil(Integer usuarioId, PerfilClienteFormulario form) {
        // El bloqueo serializa el primer guardado: nunca se crean dos fichas para la misma cuenta.
        var u = usuarios.bloquearPorId(usuarioId).orElseThrow(this::noEncontrado);
        if (!u.isActivo() || !"CLIENTE".equals(u.getRol()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        var c = clientes.findByUsuarioId(usuarioId).orElseGet(ClienteEntity::new);
        c.setUsuario(u);
        c.setNombres(form.getNombres().trim()); c.setApellidos(limpiar(form.getApellidos()));
        c.setTelefono(form.getTelefono().trim()); c.setCorreo(limpiar(form.getCorreo()));
        clientes.saveAndFlush(c);
    }

    public List<MascotaEntity> mascotas(Integer usuarioId) {
        return mascotas.findByClienteUsuarioIdOrderByIdDesc(usuarioId);
    }

    public MascotaClienteFormulario mascota(Integer usuarioId, Integer id) {
        var m = propia(usuarioId, id);
        var form = new MascotaClienteFormulario();
        form.setNombre(m.getNombre()); form.setEspecie("PERRO"); form.setRaza(m.getRaza());
        form.setFechaNacimiento(m.getFechaNacimiento()); form.setObservaciones(m.getObservaciones());
        return form;
    }

    public void comprobarMascota(Integer usuarioId, Integer id) { propia(usuarioId, id); }

    public boolean tieneFoto(Integer usuarioId, Integer id) { return propia(usuarioId, id).getFoto() != null; }

    public byte[] foto(Integer usuarioId, Integer id) { return fotos.leer(propia(usuarioId, id).getFoto()); }

    @Transactional
    public void guardarMascota(Integer usuarioId, Integer id, MascotaClienteFormulario form) {
        var cliente = clientes.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new FormularioInvalidoException("", "Completa primero tu perfil de contacto."));
        var m = id == null ? new MascotaEntity() : mascotas.bloquearPropia(id, usuarioId).orElseThrow(this::noEncontrado);
        m.setCliente(cliente);
        m.setNombre(form.getNombre().trim()); m.setEspecie("PERRO");
        m.setRaza(limpiar(form.getRaza())); m.setFechaNacimiento(form.getFechaNacimiento());
        m.setObservaciones(limpiar(form.getObservaciones()));
        if (form.getFoto() != null && (!form.getFoto().isEmpty()
                || (form.getFoto().getOriginalFilename() != null && !form.getFoto().getOriginalFilename().isBlank())))
            m.setFoto(fotos.guardar(form.getFoto(), m.getFoto()));
        mascotas.saveAndFlush(m);
    }

    public List<CitaEntity> citas(Integer usuarioId) {
        return citas.findByMascotaClienteUsuarioIdOrderByFechaDesc(usuarioId);
    }

    public List<ServicioEntity> serviciosDisponibles() { return servicios.findByEstadoOrderByIdAsc("ACTIVO"); }

    @Transactional
    public void solicitar(Integer usuarioId, SolicitudCitaFormulario form) {
        // No se recibe un cliente, estado o precio desde el navegador.
        var mascota = mascotas.bloquearPropia(form.getIdMascota(), usuarioId).orElseThrow(this::noEncontrado);
        var ids = form.getIdAdicionales();
        if (ids == null || ids.size() > 20 || ids.stream().anyMatch(id -> id == null || id <= 0)
                || new java.util.HashSet<>(ids).size() != ids.size())
            throw new FormularioInvalidoException("idAdicionales", "Selecciona servicios adicionales válidos, sin repetirlos.");
        var extras = servicios.findAllById(ids).stream()
                .sorted(java.util.Comparator.comparing(ServicioEntity::getId)).toList();
        if (extras.size() != ids.size() || extras.stream().anyMatch(s -> !"ACTIVO".equals(s.getEstado()) || !"ADICIONAL".equals(s.getTipo())))
            throw new FormularioInvalidoException("idAdicionales", "Un servicio adicional ya no está disponible. Revisa tu selección.");
        boolean soloAdicionales = Integer.valueOf(0).equals(form.getIdServicio());
        if (soloAdicionales && extras.isEmpty())
            throw new FormularioInvalidoException("idAdicionales", "Selecciona al menos un servicio adicional.");
        // La cita siempre conserva una relación con un servicio real del catálogo.
        var servicio = soloAdicionales ? extras.getFirst() : servicios.findById(form.getIdServicio())
                .filter(s -> "ACTIVO".equals(s.getEstado()) && "PLAN".equals(s.getTipo()))
                .orElseThrow(() -> new FormularioInvalidoException("idServicio", "El servicio ya no está disponible. Selecciona otro."));
        var complementos = soloAdicionales ? extras.subList(1, extras.size()) : extras;
        var fecha = form.getFecha().withNano(0);
        if (!fecha.isAfter(LocalDateTime.now()))
            throw new FormularioInvalidoException("fecha", "Selecciona una fecha y hora futuras.");
        if (citas.existsByMascotaIdAndFechaAndEstadoIn(mascota.getId(), fecha, ACTIVAS))
            throw new FormularioInvalidoException("fecha", "Tu mascota ya tiene una solicitud para esa fecha y hora.");
        var cita = new CitaEntity();
        cita.setMascota(mascota); cita.setServicio(servicio); cita.setFecha(fecha);
        cita.setObservaciones(limpiar(form.getObservaciones()));
        cita.setAdicionalesSolicitados(complementos.isEmpty() ? null : complementos.stream().map(ServicioEntity::getNombre)
                .collect(java.util.stream.Collectors.joining("\n")));
        cita.setEstado("PENDIENTE"); cita.setPrecioAcordado(null);
        citas.saveAndFlush(cita);
    }

    @Transactional
    public void cancelar(Integer usuarioId, Integer id) {
        if (!citas.existsByIdAndMascotaClienteUsuarioId(id, usuarioId)) throw noEncontrado();
        if (citas.cancelarPropiaPendiente(id, usuarioId, LocalDateTime.now()) != 1)
            throw new IllegalArgumentException("Solo puedes cancelar solicitudes pendientes cuya fecha aún no ha llegado. Para otros cambios, contáctanos.");
    }

    private MascotaEntity propia(Integer usuarioId, Integer id) {
        return mascotas.findByIdAndClienteUsuarioId(id, usuarioId).orElseThrow(this::noEncontrado);
    }
    private ResponseStatusException noEncontrado() { return new ResponseStatusException(HttpStatus.NOT_FOUND); }
    private String limpiar(String valor) { return valor == null || valor.isBlank() ? null : valor.trim(); }
}
