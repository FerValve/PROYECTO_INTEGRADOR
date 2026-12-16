package com.aisa.almacenapi.asistente.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.aisa.almacenapi.asistente.dto.AccionAsistente;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class WatsonxClientTest {

    private final WatsonxClient client = new WatsonxClient(
            new WatsonxProperties("", "", "https://example.com", "model"),
            new ObjectMapper());

    @Test
    void parseaJsonDentroDeBloqueCodigoYConTextoAlrededor() {
        assertThat(client.parsearAccion("```json\n{\"accion\":\"STOCK_MINIMO\"}\n```"))
                .contains(AccionAsistente.STOCK_MINIMO);

        assertThat(client.parsearAccion("Claro, aqui tienes: {\"accion\":\"ULTIMOS_INGRESOS\"} gracias"))
                .contains(AccionAsistente.ULTIMOS_INGRESOS);
    }
}
