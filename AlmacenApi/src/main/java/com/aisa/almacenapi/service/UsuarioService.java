package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.UsuarioCreateRequest;
import com.aisa.almacenapi.dto.request.UsuarioUpdateRequest;
import com.aisa.almacenapi.dto.response.UsuarioResponse;
import java.util.List;

public interface UsuarioService {

    List<UsuarioResponse> listar();

    UsuarioResponse obtener(Long id);

    UsuarioResponse crear(UsuarioCreateRequest request);

    UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request);

    void desactivar(Long id);

    UsuarioResponse activar(Long id);
}
