package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.UnidadMedida;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnidadMedidaRepository extends JpaRepository<UnidadMedida, Long> {

    Optional<UnidadMedida> findByNombreIgnoreCase(String nombre);

    Page<UnidadMedida> findByActivoTrue(Pageable pageable);
}
