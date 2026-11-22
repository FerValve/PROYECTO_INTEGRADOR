package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.UnidadMedida;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnidadMedidaRepository extends JpaRepository<UnidadMedida, Long> {

    boolean existsByNombre(String nombre);

    Page<UnidadMedida> findByActivoTrue(Pageable pageable);
}
