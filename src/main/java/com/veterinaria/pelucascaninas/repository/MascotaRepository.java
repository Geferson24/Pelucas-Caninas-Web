package com.veterinaria.pelucascaninas.repository;

import com.veterinaria.pelucascaninas.entity.MascotaEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface MascotaRepository extends JpaRepository<MascotaEntity, Integer> {
    List<MascotaEntity> findByClienteUsuarioIdOrderByIdDesc(Integer usuarioId);

    Optional<MascotaEntity> findByIdAndClienteUsuarioId(Integer id, Integer usuarioId);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MascotaEntity m where m.id = :id and m.cliente.usuario.id = :usuarioId")
    Optional<MascotaEntity> bloquearPropia(@Param("id") Integer id, @Param("usuarioId") Integer usuarioId);
    @EntityGraph(attributePaths = "cliente")
    List<MascotaEntity> findAllByOrderByIdDesc();

    @Override
    @EntityGraph(attributePaths = "cliente")
    Optional<MascotaEntity> findById(Integer id);

    
}
