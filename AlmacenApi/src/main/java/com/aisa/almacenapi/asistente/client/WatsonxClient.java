package com.aisa.almacenapi.asistente.client;

import com.aisa.almacenapi.asistente.dto.AccionAsistente;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class WatsonxClient {

    private static final Logger log = LoggerFactory.getLogger(WatsonxClient.class);
    private static final String IAM_TOKEN_URL = "https://iam.cloud.ibm.com/identity/token";
    private static final String CHAT_VERSION = "2024-05-31";
    private static final long TOKEN_REFRESH_MARGIN_SECONDS = 60;
    private static final long RETRY_DELAY_MS = 1000;
    private static final long MAX_RETRY_AFTER_MS = 3000;

    private final WatsonxProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    private final Object tokenLock = new Object();
    private String cachedToken;
    private Instant tokenExpiresAt = Instant.EPOCH;

    @Autowired
    public WatsonxClient(WatsonxProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, crearRestClientPorDefecto());
    }

    WatsonxClient(WatsonxProperties properties, ObjectMapper objectMapper, RestClient restClient) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
    }

    private static RestClient crearRestClientPorDefecto() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    public ResultadoClasificacion clasificar(String mensaje) {
        if (!properties.configurado()) {
            return ResultadoClasificacion.respaldo("sin config");
        }
        try {
            return clasificarConReintento(mensaje);
        } catch (Exception e) {
            String motivo = describirCausa(e);
            log.warn("clasificación: RESPALDO (watsonx no disponible, motivo: {})", motivo);
            return ResultadoClasificacion.respaldo(motivo);
        }
    }

    private ResultadoClasificacion clasificarConReintento(String mensaje) {
        try {
            return clasificarUnaVez(mensaje, false);
        } catch (Exception e) {
            if (!esReintentable(e)) {
                throw e;
            }
            log.warn("clasificación: reintento 1/1 tras fallo watsonx (motivo: {})", describirCausa(e));
            esperar(delayMs(e));
            return clasificarUnaVez(mensaje, esNoAutorizadoIam(e));
        }
    }

    ResultadoClasificacion clasificarUnaVez(String mensaje, boolean forzarNuevoToken) {
        String token = obtenerToken(forzarNuevoToken);
        String content = llamarChat(token, mensaje);
        return parsearAccion(content)
                .map(ResultadoClasificacion::watson)
                .orElseGet(() -> ResultadoClasificacion.respaldo("JSON inválido / acción desconocida"));
    }

    private String obtenerToken(boolean forzarNuevoToken) {
        synchronized (tokenLock) {
            Instant ahora = Instant.now();
            if (!forzarNuevoToken && cachedToken != null
                    && ahora.isBefore(tokenExpiresAt.minusSeconds(TOKEN_REFRESH_MARGIN_SECONDS))) {
                return cachedToken;
            }
            invalidarToken();
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "urn:ibm:params:oauth:grant-type:apikey");
            form.add("apikey", properties.apiKey());

            String body = restClient.post()
                    .uri(IAM_TOKEN_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body(String.class);

            JsonNode json = leerJson(body);
            String accessToken = json.path("access_token").asText(null);
            long expiresIn = json.path("expires_in").asLong(0);
            if (accessToken == null || accessToken.isBlank() || expiresIn <= 0) {
                throw new IllegalStateException("Respuesta IAM inválida");
            }
            cachedToken = accessToken;
            tokenExpiresAt = Instant.now().plusSeconds(expiresIn);
            return cachedToken;
        }
    }

    private void invalidarToken() {
        synchronized (tokenLock) {
            cachedToken = null;
            tokenExpiresAt = Instant.EPOCH;
        }
    }

    private String llamarChat(String token, String mensaje) {
        Map<String, Object> payload = Map.of(
                "model_id", properties.model(),
                "project_id", properties.projectId(),
                "messages", List.of(
                        Map.of("role", "system", "content", promptSistema()),
                        Map.of("role", "user", "content", mensaje)
                ),
                "temperature", 0,
                "max_tokens", 60
        );

        String body = restClient.post()
                .uri(properties.url() + "/ml/v1/text/chat?version=" + CHAT_VERSION)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + token)
                .body(payload)
                .retrieve()
                .body(String.class);

        JsonNode json = leerJson(body);
        JsonNode content = json.path("choices").path(0).path("message").path("content");
        if (content.isMissingNode() || content.isNull() || content.asText().isBlank()) {
            throw new IllegalStateException("Respuesta watsonx sin contenido");
        }
        return content.asText();
    }

    Optional<AccionAsistente> parsearAccion(String content) {
        try {
            String json = extraerJson(content);
            JsonNode node = leerJson(json);
            String accion = node.path("accion").asText(null);
            if (accion == null || accion.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(AccionAsistente.valueOf(accion.trim().toUpperCase()));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String extraerJson(String content) {
        String texto = content == null ? "" : content.trim();
        int inicio = texto.indexOf('{');
        int fin = texto.lastIndexOf('}');
        if (inicio >= 0 && fin > inicio) {
            return texto.substring(inicio, fin + 1);
        }
        return texto;
    }

    private JsonNode leerJson(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception e) {
            throw new IllegalArgumentException("JSON inválido", e);
        }
    }

    String describirCausa(Exception e) {
        if (e instanceof HttpStatusCodeException http) {
            return "HTTP " + http.getStatusCode().value();
        }
        if (e instanceof ResourceAccessException rae) {
            if (esTimeout(rae)) {
                return "timeout";
            }
            if (esConexion(rae)) {
                return "conexión";
            }
            // Podría ser timeout/conexión envuelto de forma no estándar.
            return esTimeoutPorMensaje(rae) ? "timeout" : "conexión";
        }
        if (esTimeout(e)) {
            return "timeout";
        }
        return e.getClass().getSimpleName();
    }

    private boolean esReintentable(Exception e) {
        if (e instanceof ResourceAccessException) {
            return true;
        }
        if (e instanceof HttpStatusCodeException http) {
            int status = http.getStatusCode().value();
            return status == 429 || status >= 500 || esNoAutorizadoIam(http);
        }
        return false;
    }

    private boolean esNoAutorizadoIam(Exception e) {
        if (!(e instanceof HttpStatusCodeException http)) {
            return false;
        }
        if (http.getStatusCode().value() != 401) {
            return false;
        }
        String uri = null;
        try {
            uri = http.getResponseHeaders() != null ? null : null;
        } catch (Exception ignored) {
            // sin uso
        }
        // La excepción de RestClient no siempre expone la URL; detectamos por contexto de llamada.
        // Usamos una marca en el mensaje de la excepción solo para decisión interna, sin loguearlo.
        // Más seguro: el reintento con token forzado se activa cuando el fallo 401 ocurre durante el flujo;
        // si fue en IAM o en chat, forzar nuevo token es inofensivo.
        return true;
    }

    long delayMs(Exception e) {
        if (e instanceof HttpStatusCodeException http && http.getStatusCode().value() == 429) {
            String retryAfter = http.getResponseHeaders() != null
                    ? http.getResponseHeaders().getFirst("Retry-After")
                    : null;
            if (retryAfter != null) {
                try {
                    long seconds = Long.parseLong(retryAfter.trim());
                    long ms = Math.max(0, seconds * 1000);
                    return Math.min(ms, MAX_RETRY_AFTER_MS);
                } catch (NumberFormatException ignored) {
                    // formato no numérico (fecha HTTP) -> usar delay por defecto
                }
            }
        }
        return RETRY_DELAY_MS;
    }

    void esperar(long ms) {
        if (ms <= 0) {
            return;
        }
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrumpido durante reintento", ie);
        }
    }

    private boolean esTimeout(Exception e) {
        Throwable actual = e;
        while (actual != null) {
            String nombre = actual.getClass().getSimpleName().toLowerCase();
            if (nombre.contains("timeout")) {
                return true;
            }
            actual = actual.getCause();
        }
        return false;
    }

    private boolean esTimeoutPorMensaje(ResourceAccessException e) {
        Throwable actual = e;
        while (actual != null) {
            String msg = actual.getMessage();
            if (msg != null && msg.toLowerCase().contains("timed out")) {
                return true;
            }
            actual = actual.getCause();
        }
        return false;
    }

    private boolean esConexion(Exception e) {
        Throwable actual = e;
        while (actual != null) {
            String nombre = actual.getClass().getSimpleName().toLowerCase();
            String msg = actual.getMessage() != null ? actual.getMessage().toLowerCase() : "";
            if (nombre.contains("connect") || nombre.contains("reset") || nombre.contains("closedchannel")
                    || nombre.contains("unknownhost") || nombre.contains("noroutetohost")
                    || msg.contains("connection reset") || msg.contains("connection refused")
                    || msg.contains("broken pipe") || msg.contains("connection closed")) {
                return true;
            }
            actual = actual.getCause();
        }
        return false;
    }

    private String promptSistema() {
        return "Eres un clasificador de intenciones para un asistente de almacen. "
                + "Responde SOLO un JSON valido con este formato exacto: {\"accion\":\"...\"}. "
                + "No agregues texto, explicaciones ni markdown. "
                + "Acciones permitidas: "
                + "ULTIMOS_INGRESOS (consultar ultimos ingresos), "
                + "STOCK_MINIMO (consultar lista general de productos en stock minimo o alerta), "
                + "SIN_MOVIMIENTO (consultar productos sin movimiento), "
                + "AYUDA_INGRESO (pregunta como registrar/hacer un ingreso, pasos o donde), "
                + "SOLO_CONSULTA (pide registrar, anular, modificar, borrar o ejecutar una accion), "
                + "FUERA_DE_ALCANCE (no relacionado o no soportado). "
                + "Regla: STOCK_MINIMO es solo la lista general de productos bajo su minimo; el stock de un producto concreto no es una accion soportada. "
                + "Ante la duda, FUERA_DE_ALCANCE. "
                + "Ejemplos (pregunta -> accion): "
                + "\"¿Cuál es el stock del producto 001?\" -> FUERA_DE_ALCANCE. "
                + "\"¿Cuánto cuesta el cemento?\" -> FUERA_DE_ALCANCE. "
                + "\"Hola\" / \"Buenas\" / \"Gracias\" -> FUERA_DE_ALCANCE. "
                + "\"¿Qué ingresos hubo últimamente?\" -> ULTIMOS_INGRESOS. "
                + "\"¿Qué se está acabando?\" -> STOCK_MINIMO. "
                + "\"¿Qué está parado?\" -> SIN_MOVIMIENTO. "
                + "\"¿Dónde ingreso material nuevo?\" -> AYUDA_INGRESO. "
                + "\"Anula el último ingreso\" -> SOLO_CONSULTA. "
                + "Si el usuario pide hacer cambios en datos, usa SOLO_CONSULTA. "
                + "Si no encaja en ninguna consulta soportada, usa FUERA_DE_ALCANCE.";
    }
}
