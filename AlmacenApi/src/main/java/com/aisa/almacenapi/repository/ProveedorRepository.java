package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.Proveedor;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    boolean existsByRuc(String ruc);

    Optional<Proveedor> findByRuc(String ruc);

    Page<Proveedor> findByActivoTrue(Pageable pageable);
}
