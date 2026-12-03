package com.aisa.almacenapi.dto.request;

import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalidaRequest {

    @NotNull(message = "La fecha es obligatoria")
    private LocalDate fecha;

    @NotNull(message = "El motivo es obligatorio")
    private MotivoMovimiento motivo;

    @NotBlank(message = "El destino es obligatorio")
    @Size(max = 200, message = "El destino no puede superar los 200 caracteres")
    private String destino;

    @Size(max = 255, message = "La observación no puede superar los 255 caracteres")
    private String observacion;

    @NotEmpty(message = "Debe registrar al menos un producto")
    @Valid
    private List<SalidaDetalleRequest> detalles;
}
