package com.aisa.almacenapi.asistente.dto;

public record ChatResponse(
        String respuesta,
        AccionAsistente accion,
        Object datos,
        boolean respaldo
) {
}
