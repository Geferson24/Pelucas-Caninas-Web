package com.veterinaria.pelucascaninas.repository;

import com.veterinaria.pelucascaninas.entity.ClienteEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ClienteRepository extends JpaRepository<ClienteEntity, Integer> {
    Optional<ClienteEntity> findByUsuarioId(Integer usuarioId);
    @EntityGraph(attributePaths = "usuario")
    List<ClienteEntity> findAllByOrderByIdDesc();

    @Override
    @EntityGraph(attributePaths = "usuario")
    Optional<ClienteEntity> findById(Integer id);

    boolean existsByUsuarioIdAndIdNot(Integer usuarioId, Integer id);

    @Query("select count(c) from ClienteEntity c where c.usuario.id = :usuarioId and "
            + "(exists (select ci.id from CitaEntity ci where ci.mascota.cliente.id = c.id) "
            + "or exists (select p.id from PedidoEntity p where p.cliente.id = c.id) "
            + "or exists (select r.id from ReclamoEntity r where r.cliente.id = c.id))")
    long contarConHistorial(@Param("usuarioId") Integer usuarioId);
}
