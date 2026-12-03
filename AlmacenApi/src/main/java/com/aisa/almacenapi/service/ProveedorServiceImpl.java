package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.ProveedorRequest;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.dto.response.ProveedorResponse;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.exception.DuplicateResourceException;
import com.aisa.almacenapi.exception.ResourceNotFoundException;
import com.aisa.almacenapi.repository.ProveedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ProveedorServiceImpl implements ProveedorService {

    private final ProveedorRepository proveedorRepository;

    @Override
    public PageResponse<ProveedorResponse> listar(boolean soloActivos, Pageable pageable) {
        Page<Proveedor> page = soloActivos
                ? proveedorRepository.findByActivoTrue(pageable)
                : proveedorRepository.findAll(pageable);
        return PageResponse.of(page, this::toResponse);
    }

    @Override
    public ProveedorResponse obtener(Long id) {
        return toResponse(findProveedor(id));
    }

    @Override
    @Transactional
    public ProveedorResponse crear(ProveedorRequest request) {
        String ruc = request.getRuc().trim();
        validarRucUnico(ruc, null);

        Proveedor proveedor = proveedorRepository.save(Proveedor.builder()
                .ruc(ruc)
                .razonSocial(request.getRazonSocial())
                .direccion(request.getDireccion())
                .telefono(request.getTelefono())
                .email(request.getEmail())
                .contacto(request.getContacto())
                .activo(true)
                .build());
        return toResponse(proveedor);
    }

    @Override
    @Transactional
    public ProveedorResponse actualizar(Long id, ProveedorRequest request) {
        Proveedor proveedor = findProveedor(id);
        String ruc = request.getRuc().trim();
        validarRucUnico(ruc, id);

        proveedor.setRuc(ruc);
        proveedor.setRazonSocial(request.getRazonSocial());
        proveedor.setDireccion(request.getDireccion());
        proveedor.setTelefono(request.getTelefono());
        proveedor.setEmail(request.getEmail());
        proveedor.setContacto(request.getContacto());
        return toResponse(proveedorRepository.save(proveedor));
    }

    @Override
    @Transactional
    public ProveedorResponse activar(Long id) {
        Proveedor proveedor = findProveedor(id);
        if (proveedor.isActivo()) {
            throw new ConflictException("El proveedor ya está activo");
        }
        proveedor.setActivo(true);
        return toResponse(proveedorRepository.save(proveedor));
    }

    @Override
    @Transactional
    public void desactivar(Long id) {
        Proveedor proveedor = findProveedor(id);
        proveedor.setActivo(false);
        proveedorRepository.save(proveedor);
    }

    private Proveedor findProveedor(Long id) {
        return proveedorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Proveedor no encontrado con id " + id));
    }

    private void validarRucUnico(String ruc, Long idExcluido) {
        boolean repetido = proveedorRepository.findByRuc(ruc)
                .map(Proveedor::getId)
                .filter(id -> !id.equals(idExcluido))
                .isPresent();
        if (repetido) {
            throw new DuplicateResourceException("Ya existe un proveedor con el RUC '" + ruc + "'");
        }
    }

    private ProveedorResponse toResponse(Proveedor proveedor) {
        return new ProveedorResponse(
                proveedor.getId(),
                proveedor.getRuc(),
                proveedor.getRazonSocial(),
                proveedor.getDireccion(),
                proveedor.getTelefono(),
                proveedor.getEmail(),
                proveedor.getContacto(),
                proveedor.isActivo(),
                proveedor.getCreatedAt(),
                proveedor.getUpdatedAt()
        );
    }
}
