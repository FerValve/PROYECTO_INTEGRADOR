package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    boolean existsByDetallesProductoId(Long productoId);

    @EntityGraph(attributePaths = {
            "detalles",
            "detalles.producto",
            "detalles.producto.unidadMedida",
            "proveedor",
            "usuario",
            "anuladoPor"
    })
    @Query("select m from Movimiento m where m.id = :id")
    Optional<Movimiento> findByIdConDetalle(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Movimiento m where m.id = :id")
    Optional<Movimiento> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"proveedor", "usuario"})
    @Query("""
            select m from Movimiento m
            where (:tipo is null or m.tipo = :tipo)
              and (:estado is null or m.estado = :estado)
              and (:fechaDesde is null or m.fecha >= :fechaDesde)
              and (:fechaHasta is null or m.fecha <= :fechaHasta)
              and (:productoId is null or exists (
                    select d.id from MovimientoDetalle d
                    where d.movimiento = m and d.producto.id = :productoId))
            """)
    Page<Movimiento> buscar(@Param("tipo") TipoMovimiento tipo,
                            @Param("estado") EstadoMovimiento estado,
                            @Param("fechaDesde") LocalDate fechaDesde,
                            @Param("fechaHasta") LocalDate fechaHasta,
                            @Param("productoId") Long productoId,
                            Pageable pageable);
}
