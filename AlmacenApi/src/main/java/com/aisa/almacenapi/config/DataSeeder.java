package com.aisa.almacenapi.config;

import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.entity.Rol;
import com.aisa.almacenapi.entity.Usuario;
import com.aisa.almacenapi.repository.CategoriaRepository;
import com.aisa.almacenapi.repository.RolRepository;
import com.aisa.almacenapi.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Datos iniciales idempotentes: se insertan solo si no existen. */
@Component
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {

    private final RolRepository rolRepository;
    private final CategoriaRepository categoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin-password}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Rol administrador = crearRolSiNoExiste("ADMINISTRADOR", "Acceso total al sistema");
        crearRolSiNoExiste("ALMACENERO", "Gestión de almacén");

        asignarCodigosProvisionalesFaltantes();

        if (!usuarioRepository.existsByUsername("admin")) {
            usuarioRepository.save(Usuario.builder()
                    .nombreCompleto("Administrador")
                    .username("admin")
                    .password(passwordEncoder.encode(adminPassword))
                    .rol(administrador)
                    .activo(true)
                    .build());
        }
    }

    private Rol crearRolSiNoExiste(String nombre, String descripcion) {
        return rolRepository.findByNombre(nombre)
                .orElseGet(() -> rolRepository.save(Rol.builder()
                        .nombre(nombre)
                        .descripcion(descripcion)
                        .activo(true)
                        .build()));
    }

    /**
     * Asigna un código provisional solo a categorías antiguas que quedaron sin código.
     * Los códigos existentes se conservan sin modificaciones.
     */
    private void asignarCodigosProvisionalesFaltantes() {
        categoriaRepository.findAll().stream()
                .filter(categoria -> categoria.getCodigo() == null || categoria.getCodigo().isBlank())
                .forEach(categoria -> {
                    String codigo = "CAT-" + categoria.getId();
                    int sufijo = 1;
                    while (categoriaRepository.findByCodigoIgnoreCase(codigo).isPresent()) {
                        codigo = "CAT-" + categoria.getId() + "-" + sufijo++;
                    }
                    categoria.setCodigo(codigo);
                    categoriaRepository.save(categoria);
                });
    }
}
