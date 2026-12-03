package com.veterinaria.pelucascaninas.repository;

import com.veterinaria.pelucascaninas.entity.UsuarioEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<UsuarioEntity, Integer> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UsuarioEntity u where u.id = :id")
    Optional<UsuarioEntity> bloquearPorId(@Param("id") Integer id);
    List<UsuarioEntity> findAllByOrderByIdDesc();

    boolean existsByCorreoIgnoreCaseAndIdNot(String correo, Integer id);

    Optional<UsuarioEntity> findByCorreoIgnoreCase(String correo);

    Optional<UsuarioEntity> findByGoogleId(String googleId);

    boolean existsByRolAndActivoTrue(String rol);

    long countByRolAndActivoTrue(String rol);

    // Un orden común evita que dos administradores retiren a la vez el último acceso.
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UsuarioEntity u where u.rol = 'ADMIN' and u.activo = true order by u.id")
    List<UsuarioEntity> bloquearAdministradoresActivos();
}
