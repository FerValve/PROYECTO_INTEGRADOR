package com.aisa.almacenapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aisa.almacenapi.dto.request.UsuarioUpdateRequest;
import com.aisa.almacenapi.dto.response.UsuarioResponse;
import com.aisa.almacenapi.entity.Rol;
import com.aisa.almacenapi.entity.Usuario;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.repository.RolRepository;
import com.aisa.almacenapi.repository.UsuarioRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceImplTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RolRepository rolRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioServiceImpl usuarioService;

    private Rol rolAdministrador;
    private Rol rolAlmacenero;

    @BeforeEach
    void setUp() {
        rolAdministrador = Rol.builder().id(1L).nombre("ADMINISTRADOR").activo(true).build();
        rolAlmacenero = Rol.builder().id(2L).nombre("ALMACENERO").activo(true).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin", null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void reactivarUsuarioInactivo() {
        Usuario usuario = usuario(2L, "almacenero", rolAlmacenero, false);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(usuario)).thenAnswer(invocation -> invocation.getArgument(0));

        UsuarioResponse response = usuarioService.activar(2L);

        assertThat(usuario.isActivo()).isTrue();
        assertThat(response.activo()).isTrue();
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void reactivarUsuarioYaActivo() {
        Usuario usuario = usuario(2L, "almacenero", rolAlmacenero, true);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> usuarioService.activar(2L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("El usuario ya está activo");

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void noPuedeDesactivarSuPropiaCuenta() {
        Usuario usuario = usuario(1L, "admin", rolAdministrador, true);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> usuarioService.desactivar(1L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("No puedes desactivar tu propia cuenta");

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void noPuedeDesactivarAlUltimoAdministradorActivo() {
        Usuario usuario = usuario(2L, "otro-admin", rolAdministrador, true);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.countActivosByRol("ADMINISTRADOR")).thenReturn(1L);

        assertThatThrownBy(() -> usuarioService.desactivar(2L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("No se puede desactivar al último administrador activo");

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void puedeDesactivarAdministradorCuandoHayOtroActivo() {
        Usuario usuario = usuario(2L, "otro-admin", rolAdministrador, true);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.countActivosByRol("ADMINISTRADOR")).thenReturn(2L);

        usuarioService.desactivar(2L);

        assertThat(usuario.isActivo()).isFalse();
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void noPuedeCambiarRolAlUltimoAdministradorActivo() {
        Usuario usuario = usuario(2L, "otro-admin", rolAdministrador, true);
        UsuarioUpdateRequest request = new UsuarioUpdateRequest(
                "Otro administrador", "otro-admin", null, 2L);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(2L)).thenReturn(Optional.of(rolAlmacenero));
        when(usuarioRepository.countActivosByRol("ADMINISTRADOR")).thenReturn(1L);

        assertThatThrownBy(() -> usuarioService.actualizar(2L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessage("No se puede desactivar al último administrador activo");

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    private Usuario usuario(Long id, String username, Rol rol, boolean activo) {
        return Usuario.builder()
                .id(id)
                .nombreCompleto(username)
                .username(username)
                .password("test")
                .rol(rol)
                .activo(activo)
                .build();
    }
}
