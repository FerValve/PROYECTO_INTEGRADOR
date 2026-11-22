package com.aisa.almacenapi.config;

import com.aisa.almacenapi.entity.Rol;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.entity.Usuario;
import com.aisa.almacenapi.repository.RolRepository;
import com.aisa.almacenapi.repository.UnidadMedidaRepository;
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
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin-password}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Rol administrador = crearRolSiNoExiste("ADMINISTRADOR", "Acceso total al sistema");
        crearRolSiNoExiste("ALMACENERO", "Gestión de almacén");

        crearUnidadSiNoExiste("plancha", "PL");
        crearUnidadSiNoExiste("kilo", "KG");
        crearUnidadSiNoExiste("metro", "M");
        crearUnidadSiNoExiste("galón", "GAL");
        crearUnidadSiNoExiste("unidad", "UND");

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

    private void crearUnidadSiNoExiste(String nombre, String abreviatura) {
        if (!unidadMedidaRepository.existsByNombre(nombre)) {
            unidadMedidaRepository.save(UnidadMedida.builder()
                    .nombre(nombre)
                    .abreviatura(abreviatura)
                    .activo(true)
                    .build());
        }
    }
}
