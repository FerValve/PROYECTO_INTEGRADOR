package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.MovimientoDetalle;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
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

    /** Fecha del último movimiento (de cualquier estado) que afectó al producto. */
    @Query("""
            select max(m.fecha) from MovimientoDetalle d join d.movimiento m
            where d.producto.id = :productoId
            """)
    LocalDate findUltimaFechaMovimientoProducto(@Param("productoId") Long productoId);

    /** Momento de la última anulación que afectó al producto. */
    @Query("""
            select max(m.anuladoAt) from MovimientoDetalle d join d.movimiento m
            where d.producto.id = :productoId
            """)
    LocalDateTime findUltimaAnulacionProducto(@Param("productoId") Long productoId);

    /** Historial completo de un producto para el kardex, en orden de registro. */
    @Query("""
            select d from MovimientoDetalle d
            join fetch d.movimiento m
            left join fetch m.proveedor
            where d.producto.id = :productoId
            order by m.id
            """)
    List<MovimientoDetalle> findDetallesKardex(@Param("productoId") Long productoId);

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

    /** Movimientos de un rango de fechas para el reporte de la HU-12, en orden cronológico. */
    @EntityGraph(attributePaths = {"proveedor"})
    @Query("""
            select m from Movimiento m
            where m.fecha between :fechaDesde and :fechaHasta
              and (:tipo is null or m.tipo = :tipo)
              and (:estado is null or m.estado = :estado)
              and (:motivo is null or m.motivo = :motivo)
              and (:proveedorId is null or m.proveedor.id = :proveedorId)
            order by m.fecha, m.id
            """)
    List<Movimiento> buscarParaReporte(@Param("fechaDesde") LocalDate fechaDesde,
                                       @Param("fechaHasta") LocalDate fechaHasta,
                                       @Param("tipo") TipoMovimiento tipo,
                                       @Param("estado") EstadoMovimiento estado,
                                       @Param("motivo") MotivoMovimiento motivo,
                                       @Param("proveedorId") Long proveedorId);

    /** Monto de cada movimiento: suma de los subtotales de su detalle. Devuelve pares [id, monto]. */
    @Query("""
            select d.movimiento.id, coalesce(sum(d.subtotal), 0)
            from MovimientoDetalle d
            where d.movimiento.id in :ids
            group by d.movimiento.id
            """)
    List<Object[]> sumarMontos(@Param("ids") Collection<Long> ids);

    /** HU-13: los 5 últimos movimientos registrados (de cualquier tipo y estado). */
    @EntityGraph(attributePaths = {"proveedor"})
    List<Movimiento> findTop5ByOrderByIdDesc();

    /** HU-14: ultimos ingresos registrados (no anulados), mismo orden que dashboard (id desc). */
    @EntityGraph(attributePaths = {"proveedor", "detalles", "detalles.producto"})
    List<Movimiento> findTop5ByTipoAndEstadoOrderByIdDesc(TipoMovimiento tipo, EstadoMovimiento estado);

    /**
     * HU-13: cantidad de movimientos y monto (suma de subtotales) por tipo en un rango de fechas.
     * Devuelve filas [tipo, cantidad, monto].
     */
    @Query("""
            select m.tipo, count(distinct m.id), coalesce(sum(d.subtotal), 0)
            from MovimientoDetalle d join d.movimiento m
            where m.fecha between :fechaDesde and :fechaHasta
              and m.estado = :estado
            group by m.tipo
            """)
    List<Object[]> resumirPorTipo(@Param("fechaDesde") LocalDate fechaDesde,
                                  @Param("fechaHasta") LocalDate fechaHasta,
                                  @Param("estado") EstadoMovimiento estado);
}

