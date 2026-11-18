package com.veterinaria.pelucascaninas.repository;

import com.veterinaria.pelucascaninas.entity.CitaEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface CitaRepository extends JpaRepository<CitaEntity, Integer> {
    @EntityGraph(attributePaths = {"mascota", "servicio"})
    List<CitaEntity> findByMascotaClienteUsuarioIdOrderByFechaDesc(Integer usuarioId);

    boolean existsByMascotaIdAndFechaAndEstadoIn(Integer mascotaId, java.time.LocalDateTime fecha, java.util.Collection<String> estados);

    boolean existsByIdAndMascotaClienteUsuarioId(Integer id, Integer usuarioId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CitaEntity c set c.estado = 'CANCELADA' where c.id = :id and c.mascota.cliente.usuario.id = :usuarioId and c.estado = 'PENDIENTE' and c.fecha > :ahora")
    int cancelarPropiaPendiente(@Param("id") Integer id, @Param("usuarioId") Integer usuarioId,
            @Param("ahora") java.time.LocalDateTime ahora);
    @EntityGraph(attributePaths = {"mascota.cliente", "servicio"})
    List<CitaEntity> findAllByOrderByIdDesc();

    @Override
    @EntityGraph(attributePaths = {"mascota.cliente", "servicio"})
    Optional<CitaEntity> findById(Integer id);

    
}
