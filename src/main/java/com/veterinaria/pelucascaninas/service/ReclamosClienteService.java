package com.veterinaria.pelucascaninas.service;
import com.veterinaria.pelucascaninas.dto.ReclamoClienteFormulario;
import com.veterinaria.pelucascaninas.entity.ReclamoEntity;
import com.veterinaria.pelucascaninas.repository.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class ReclamosClienteService {
    private final ReclamoRepository reclamos;
    private final ClienteRepository clientes;
    @Transactional public Integer enviar(Integer usuarioId,ReclamoClienteFormulario f) {
        var r=new ReclamoEntity();
        if(usuarioId!=null) r.setCliente(clientes.findByUsuarioId(usuarioId).orElseThrow(() -> new FormularioInvalidoException("", "Completa tu perfil antes de registrar un reclamo vinculado a tu cuenta.")));
        r.setNombres(f.getNombres().trim());r.setDocumento(f.getDocumento().trim());r.setCorreo(f.getCorreo().trim());
        r.setTelefono(f.getTelefono()==null||f.getTelefono().isBlank()?null:f.getTelefono().trim());
        r.setTipo(f.getTipo());r.setDescripcion(f.getDescripcion().trim());r.setSolicitud(f.getSolicitud().trim());r.setEstado("PENDIENTE");
        return reclamos.saveAndFlush(r).getId();
    }
    public List<ReclamoEntity> listar(Integer usuarioId) { return reclamos.findByClienteUsuarioIdOrderByIdDesc(usuarioId); }
    public ReclamoEntity propio(Integer usuarioId,Integer id) { return reclamos.findByIdAndClienteUsuarioId(id,usuarioId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)); }
}
