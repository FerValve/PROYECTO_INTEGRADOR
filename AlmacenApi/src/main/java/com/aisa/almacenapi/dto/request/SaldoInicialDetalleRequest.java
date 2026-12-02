package com.aisa.almacenapi.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SaldoInicialDetalleRequest {

    @NotNull(message = "El producto es obligatorio")
    private Long productoId;

    @NotNull(message = "La cantidad es obligatoria")
    @DecimalMin(value = "0.000", message = "La cantidad no puede ser negativa")
    @Digits(integer = 9, fraction = 3, message = "La cantidad debe tener como máximo 3 decimales")
    private BigDecimal cantidad;

    @NotNull(message = "El costo unitario es obligatorio")
    @DecimalMin(value = "0.0001", message = "El costo unitario debe ser mayor a 0")
    @Digits(integer = 8, fraction = 4, message = "El costo unitario debe tener como máximo 4 decimales")
    private BigDecimal costoUnitario;
}
