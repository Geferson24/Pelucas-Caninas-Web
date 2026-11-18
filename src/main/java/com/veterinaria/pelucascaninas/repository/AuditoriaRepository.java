package com.veterinaria.pelucascaninas.repository;

import com.veterinaria.pelucascaninas.entity.AuditoriaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

public interface AuditoriaRepository extends Repository<AuditoriaEntity, Long> {
    AuditoriaEntity save(AuditoriaEntity registro);
    Page<AuditoriaEntity> findAllByOrderByIdDesc(Pageable pagina);
}
