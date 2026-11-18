package com.veterinaria.pelucascaninas.repository;

import com.veterinaria.pelucascaninas.entity.ProductoEntity;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductoRepository extends JpaRepository<ProductoEntity, Integer> {
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically=true)
    @org.springframework.data.jpa.repository.Query("update ProductoEntity p set p.stock=p.stock-:cantidad where p.id=:id and p.estado='ACTIVO' and p.stock>=:cantidad")
    int descontarStock(@org.springframework.data.repository.query.Param("id") Integer id,@org.springframework.data.repository.query.Param("cantidad") int cantidad);
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically=true)
    @org.springframework.data.jpa.repository.Query("update ProductoEntity p set p.stock=p.stock+:cantidad where p.id=:id and p.stock<=:maximo")
    int devolverStock(@org.springframework.data.repository.query.Param("id") Integer id,@org.springframework.data.repository.query.Param("cantidad") int cantidad,@org.springframework.data.repository.query.Param("maximo") int maximo);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from ProductoEntity p where p.id = :id")
    java.util.Optional<ProductoEntity> bloquearPorId(@org.springframework.data.repository.query.Param("id") Integer id);
    @EntityGraph(attributePaths = "categoria")
    List<ProductoEntity> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = "categoria")
    List<ProductoEntity> findTop3ByOrderByIdDesc();

    @EntityGraph(attributePaths = "categoria")
    List<ProductoEntity> findByEstadoOrderByIdAsc(String estado);

    boolean existsByCategoriaId(Integer idCategoria);
}
