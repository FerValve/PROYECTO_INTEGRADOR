package com.aisa.almacenapi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AnulacionRequest {

    @NotBlank(message = "El motivo de anulación es obligatorio")
    @Size(max = 255, message = "El motivo de anulación no puede superar los 255 caracteres")
    private String motivo;
}
