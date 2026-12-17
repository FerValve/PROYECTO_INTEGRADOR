package com.aisa.almacenapi.asistente.client;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.aisa.almacenapi.asistente.dto.AccionAsistente;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import tools.jackson.databind.ObjectMapper;

class WatsonxClientRetryTest {

    private final WatsonxProperties props = new WatsonxProperties("key", "project", "https://example.com", "model");
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void describirCausa_sinCuerpoNiEncabezados() {
        WatsonxClient client = new WatsonxClient(props, mapper) {
            @Override void esperar(long ms) { /* no-op */ }
        };

        assertThat(client.describirCausa(new ResourceAccessException("x", new SocketTimeoutException("Read timed out"))))
                .isEqualTo("timeout");
        assertThat(client.describirCausa(new ResourceAccessException("x", new ConnectException("Connection reset"))))
                .isEqualTo("conexión");
        assertThat(client.describirCausa(HttpServerErrorException.create(
                HttpStatus.INTERNAL_SERVER_ERROR, "err", HttpHeaders.EMPTY, "cuerpo-secreto".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8)))
                .isEqualTo("HTTP 500");
        assertThat(client.describirCausa(HttpClientErrorException.create(
                HttpStatus.TOO_MANY_REQUESTS, "err", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8)))
                .isEqualTo("HTTP 429");
        assertThat(client.describirCausa(HttpClientErrorException.create(
                HttpStatus.UNAUTHORIZED, "err", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8)))
                .isEqualTo("HTTP 401");
        assertThat(client.describirCausa(new IllegalStateException("boom"))).isEqualTo("IllegalStateException");
    }

    @Test
    void delayMs_respetaRetryAfterHasta3Segundos() {
        WatsonxClient client = new WatsonxClient(props, mapper) {
            @Override void esperar(long ms) { /* no-op */ }
        };

        HttpHeaders headers = new HttpHeaders();
        headers.add("Retry-After", "10");
        HttpClientErrorException ex429 = HttpClientErrorException.create(
                HttpStatus.TOO_MANY_REQUESTS, "err", headers, new byte[0], StandardCharsets.UTF_8);
        assertThat(client.delayMs(ex429)).isEqualTo(3000);

        HttpHeaders headers2 = new HttpHeaders();
        headers2.add("Retry-After", "2");
        HttpClientErrorException ex429b = HttpClientErrorException.create(
                HttpStatus.TOO_MANY_REQUESTS, "err", headers2, new byte[0], StandardCharsets.UTF_8);
        assertThat(client.delayMs(ex429b)).isEqualTo(2000);

        assertThat(client.delayMs(new ResourceAccessException("x", new SocketTimeoutException("t")))).isEqualTo(1000);
    }

    @Test
    void clasificar_reintentaUnaVezAnteTimeoutYLuegoUsaWatson() {
        AtomicInteger intentos = new AtomicInteger();
        AtomicInteger esperas = new AtomicInteger();

        WatsonxClient client = new WatsonxClient(props, mapper) {
            @Override
            void esperar(long ms) { esperas.incrementAndGet(); }

            @Override
            ResultadoClasificacion clasificarUnaVez(String mensaje, boolean forzarNuevoToken) {
                int n = intentos.incrementAndGet();
                if (n == 1) {
                    throw new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out"));
                }
                return ResultadoClasificacion.watson(AccionAsistente.ULTIMOS_INGRESOS);
            }
        };

        ResultadoClasificacion r = client.clasificar("últimos ingresos");

        assertThat(r.desdeWatson()).isTrue();
        assertThat(r.accion()).isEqualTo(AccionAsistente.ULTIMOS_INGRESOS);
        assertThat(intentos.get()).isEqualTo(2);
        assertThat(esperas.get()).isEqualTo(1);
    }

    @Test
    void clasificar_ante401InvalidaTokenYReintentaUnaVez() {
        AtomicInteger intentos = new AtomicInteger();
        AtomicInteger forzoToken = new AtomicInteger();

        WatsonxClient client = new WatsonxClient(props, mapper) {
            @Override
            void esperar(long ms) { /* no-op */ }

            @Override
            ResultadoClasificacion clasificarUnaVez(String mensaje, boolean forzarNuevoToken) {
                int n = intentos.incrementAndGet();
                if (forzarNuevoToken) {
                    forzoToken.incrementAndGet();
                }
                if (n == 1) {
                    throw HttpClientErrorException.create(
                            HttpStatus.UNAUTHORIZED, "Unauthorized", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8);
                }
                return ResultadoClasificacion.watson(AccionAsistente.STOCK_MINIMO);
            }
        };

        ResultadoClasificacion r = client.clasificar("stock");

        assertThat(r.desdeWatson()).isTrue();
        assertThat(r.accion()).isEqualTo(AccionAsistente.STOCK_MINIMO);
        assertThat(intentos.get()).isEqualTo(2);
        assertThat(forzoToken.get()).isEqualTo(1); // el reintento forzó token nuevo
    }

    @Test
    void clasificar_siFallaDosVecesDevuelveRespaldoConMotivoYLogueaCausa() {
        AtomicInteger intentos = new AtomicInteger();
        Logger logger = (Logger) LoggerFactory.getLogger(WatsonxClient.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            WatsonxClient client = new WatsonxClient(props, mapper) {
                @Override
                void esperar(long ms) { /* no-op */ }

                @Override
                ResultadoClasificacion clasificarUnaVez(String mensaje, boolean forzarNuevoToken) {
                    intentos.incrementAndGet();
                    throw new ResourceAccessException("reset", new java.net.SocketException("Connection reset"));
                }
            };

            ResultadoClasificacion r = client.clasificar("hola");

            assertThat(r.desdeWatson()).isFalse();
            assertThat(r.motivoRespaldo()).isEqualTo("conexión");
            assertThat(intentos.get()).isEqualTo(2);
            assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                    .anyMatch(m -> m.contains("motivo: conexión"))
                    .noneMatch(m -> m.contains("cuerpo-secreto") || m.contains("Authorization"));
        } finally {
            logger.detachAppender(appender);
        }
    }
}
