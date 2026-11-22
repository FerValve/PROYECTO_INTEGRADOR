package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.UsuarioCreateRequest;
import com.aisa.almacenapi.dto.request.UsuarioUpdateRequest;
import com.aisa.almacenapi.dto.response.UsuarioResponse;
import com.aisa.almacenapi.entity.Rol;
import com.aisa.almacenapi.entity.Usuario;
import com.aisa.almacenapi.exception.BadRequestException;
import com.aisa.almacenapi.exception.DuplicateResourceException;
import com.aisa.almacenapi.exception.ResourceNotFoundException;
import com.aisa.almacenapi.repository.RolRepository;
import com.aisa.almacenapi.repository.UsuarioRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public List<UsuarioResponse> listar() {
        return usuarioRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Override
    public UsuarioResponse obtener(Long id) {
        return toResponse(findUsuario(id));
    }

    @Override
    @Transactional
    public UsuarioResponse crear(UsuarioCreateRequest request) {
        validarUsernameUnico(request.getUsername(), null);
        Rol rol = findRolActivo(request.getRolId());

        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombreCompleto(request.getNombreCompleto())
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .rol(rol)
                .activo(true)
                .build());
        return toResponse(usuario);
    }

    @Override
    @Transactional
    public UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request) {
        Usuario usuario = findUsuario(id);
        validarUsernameUnico(request.getUsername(), id);
        Rol rol = findRolActivo(request.getRolId());

        usuario.setNombreCompleto(request.getNombreCompleto());
        usuario.setUsername(request.getUsername());
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        usuario.setRol(rol);

        return toResponse(usuarioRepository.save(usuario));
    }

    @Override
    @Transactional
    public void desactivar(Long id) {
        Usuario usuario = findUsuario(id);
        usuario.setActivo(false);
        usuarioRepository.save(usuario);
    }

    private Usuario findUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con id " + id));
    }

    private Rol findRolActivo(Long id) {
        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rol no encontrado con id " + id));
        if (!rol.isActivo()) {
            throw new BadRequestException("El rol está inactivo");
        }
        return rol;
    }

    private void validarUsernameUnico(String username, Long idExcluido) {
        boolean repetido = usuarioRepository.findByUsernameIgnoreCase(username)
                .map(Usuario::getId)
                .filter(id -> !id.equals(idExcluido))
                .isPresent();
        if (repetido) {
            throw new DuplicateResourceException("Ya existe un usuario con el username '" + username + "'");
        }
    }

    private UsuarioResponse toResponse(Usuario usuario) {
        Rol rol = usuario.getRol();
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombreCompleto(),
                usuario.getUsername(),
                rol.getId(),
                rol.getNombre(),
                usuario.isActivo(),
                usuario.getCreatedAt(),
                usuario.getUpdatedAt()
        );
    }
}
