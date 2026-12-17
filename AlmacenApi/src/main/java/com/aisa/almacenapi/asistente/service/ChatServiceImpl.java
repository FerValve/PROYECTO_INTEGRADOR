package com.aisa.almacenapi.asistente.service;

import com.aisa.almacenapi.asistente.client.ResultadoClasificacion;
import com.aisa.almacenapi.asistente.client.WatsonxClient;
import com.aisa.almacenapi.asistente.dto.AccionAsistente;
import com.aisa.almacenapi.asistente.dto.ChatResponse;
import com.aisa.almacenapi.dto.response.DashboardResponse;
import com.aisa.almacenapi.entity.Movimiento;
import com.aisa.almacenapi.entity.MovimientoDetalle;
import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.enums.EstadoMovimiento;
import com.aisa.almacenapi.entity.enums.TipoMovimiento;
import com.aisa.almacenapi.repository.MovimientoRepository;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.service.DashboardService;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatServiceImpl implements ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatServiceImpl.class);

    private final WatsonxClient watsonxClient;
    private final MovimientoRepository movimientoRepository;
    private final ProductoRepository productoRepository;
    private final DashboardService dashboardService;

    @Value("${app.asistente.dias-sin-movimiento:30}")
    private int diasSinMovimiento;

    @Override
    public ChatResponse procesar(String mensaje) {
        if (esSaludo(normalizar(mensaje))) {
            return saludo();
        }
        AccionResuelta resuelta = clasificarConRespaldo(mensaje);
        return ejecutar(resuelta.accion(), resuelta.respaldo());
    }

    private AccionResuelta clasificarConRespaldo(String mensaje) {
        try {
            ResultadoClasificacion resultado = watsonxClient.clasificar(mensaje);
            if (resultado.desdeWatson() && resultado.accionWatson().isPresent()) {
                log.info("clasificación: WATSON");
                return new AccionResuelta(resultado.accionWatson().get(), false);
            }
            String motivo = resultado.motivoRespaldo() != null ? resultado.motivoRespaldo() : "sin resultado";
            log.info("clasificación: RESPALDO (motivo: {})", motivo);
            return new AccionResuelta(clasificarPorPalabrasClave(mensaje), true);
        } catch (Exception e) {
            log.info("clasificación: RESPALDO (motivo: error / timeout)");
            return new AccionResuelta(clasificarPorPalabrasClave(mensaje), true);
        }
    }

    private record AccionResuelta(AccionAsistente accion, boolean respaldo) {}

    AccionAsistente clasificarPorPalabrasClave(String mensaje) {
        String texto = normalizar(mensaje);
        if (texto.isBlank()) {
            return AccionAsistente.FUERA_DE_ALCANCE;
        }

        boolean mencionaIngreso = contieneAlguno(texto, "ingreso", "ingresos", "ingresar");
        boolean preguntaAyuda = contieneAlguno(texto, "como", "paso", "pasos", "donde", "ayuda");
        if (preguntaAyuda && mencionaIngreso) {
            return AccionAsistente.AYUDA_INGRESO;
        }

        if (contieneAlguno(texto,
                "registra", "registrar", "anula", "anular", "modifica", "modificar",
                "borra", "borrar", "elimina", "eliminar", "crea", "crear",
                "actualiza", "actualizar", "carga", "cargar", "guarda", "guardar")) {
            return AccionAsistente.SOLO_CONSULTA;
        }

        boolean contextoUltimosIngresos = contieneAlguno(texto,
                "ultimamente", "recientes", "hubo", "llegaron", "ultimos", "ultimo", "recien");
        if ((mencionaIngreso && contextoUltimosIngresos)
                || contieneAlguno(texto,
                        "ultimo ingreso", "ultimos ingreso", "ultimos ingresos", "ingresos recientes", "ingreso reciente",
                        "ultimas entradas", "ultima entrada", "recien llegado", "llego", "ingresaron")) {
            return AccionAsistente.ULTIMOS_INGRESOS;
        }
        if (contieneAlguno(texto,
                "stock minimo", "bajo minimo", "alerta de stock", "alertas de stock", "minimo",
                "acabando", "acaba", "agotando", "agotado", "reponer", "reposicion",
                "poco stock", "stock bajo", "faltante")) {
            return AccionAsistente.STOCK_MINIMO;
        }
        if (contieneAlguno(texto,
                "sin movimiento", "sin movimientos", "no se mueven", "sin rotacion",
                "parado", "sin uso", "no se ha usado", "no se han usado", "inactivo", "no se mueve")) {
            return AccionAsistente.SIN_MOVIMIENTO;
        }
        if (preguntaAyuda) {
            return AccionAsistente.AYUDA_INGRESO;
        }
        return AccionAsistente.FUERA_DE_ALCANCE;
    }

    private ChatResponse ejecutar(AccionAsistente accion, boolean respaldo) {
        return switch (accion) {
            case ULTIMOS_INGRESOS -> ultimosIngresos(respaldo);
            case STOCK_MINIMO -> stockMinimo(respaldo);
            case SIN_MOVIMIENTO -> sinMovimiento(respaldo);
            case AYUDA_INGRESO -> ayudaIngreso(respaldo);
            case SOLO_CONSULTA -> soloConsulta(respaldo);
            case FUERA_DE_ALCANCE -> fueraDeAlcance(respaldo);
        };
    }

    private ChatResponse ultimosIngresos(boolean respaldo) {
        List<Movimiento> movimientos = movimientoRepository
                .findTop5ByTipoAndEstadoOrderByIdDesc(TipoMovimiento.INGRESO, EstadoMovimiento.REGISTRADO);
        List<IngresoItem> datos = new ArrayList<>();
        for (Movimiento movimiento : movimientos) {
            String proveedor = movimiento.getProveedor() != null ? movimiento.getProveedor().getRazonSocial() : null;
            for (MovimientoDetalle detalle : movimiento.getDetalles()) {
                datos.add(new IngresoItem(
                        movimiento.getFecha(),
                        detalle.getProducto().getDescripcion(),
                        detalle.getCantidad(),
                        proveedor,
                        movimiento.getId(),
                        detalle.getProducto().getCodigo()
                ));
            }
        }
        int totalIngresos = movimientos.size();
        String respuesta;
        if (totalIngresos == 0) {
            respuesta = "No hay ingresos registrados.";
        } else if (totalIngresos == 1) {
            respuesta = "Este es el último ingreso registrado:";
        } else {
            respuesta = "Estos son los últimos " + totalIngresos + " ingresos registrados (del más reciente al más antiguo):";
        }
        return new ChatResponse(respuesta, AccionAsistente.ULTIMOS_INGRESOS, datos, respaldo);
    }

    private ChatResponse stockMinimo(boolean respaldo) {
        // Reutiliza exactamente la misma consulta/criterio del dashboard (HU-13).
        DashboardResponse dashboard = dashboardService.obtener(false);
        List<DashboardResponse.AlertaStock> datos = dashboard.alertasStock();
        String respuesta = datos.isEmpty()
                ? "No hay productos en stock mínimo."
                : "Estos son los productos en stock mínimo (misma alerta del dashboard):";
        return new ChatResponse(respuesta, AccionAsistente.STOCK_MINIMO, datos, respaldo);
    }

    private ChatResponse sinMovimiento(boolean respaldo) {
        int dias = Math.max(1, diasSinMovimiento);
        LocalDate desde = LocalDate.now().minusDays(dias);
        List<Producto> productos = productoRepository.findActivosSinMovimientoDesde(desde);
        List<ProductoSinMovimientoItem> datos = productos.stream()
                .map(p -> new ProductoSinMovimientoItem(
                        p.getId(),
                        p.getCodigo(),
                        p.getDescripcion(),
                        p.getUnidadMedida() != null ? p.getUnidadMedida().getNombre() : null,
                        p.getStockActual()
                ))
                .toList();
        String respuesta = datos.isEmpty()
                ? "No hay productos activos sin movimiento en los últimos " + dias + " días."
                : "Productos activos sin ingresos ni salidas (no anulados) en los últimos " + dias + " días:";
        return new ChatResponse(respuesta, AccionAsistente.SIN_MOVIMIENTO,
                new SinMovimientoData(dias, desde, datos), respaldo);
    }

    private ChatResponse ayudaIngreso(boolean respaldo) {
        String respuesta = "Para registrar un ingreso en AISA:\n"
                + "1. Ingresa al menú \"Ingresos\".\n"
                + "2. Selecciona la Fecha.\n"
                + "3. Selecciona el Proveedor.\n"
                + "4. Elige el Tipo de documento y escribe el Número de documento.\n"
                + "5. Selecciona el Motivo (por ejemplo, Compra o Devolución).\n"
                + "6. (Opcional) Escribe una Observación.\n"
                + "7. En \"Productos\", pulsa \"+ Agregar producto\" y elige el producto, la cantidad y el costo unitario.\n"
                + "8. Revisa el total y pulsa \"Registrar ingreso\" para guardar.\n"
                + "Nota: solo puedo consultar datos; no puedo registrar el ingreso por ti.";
        return new ChatResponse(respuesta, AccionAsistente.AYUDA_INGRESO, null, respaldo);
    }

    private ChatResponse soloConsulta(boolean respaldo) {
        String respuesta = "Solo puedo consultar datos del almacén. No puedo registrar, anular, modificar ni borrar información.";
        return new ChatResponse(respuesta, AccionAsistente.SOLO_CONSULTA, null, respaldo);
    }

    private ChatResponse fueraDeAlcance(boolean respaldo) {
        String respuesta = "No puedo responder esa solicitud. Puedo ayudarte con consultas como: "
                + "últimos ingresos, productos en stock mínimo, productos sin movimiento en los últimos "
                + Math.max(1, diasSinMovimiento) + " días, o cómo registrar un ingreso.";
        return new ChatResponse(respuesta, AccionAsistente.FUERA_DE_ALCANCE, null, respaldo);
    }

    private ChatResponse saludo() {
        String respuesta = "¡Hola! Soy AISA Intelligence. Puedo ayudarte con estas consultas:\n"
                + "- Últimos ingresos\n"
                + "- Productos en stock mínimo\n"
                + "- Productos sin movimiento en los últimos " + Math.max(1, diasSinMovimiento) + " días\n"
                + "- Cómo registrar un ingreso\n"
                + "Escríbeme tu consulta.";
        return new ChatResponse(respuesta, AccionAsistente.FUERA_DE_ALCANCE, null, false);
    }

    private static boolean esSaludo(String textoNormalizado) {
        if (textoNormalizado == null || textoNormalizado.isBlank()) {
            return false;
        }
        boolean tieneSaludo = contieneAlguno(textoNormalizado,
                "hola", "buenas", "buenos dias", "buenas tardes", "buenas noches", "gracias");
        if (!tieneSaludo) {
            return false;
        }
        // Si además trae intención de consulta/acción, no lo tratamos como saludo puro.
        boolean tieneIntencionDominio = contieneAlguno(textoNormalizado,
                "ingreso", "ingresos", "ingresar", "stock", "producto", "productos", "movimiento", "movimientos",
                "registr", "anul", "borr", "elimin", "modific", "crea", "actualiz", "carg", "guard",
                "reporte", "kardex", "proveedor", "existencia", "inventario", "parado", "rotacion",
                "acabando", "agot", "reponer", "faltante");
        return !tieneIntencionDominio;
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String normalizado = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return normalizado.toLowerCase(Locale.ROOT).trim();
    }

    private static boolean contieneAlguno(String texto, String... palabras) {
        for (String palabra : palabras) {
            if (texto.contains(palabra)) {
                return true;
            }
        }
        return false;
    }

    public record IngresoItem(
            LocalDate fecha,
            String producto,
            BigDecimal cantidad,
            String proveedor,
            Long movimientoId,
            String productoCodigo
    ) {}

    public record ProductoSinMovimientoItem(
            Long id,
            String codigo,
            String descripcion,
            String unidadMedida,
            BigDecimal stockActual
    ) {}

    public record SinMovimientoData(
            int dias,
            LocalDate desde,
            List<ProductoSinMovimientoItem> productos
    ) {}
}

