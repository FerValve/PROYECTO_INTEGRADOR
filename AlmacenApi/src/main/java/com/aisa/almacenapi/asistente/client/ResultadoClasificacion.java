package com.aisa.almacenapi.asistente.client;

import com.aisa.almacenapi.asistente.dto.AccionAsistente;
import java.util.Optional;

public record ResultadoClasificacion(AccionAsistente accion, boolean desdeWatson, String motivoRespaldo) {

    public static ResultadoClasificacion watson(AccionAsistente accion) {
        return new ResultadoClasificacion(accion, true, null);
    }

    public static ResultadoClasificacion respaldo(String motivo) {
        return new ResultadoClasificacion(null, false, motivo);
    }

    public Optional<AccionAsistente> accionWatson() {
        return desdeWatson ? Optional.ofNullable(accion) : Optional.empty();
    }
}
