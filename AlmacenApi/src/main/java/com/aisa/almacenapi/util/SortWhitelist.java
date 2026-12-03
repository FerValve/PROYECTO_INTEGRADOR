package com.aisa.almacenapi.util;

import com.aisa.almacenapi.exception.ValidationException;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class SortWhitelist {

    private SortWhitelist() {
    }

    public static void validar(Pageable pageable, Set<String> camposPermitidos) {
        for (Sort.Order orden : pageable.getSort()) {
            if (!camposPermitidos.contains(orden.getProperty())) {
                throw new ValidationException("Validación incorrecta",
                        Map.of("sort", "Campo de ordenamiento no permitido: " + orden.getProperty()));
            }
        }
    }
}
