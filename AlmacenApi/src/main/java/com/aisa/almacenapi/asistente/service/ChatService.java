package com.aisa.almacenapi.asistente.service;

import com.aisa.almacenapi.asistente.dto.ChatResponse;

public interface ChatService {
    ChatResponse procesar(String mensaje);
}
