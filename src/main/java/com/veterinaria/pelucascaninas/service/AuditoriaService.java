package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.entity.AuditoriaEntity;
import com.veterinaria.pelucascaninas.repository.AuditoriaRepository;
import com.veterinaria.pelucascaninas.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class AuditoriaService {
    private final AuditoriaRepository repository;

    public Page<AuditoriaEntity> listar(int pagina) {
        return repository.findAllByOrderByIdDesc(PageRequest.of(Math.max(0, pagina), 30));
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void registrar(String modulo, String accion, Integer id) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UsuarioAutenticado actor)
                || auth.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) return;
        var r = new AuditoriaEntity();
        r.setIdAdministrador(actor.getId()); r.setNombreAdministrador(actor.getNombre());
        r.setCorreoAdministrador(actor.getUsername()); r.setModulo(modulo); r.setAccion(accion); r.setIdRegistro(id);
        repository.save(r);
    }
}
