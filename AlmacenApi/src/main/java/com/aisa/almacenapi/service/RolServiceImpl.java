package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.response.RolResponse;
import com.aisa.almacenapi.entity.Rol;
import com.aisa.almacenapi.repository.RolRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RolServiceImpl implements RolService {

    private final RolRepository rolRepository;

    @Override
    public List<RolResponse> listar() {
        return rolRepository.findAll().stream()
                .map(rol -> new RolResponse(rol.getId(), rol.getNombre(), rol.getDescripcion(), rol.isActivo()))
                .toList();
    }
}
