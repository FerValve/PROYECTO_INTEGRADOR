package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.AnulacionRequest;
import com.aisa.almacenapi.dto.request.IngresoDetalleRequest;
import com.aisa.almacenapi.dto.request.IngresoRequest;
import com.aisa.almacenapi.dto.request.SalidaDetalleRequest;
import com.aisa.almacenapi.dto.request.SalidaRequest;
import com.aisa.almacenapi.dto.request.SaldoInicialDetalleRequest;
import com.aisa.almacenapi.dto.request.SaldoInicialRequest;
import com.aisa.almacenapi.dto.response.ExistenciaResponse;
import com.aisa.almacenapi.dto.response.MovimientoDetalleResponse;
import com.aisa.almacenapi.dto.response.MovimientoResponse;
import com.aisa.almacenapi.dto.response.MovimientoResumenResponse;
import com.aisa.almacenapi.dto.response.PageResponse;
import com.aisa.almacenapi.entity.Categoria;
import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.MovimientoDetalle;
import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.Proveedor;
import com.aisa.almacenapi.entity.UnidadMedida;
import com.aisa.almacenapi.entity.Usuario;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.MotivoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.exception.ConflictException;
import com.aisa.almacenapi.exception.ResourceNotFoundException;
import com.aisa.almacenapi.exception.ValidationException;
import com.aisa.almacenapi.repository.MovimientoRepository;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.repository.ProveedorRepository;
import com.aisa.almacenapi.repository.UsuarioRepository;
import com.aisa.almacenapi.util.SortWhitelist;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class InventarioServiceImpl implements InventarioService {

    private static final int ESCALA_CANTIDAD = 3;
    private static final int ESCALA_COSTO = 4;
    private static final BigDecimal CERO = BigDecimal.ZERO;
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Set<String> CAMPOS_ORDEN_MOVIMIENTOS =
            Set.of("id", "fecha", "tipo", "estado", "createdAt");
    private static final Set<String> CAMPOS_ORDEN_EXISTENCIAS =
            Set.of("codigo", "descripcion", "stockActual", "stockMinimo", "costoPromedio");

    private final ProductoRepository productoRepository;
    private final ProveedorRepository proveedorRepository;
    private final MovimientoRepository movimientoRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    @Transactional
    public MovimientoResponse registrarSaldoInicial(SaldoInicialRequest request) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (request.getFecha() == null) {
            errores.put("fecha", "La fecha es obligatoria");
        }
        validarDetallesSaldoInicial(request.getDetalles(), errores);
        lanzarSiHayErrores(errores);

        List<SaldoInicialDetalleRequest> detalles = request.getDetalles();
        Map<Long, Producto> productos = cargarProductosBloqueados(
                detalles.stream().map(SaldoInicialDetalleRequest::getProductoId).toList());

        for (SaldoInicialDetalleRequest detalle : detalles) {
            Producto producto = productos.get(detalle.getProductoId());
            if (movimientoRepository.existsByDetallesProductoId(producto.getId())) {
                throw new ConflictException("El producto '" + producto.getCodigo()
                        + "' ya tiene movimientos registrados");
            }
        }

        Usuario usuario = usuarioActual();
        Movimiento movimiento = Movimiento.builder()
                .tipo(TipoMovimiento.SALDO_INICIAL)
                .motivo(MotivoMovimiento.SALDO_INICIAL)
                .fecha(request.getFecha())
                .estado(EstadoMovimiento.REGISTRADO)
                .observacion(trimToNull(request.getObservacion()))
                .usuario(usuario)
                .build();

        for (SaldoInicialDetalleRequest detalle : detalles) {
            Producto producto = productos.get(detalle.getProductoId());
            BigDecimal cantidad = cantidad(detalle.getCantidad());
            BigDecimal costoUnitario = costo(detalle.getCostoUnitario());

            producto.setStockActual(cantidad);
            producto.setCostoPromedio(costoUnitario);

            movimiento.agregarDetalle(MovimientoDetalle.builder()
                    .producto(producto)
                    .cantidad(cantidad)
                    .costoUnitario(costoUnitario)
                    .subtotal(subtotal(cantidad, costoUnitario))
                    .saldoCantidad(cantidad)
                    .saldoCostoPromedio(costoUnitario)
                    .build());
        }

        productoRepository.saveAll(productos.values());
        return toResponse(movimientoRepository.save(movimiento));
    }

    @Override
    @Transactional
    public MovimientoResponse registrarIngreso(IngresoRequest request) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (request.getFecha() == null) {
            errores.put("fecha", "La fecha es obligatoria");
        }
        if (request.getProveedorId() == null) {
            errores.put("proveedorId", "El proveedor es obligatorio");
        }
        if (request.getTipoDocumento() == null) {
            errores.put("tipoDocumento", "El tipo de documento es obligatorio");
        }
        if (trimToNull(request.getNumeroDocumento()) == null) {
            errores.put("numeroDocumento", "El número de documento es obligatorio");
        }
        if (request.getMotivo() == null) {
            errores.put("motivo", "El motivo es obligatorio");
        } else if (request.getMotivo() != MotivoMovimiento.COMPRA
                && request.getMotivo() != MotivoMovimiento.DEVOLUCION) {
            errores.put("motivo", "El motivo debe ser COMPRA o DEVOLUCION");
        }
        validarDetallesIngreso(request.getDetalles(), errores);
        lanzarSiHayErrores(errores);

        Proveedor proveedor = proveedorRepository.findById(request.getProveedorId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Proveedor no encontrado con id " + request.getProveedorId()));
        if (!proveedor.isActivo()) {
            throw new ValidationException("Validación incorrecta",
                    Map.of("proveedorId", "El proveedor debe estar activo"));
        }

        List<IngresoDetalleRequest> detalles = request.getDetalles();
        Map<Long, Producto> productos = cargarProductosBloqueados(
                detalles.stream().map(IngresoDetalleRequest::getProductoId).toList());
        validarProductosActivosIngreso(detalles, productos);
        validarFechaNoAnterior(request.getFecha(), productos);

        Usuario usuario = usuarioActual();
        Movimiento movimiento = Movimiento.builder()
                .tipo(TipoMovimiento.INGRESO)
                .motivo(request.getMotivo())
                .fecha(request.getFecha())
                .estado(EstadoMovimiento.REGISTRADO)
                .proveedor(proveedor)
                .tipoDocumento(request.getTipoDocumento())
                .numeroDocumento(trimToNull(request.getNumeroDocumento()))
                .observacion(trimToNull(request.getObservacion()))
                .usuario(usuario)
                .build();

        for (IngresoDetalleRequest detalle : detalles) {
            Producto producto = productos.get(detalle.getProductoId());
            BigDecimal cantidad = cantidad(detalle.getCantidad());
            BigDecimal costoUnitario = costo(detalle.getCostoUnitario());
            BigDecimal stockAnterior = stockActual(producto);
            BigDecimal costoPromedioAnterior = costoPromedio(producto);
            BigDecimal nuevoStock = cantidad(stockAnterior.add(cantidad));
            BigDecimal nuevoCostoPromedio = promedioPonderado(
                    stockAnterior, costoPromedioAnterior, cantidad, costoUnitario);

            producto.setStockActual(nuevoStock);
            producto.setCostoPromedio(nuevoCostoPromedio);

            movimiento.agregarDetalle(MovimientoDetalle.builder()
                    .producto(producto)
                    .cantidad(cantidad)
                    .costoUnitario(costoUnitario)
                    .subtotal(subtotal(cantidad, costoUnitario))
                    .saldoCantidad(nuevoStock)
                    .saldoCostoPromedio(nuevoCostoPromedio)
                    .build());
        }

        productoRepository.saveAll(productos.values());
        return toResponse(movimientoRepository.save(movimiento));
    }

    @Override
    @Transactional
    public MovimientoResponse registrarSalida(SalidaRequest request) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (request.getFecha() == null) {
            errores.put("fecha", "La fecha es obligatoria");
        }
        if (request.getMotivo() == null) {
            errores.put("motivo", "El motivo es obligatorio");
        } else if (request.getMotivo() != MotivoMovimiento.DESPACHO_OBRA
                && request.getMotivo() != MotivoMovimiento.CONSUMO_INTERNO
                && request.getMotivo() != MotivoMovimiento.MERMA) {
            errores.put("motivo", "El motivo debe ser DESPACHO_OBRA, CONSUMO_INTERNO o MERMA");
        }
        if (trimToNull(request.getDestino()) == null) {
            errores.put("destino", "El destino es obligatorio");
        }
        validarDetallesSalida(request.getDetalles(), errores);
        lanzarSiHayErrores(errores);

        List<SalidaDetalleRequest> detalles = request.getDetalles();
        Map<Long, Producto> productos = cargarProductosBloqueados(
                detalles.stream().map(SalidaDetalleRequest::getProductoId).toList());
        validarFechaNoAnterior(request.getFecha(), productos);

        for (SalidaDetalleRequest detalle : detalles) {
            Producto producto = productos.get(detalle.getProductoId());
            BigDecimal cantidad = cantidad(detalle.getCantidad());
            BigDecimal stock = stockActual(producto);
            if (stock.compareTo(cantidad) < 0) {
                throw new ConflictException("Stock insuficiente para el producto '"
                        + producto.getCodigo() + " - " + producto.getDescripcion()
                        + "': disponible " + stock.toPlainString()
                        + ", solicitado " + cantidad.toPlainString());
            }
        }

        Usuario usuario = usuarioActual();
        Movimiento movimiento = Movimiento.builder()
                .tipo(TipoMovimiento.SALIDA)
                .motivo(request.getMotivo())
                .fecha(request.getFecha())
                .estado(EstadoMovimiento.REGISTRADO)
                .destino(trimToNull(request.getDestino()))
                .observacion(trimToNull(request.getObservacion()))
                .usuario(usuario)
                .build();

        for (SalidaDetalleRequest detalle : detalles) {
            Producto producto = productos.get(detalle.getProductoId());
            BigDecimal cantidad = cantidad(detalle.getCantidad());
            BigDecimal costoUnitario = costoPromedio(producto);
            BigDecimal nuevoStock = cantidad(stockActual(producto).subtract(cantidad));

            producto.setStockActual(nuevoStock);

            movimiento.agregarDetalle(MovimientoDetalle.builder()
                    .producto(producto)
                    .cantidad(cantidad)
                    .costoUnitario(costoUnitario)
                    .subtotal(subtotal(cantidad, costoUnitario))
                    .saldoCantidad(nuevoStock)
                    .saldoCostoPromedio(costoUnitario)
                    .build());
        }

        productoRepository.saveAll(productos.values());
        return toResponse(movimientoRepository.save(movimiento));
    }

    @Override
    @Transactional
    public MovimientoResponse anular(Long id, AnulacionRequest request) {
        if (request == null || trimToNull(request.getMotivo()) == null) {
            throw new ValidationException("Validación incorrecta",
                    Map.of("motivo", "El motivo de anulación es obligatorio"));
        }

        Movimiento movimiento = movimientoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movimiento no encontrado con id " + id));

        if (movimiento.getEstado() == EstadoMovimiento.ANULADO) {
            throw new ConflictException("El movimiento ya se encuentra anulado");
        }
        if (movimiento.getTipo() == TipoMovimiento.SALDO_INICIAL) {
            throw new ConflictException("No se puede anular un movimiento de saldo inicial");
        }
        if (movimiento.getDetalles().isEmpty()) {
            throw new ConflictException("El movimiento no tiene detalles para anular");
        }

        List<Long> idsProductos = movimiento.getDetalles().stream()
                .map(detalle -> detalle.getProducto().getId())
                .distinct()
                .sorted()
                .toList();
        Map<Long, Producto> productos = cargarProductosBloqueados(idsProductos);

        if (movimiento.getTipo() == TipoMovimiento.INGRESO) {
            for (MovimientoDetalle detalle : movimiento.getDetalles()) {
                Producto producto = productos.get(detalle.getProducto().getId());
                BigDecimal nuevoStock = stockActual(producto).subtract(cantidad(detalle.getCantidad()));
                if (nuevoStock.compareTo(CERO) < 0) {
                    throw new ConflictException("No se puede anular: el stock quedaría negativo para el producto '"
                            + producto.getCodigo() + "'");
                }
            }
        }

        for (MovimientoDetalle detalle : movimiento.getDetalles()) {
            Producto producto = productos.get(detalle.getProducto().getId());
            BigDecimal cantidad = cantidad(detalle.getCantidad());
            BigDecimal costoUnitario = costo(detalle.getCostoUnitario());
            BigDecimal stock = stockActual(producto);
            BigDecimal costoPromedio = costoPromedio(producto);
            BigDecimal nuevoStock;
            BigDecimal nuevoCostoPromedio;

            if (movimiento.getTipo() == TipoMovimiento.INGRESO) {
                nuevoStock = stock.subtract(cantidad);
                if (nuevoStock.compareTo(CERO) > 0) {
                    nuevoCostoPromedio = stock.multiply(costoPromedio)
                            .subtract(cantidad.multiply(costoUnitario))
                            .divide(nuevoStock, ESCALA_COSTO, RoundingMode.HALF_UP);
                } else {
                    nuevoCostoPromedio = costoPromedio;
                }
            } else {
                nuevoStock = stock.add(cantidad);
                nuevoCostoPromedio = stock.multiply(costoPromedio)
                        .add(cantidad.multiply(costoUnitario))
                        .divide(nuevoStock, ESCALA_COSTO, RoundingMode.HALF_UP);
            }

            producto.setStockActual(cantidad(nuevoStock));
            producto.setCostoPromedio(costo(nuevoCostoPromedio));
            detalle.setSaldoAnuladoCantidad(cantidad(nuevoStock));
            detalle.setSaldoAnuladoCostoPromedio(costo(nuevoCostoPromedio));
        }

        Usuario usuario = usuarioActual();
        movimiento.setEstado(EstadoMovimiento.ANULADO);
        movimiento.setAnuladoPor(usuario);
        movimiento.setAnuladoAt(LocalDateTime.now());
        movimiento.setMotivoAnulacion(trimToNull(request.getMotivo()));

        productoRepository.saveAll(productos.values());
        return toResponse(movimientoRepository.save(movimiento));
    }

    @Override
    public PageResponse<MovimientoResumenResponse> listarMovimientos(TipoMovimiento tipo,
                                                                     EstadoMovimiento estado,
                                                                     LocalDate fechaDesde,
                                                                     LocalDate fechaHasta,
                                                                     Long productoId,
                                                                     Pageable pageable) {
        SortWhitelist.validar(pageable, CAMPOS_ORDEN_MOVIMIENTOS);
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new ValidationException("Validación incorrecta",
                    Map.of("fechaDesde", "La fecha desde no puede ser posterior a la fecha hasta"));
        }
        Page<Movimiento> page = movimientoRepository.buscar(
                tipo, estado, fechaDesde, fechaHasta, productoId, pageable);
        return PageResponse.of(page, this::toResumen);
    }

    @Override
    public MovimientoResponse obtenerMovimiento(Long id) {
        return toResponse(movimientoRepository.findByIdConDetalle(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movimiento no encontrado con id " + id)));
    }

    @Override
    public PageResponse<ExistenciaResponse> listarExistencias(Long categoriaId, String q, Pageable pageable) {
        SortWhitelist.validar(pageable, CAMPOS_ORDEN_EXISTENCIAS);
        Page<Producto> page = productoRepository.buscarExistencias(
                categoriaId, trimToNull(q), pageable);
        return PageResponse.of(page, this::toExistencia);
    }

    private void validarDetallesSaldoInicial(List<SaldoInicialDetalleRequest> detalles,
                                             Map<String, String> errores) {
        if (detalles == null || detalles.isEmpty()) {
            errores.put("detalles", "Debe registrar al menos un producto");
            return;
        }
        Set<Long> productosVistos = new HashSet<>();
        for (int i = 0; i < detalles.size(); i++) {
            SaldoInicialDetalleRequest detalle = detalles.get(i);
            String prefijo = "detalles[" + i + "].";
            if (detalle == null) {
                errores.put("detalles[" + i + "]", "El detalle es obligatorio");
                continue;
            }
            if (detalle.getProductoId() == null) {
                errores.put(prefijo + "productoId", "El producto es obligatorio");
            } else if (!productosVistos.add(detalle.getProductoId())) {
                errores.put(prefijo + "productoId", "El producto no puede repetirse en el movimiento");
            }
            if (detalle.getCantidad() == null) {
                errores.put(prefijo + "cantidad", "La cantidad es obligatoria");
            } else if (detalle.getCantidad().compareTo(CERO) < 0) {
                errores.put(prefijo + "cantidad", "La cantidad no puede ser negativa");
            }
            if (detalle.getCostoUnitario() == null) {
                errores.put(prefijo + "costoUnitario", "El costo unitario es obligatorio");
            } else if (detalle.getCostoUnitario().compareTo(CERO) <= 0) {
                errores.put(prefijo + "costoUnitario", "El costo unitario debe ser mayor a 0");
            }
        }
    }

    private void validarDetallesIngreso(List<IngresoDetalleRequest> detalles,
                                        Map<String, String> errores) {
        if (detalles == null || detalles.isEmpty()) {
            errores.put("detalles", "Debe registrar al menos un producto");
            return;
        }
        Set<Long> productosVistos = new HashSet<>();
        for (int i = 0; i < detalles.size(); i++) {
            IngresoDetalleRequest detalle = detalles.get(i);
            String prefijo = "detalles[" + i + "].";
            if (detalle == null) {
                errores.put("detalles[" + i + "]", "El detalle es obligatorio");
                continue;
            }
            if (detalle.getProductoId() == null) {
                errores.put(prefijo + "productoId", "El producto es obligatorio");
            } else if (!productosVistos.add(detalle.getProductoId())) {
                errores.put(prefijo + "productoId", "El producto no puede repetirse en el movimiento");
            }
            if (detalle.getCantidad() == null) {
                errores.put(prefijo + "cantidad", "La cantidad es obligatoria");
            } else if (detalle.getCantidad().compareTo(CERO) <= 0) {
                errores.put(prefijo + "cantidad", "La cantidad debe ser mayor a 0");
            }
            if (detalle.getCostoUnitario() == null) {
                errores.put(prefijo + "costoUnitario", "El costo unitario es obligatorio");
            } else if (detalle.getCostoUnitario().compareTo(CERO) <= 0) {
                errores.put(prefijo + "costoUnitario", "El costo unitario debe ser mayor a 0");
            }
        }
    }

    private void validarDetallesSalida(List<SalidaDetalleRequest> detalles,
                                       Map<String, String> errores) {
        if (detalles == null || detalles.isEmpty()) {
            errores.put("detalles", "Debe registrar al menos un producto");
            return;
        }
        Set<Long> productosVistos = new HashSet<>();
        for (int i = 0; i < detalles.size(); i++) {
            SalidaDetalleRequest detalle = detalles.get(i);
            String prefijo = "detalles[" + i + "].";
            if (detalle == null) {
                errores.put("detalles[" + i + "]", "El detalle es obligatorio");
                continue;
            }
            if (detalle.getProductoId() == null) {
                errores.put(prefijo + "productoId", "El producto es obligatorio");
            } else if (!productosVistos.add(detalle.getProductoId())) {
                errores.put(prefijo + "productoId", "El producto no puede repetirse en el movimiento");
            }
            if (detalle.getCantidad() == null) {
                errores.put(prefijo + "cantidad", "La cantidad es obligatoria");
            } else if (detalle.getCantidad().compareTo(CERO) <= 0) {
                errores.put(prefijo + "cantidad", "La cantidad debe ser mayor a 0");
            }
        }
    }

    private void validarProductosActivosIngreso(List<IngresoDetalleRequest> detalles,
                                                Map<Long, Producto> productos) {
        for (int i = 0; i < detalles.size(); i++) {
            Producto producto = productos.get(detalles.get(i).getProductoId());
            if (!producto.isActivo()) {
                throw new ValidationException("Validación incorrecta",
                        Map.of("detalles[" + i + "].productoId",
                                "El producto '" + producto.getCodigo() + "' está inactivo"));
            }
        }
    }

    /**
     * Impide registrar un movimiento con fecha futura o anterior al último movimiento o anulación
     * de alguno de sus productos. Así el kardex muestra los saldos en orden cronológico.
     */
    private void validarFechaNoAnterior(LocalDate fecha, Map<Long, Producto> productos) {
        if (fecha.isAfter(LocalDate.now())) {
            throw new ValidationException("Validación incorrecta",
                    Map.of("fecha", "La fecha no puede ser posterior a hoy"));
        }
        for (Producto producto : productos.values()) {
            LocalDate ultimaFecha = movimientoRepository.findUltimaFechaMovimientoProducto(producto.getId());
            LocalDateTime ultimaAnulacion = movimientoRepository.findUltimaAnulacionProducto(producto.getId());
            if (ultimaAnulacion != null
                    && (ultimaFecha == null || ultimaAnulacion.toLocalDate().isAfter(ultimaFecha))) {
                ultimaFecha = ultimaAnulacion.toLocalDate();
            }
            if (ultimaFecha != null && fecha.isBefore(ultimaFecha)) {
                throw new ValidationException("Validación incorrecta",
                        Map.of("fecha", "La fecha no puede ser anterior al último movimiento del producto '"
                                + producto.getCodigo() + "' (" + ultimaFecha.format(FORMATO_FECHA) + ")"));
            }
        }
    }

    private void lanzarSiHayErrores(Map<String, String> errores) {
        if (!errores.isEmpty()) {
            throw new ValidationException("Validación incorrecta", errores);
        }
    }

    private Map<Long, Producto> cargarProductosBloqueados(List<Long> idsProductos) {
        List<Producto> bloqueados = productoRepository.findAllByIdForUpdate(
                new TreeSet<>(idsProductos));
        Map<Long, Producto> productos = new LinkedHashMap<>();
        for (Producto producto : bloqueados) {
            productos.put(producto.getId(), producto);
        }
        for (Long id : idsProductos) {
            if (!productos.containsKey(id)) {
                throw new ResourceNotFoundException("Producto no encontrado con id " + id);
            }
        }
        return productos;
    }

    private Usuario usuarioActual() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResourceNotFoundException("Usuario autenticado no encontrado");
        }
        return usuarioRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));
    }

    private MovimientoResumenResponse toResumen(Movimiento movimiento) {
        Proveedor proveedor = movimiento.getProveedor();
        Usuario usuario = movimiento.getUsuario();
        return new MovimientoResumenResponse(
                movimiento.getId(),
                movimiento.getTipo(),
                movimiento.getMotivo(),
                movimiento.getFecha(),
                movimiento.getEstado(),
                proveedor != null ? proveedor.getId() : null,
                proveedor != null ? proveedor.getRazonSocial() : null,
                movimiento.getTipoDocumento(),
                movimiento.getNumeroDocumento(),
                movimiento.getDestino(),
                usuario != null ? usuario.getNombreCompleto() : null,
                movimiento.getCreatedAt()
        );
    }

    private MovimientoResponse toResponse(Movimiento movimiento) {
        Proveedor proveedor = movimiento.getProveedor();
        Usuario usuario = movimiento.getUsuario();
        Usuario anuladoPor = movimiento.getAnuladoPor();
        List<MovimientoDetalleResponse> detalles = movimiento.getDetalles().stream()
                .map(this::toDetalle)
                .toList();
        BigDecimal total = detalles.stream()
                .map(MovimientoDetalleResponse::subtotal)
                .filter(Objects::nonNull)
                .reduce(CERO, BigDecimal::add)
                .setScale(ESCALA_COSTO, RoundingMode.HALF_UP);

        return new MovimientoResponse(
                movimiento.getId(),
                movimiento.getTipo(),
                movimiento.getMotivo(),
                movimiento.getFecha(),
                movimiento.getEstado(),
                proveedor != null ? proveedor.getId() : null,
                proveedor != null ? proveedor.getRazonSocial() : null,
                movimiento.getTipoDocumento(),
                movimiento.getNumeroDocumento(),
                movimiento.getDestino(),
                movimiento.getObservacion(),
                usuario != null ? usuario.getId() : null,
                usuario != null ? usuario.getNombreCompleto() : null,
                movimiento.getCreatedAt(),
                movimiento.getUpdatedAt(),
                anuladoPor != null ? anuladoPor.getId() : null,
                anuladoPor != null ? anuladoPor.getNombreCompleto() : null,
                movimiento.getAnuladoAt(),
                movimiento.getMotivoAnulacion(),
                total,
                detalles
        );
    }

    private MovimientoDetalleResponse toDetalle(MovimientoDetalle detalle) {
        Producto producto = detalle.getProducto();
        UnidadMedida unidadMedida = producto != null ? producto.getUnidadMedida() : null;
        String abreviaturaUnidad = unidadMedida != null
                ? (unidadMedida.getAbreviatura() != null && !unidadMedida.getAbreviatura().isBlank()
                        ? unidadMedida.getAbreviatura()
                        : unidadMedida.getNombre())
                : null;
        return new MovimientoDetalleResponse(
                detalle.getId(),
                producto != null ? producto.getId() : null,
                producto != null ? producto.getCodigo() : null,
                producto != null ? producto.getDescripcion() : null,
                abreviaturaUnidad,
                detalle.getCantidad(),
                detalle.getCostoUnitario(),
                detalle.getSubtotal(),
                detalle.getSaldoCantidad(),
                detalle.getSaldoCostoPromedio(),
                detalle.getSaldoAnuladoCantidad(),
                detalle.getSaldoAnuladoCostoPromedio()
        );
    }

    private ExistenciaResponse toExistencia(Producto producto) {
        Categoria categoria = producto.getCategoria();
        UnidadMedida unidadMedida = producto.getUnidadMedida();
        BigDecimal stock = cantidad(stockActual(producto));
        BigDecimal costoPromedio = costo(costoPromedio(producto));
        BigDecimal valorTotal = stock.multiply(costoPromedio)
                .setScale(ESCALA_COSTO, RoundingMode.HALF_UP);
        boolean bajoMinimo = producto.getStockMinimo() > 0
                && stock.compareTo(BigDecimal.valueOf(producto.getStockMinimo())) <= 0;

        return new ExistenciaResponse(
                producto.getId(),
                producto.getCodigo(),
                producto.getDescripcion(),
                categoria != null ? categoria.getId() : null,
                categoria != null ? categoria.getCodigo() : null,
                categoria != null ? categoria.getNombre() : null,
                unidadMedida != null ? unidadMedida.getId() : null,
                unidadMedida != null ? unidadMedida.getNombre() : null,
                stock,
                producto.getStockMinimo(),
                costoPromedio,
                valorTotal,
                bajoMinimo,
                producto.isActivo()
        );
    }

    private BigDecimal promedioPonderado(BigDecimal stock,
                                         BigDecimal costoPromedio,
                                         BigDecimal cantidad,
                                         BigDecimal costoUnitario) {
        BigDecimal nuevoStock = stock.add(cantidad);
        if (nuevoStock.compareTo(CERO) == 0) {
            return costoPromedio;
        }
        return stock.multiply(costoPromedio)
                .add(cantidad.multiply(costoUnitario))
                .divide(nuevoStock, ESCALA_COSTO, RoundingMode.HALF_UP);
    }

    private BigDecimal stockActual(Producto producto) {
        return producto.getStockActual() == null ? CERO : producto.getStockActual();
    }

    private BigDecimal costoPromedio(Producto producto) {
        return producto.getCostoPromedio() == null ? CERO : producto.getCostoPromedio();
    }

    private BigDecimal cantidad(BigDecimal valor) {
        return valor.setScale(ESCALA_CANTIDAD, RoundingMode.HALF_UP);
    }

    private BigDecimal costo(BigDecimal valor) {
        return valor.setScale(ESCALA_COSTO, RoundingMode.HALF_UP);
    }

    private BigDecimal subtotal(BigDecimal cantidad, BigDecimal costoUnitario) {
        return cantidad.multiply(costoUnitario).setScale(ESCALA_COSTO, RoundingMode.HALF_UP);
    }

    private String trimToNull(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
