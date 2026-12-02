package com.aisa.almacenapi.repository;

import com.aisa.almacenapi.entity.Usuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsername(String username);

    Optional<Usuario> findByUsernameIgnoreCase(String username);

    boolean existsByUsername(String username);

    boolean existsByUsernameIgnoreCase(String username);

    @Query("select count(u) from Usuario u where u.rol.nombre = :rol and u.activo = true")
    long countActivosByRol(@Param("rol") String rol);
}
