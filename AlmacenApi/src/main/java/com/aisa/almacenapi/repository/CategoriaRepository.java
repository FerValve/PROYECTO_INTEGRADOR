package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.Categoria;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    boolean existsByNombre(String nombre);

    Optional<Categoria> findByNombreIgnoreCase(String nombre);

    Optional<Categoria> findByCodigoIgnoreCase(String codigo);

    Page<Categoria> findByActivoTrue(Pageable pageable);
}
