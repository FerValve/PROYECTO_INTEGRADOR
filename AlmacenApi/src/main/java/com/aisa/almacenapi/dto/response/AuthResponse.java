package com.aisa.almacenapi.dto.response;

public record AuthResponse(
        String token,
        String tipo,
        long expiresIn,
        String username,
        String rol
) {
}
