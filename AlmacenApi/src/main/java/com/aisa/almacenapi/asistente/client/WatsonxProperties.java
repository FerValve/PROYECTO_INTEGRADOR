package com.aisa.almacenapi.asistente.client;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "watsonx")
public record WatsonxProperties(
        String apiKey,
        String projectId,
        String url,
        String model
) {
    public boolean configurado() {
        return apiKey != null && !apiKey.isBlank()
                && projectId != null && !projectId.isBlank()
                && url != null && !url.isBlank()
                && model != null && !model.isBlank();
    }
}
