package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.LoginRequest;
import com.aisa.almacenapi.dto.response.AuthResponse;
import com.aisa.almacenapi.entity.Usuario;
import com.aisa.almacenapi.repository.UsuarioRepository;
import com.aisa.almacenapi.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Override
    public AuthResponse login(LoginRequest request) {
        Usuario usuario = usuarioRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Credenciales incorrectas"));

        if (!passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            throw new BadCredentialsException("Credenciales incorrectas");
        }
        if (!usuario.isActivo()) {
            throw new DisabledException("Usuario inactivo");
        }

        String rol = usuario.getRol().getNombre();
        String token = jwtService.generateToken(usuario.getUsername(), rol);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), usuario.getUsername(), rol);
    }
}
