package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.Producto;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigo(String codigo);

    Optional<Producto> findByCodigoIgnoreCase(String codigo);

    boolean existsByCategoriaIdAndActivoTrue(Long categoriaId);

    @Query("""
            select p from Producto p
            where (:q is null or :q = '' or lower(p.codigo) like lower(concat('%', :q, '%'))
                  or lower(p.descripcion) like lower(concat('%', :q, '%')))
              and (:soloActivos = false or p.activo = true)
            """)
    Page<Producto> buscar(@Param("q") String q,
                          @Param("soloActivos") boolean soloActivos,
                          Pageable pageable);
}
