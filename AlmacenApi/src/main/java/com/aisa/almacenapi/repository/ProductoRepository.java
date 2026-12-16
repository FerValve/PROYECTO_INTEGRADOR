package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.Producto;
import jakarta.persistence.LockModeType;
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

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigo(String codigo);

    Optional<Producto> findByCodigoIgnoreCase(String codigo);

    boolean existsByCategoriaIdAndActivoTrue(Long categoriaId);

    boolean existsByUnidadMedidaId(Long unidadMedidaId);

    @Query("""
            select p from Producto p
            where (:q is null or :q = '' or lower(p.codigo) like lower(concat('%', :q, '%'))
                  or lower(p.descripcion) like lower(concat('%', :q, '%')))
              and (:soloActivos = false or p.activo = true)
            """)
    Page<Producto> buscar(@Param("q") String q,
                          @Param("soloActivos") boolean soloActivos,
                          Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id in :ids order by p.id")
    List<Producto> findAllByIdForUpdate(@Param("ids") Collection<Long> ids);

    @EntityGraph(attributePaths = {"categoria", "unidadMedida"})
    @Query("""
            select p from Producto p
            where (:categoriaId is null or p.categoria.id = :categoriaId)
              and (:q is null or :q = '' or lower(p.codigo) like lower(concat('%', :q, '%'))
                  or lower(p.descripcion) like lower(concat('%', :q, '%')))
            """)
    Page<Producto> buscarExistencias(@Param("categoriaId") Long categoriaId,
                                     @Param("q") String q,
                                     Pageable pageable);

    /** HU-14: productos activos sin ingresos/salidas no anulados desde la fecha indicada. */
    @EntityGraph(attributePaths = {"unidadMedida"})
    @Query("""
            select p from Producto p
            where p.activo = true
              and not exists (
                select 1 from MovimientoDetalle d
                join d.movimiento m
                where d.producto = p
                  and m.estado <> com.aisa.almacenapi.entity.enums.EstadoMovimiento.ANULADO
                  and m.fecha >= :desde
              )
            order by p.codigo
            """)
    List<Producto> findActivosSinMovimientoDesde(@Param("desde") java.time.LocalDate desde);
}

