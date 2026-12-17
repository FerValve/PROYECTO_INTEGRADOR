package com.aisa.almacenapi.asistente.controller;

import com.aisa.almacenapi.asistente.dto.ChatRequest;
import com.aisa.almacenapi.asistente.dto.ChatResponse;
import com.aisa.almacenapi.asistente.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return chatService.procesar(request.mensaje());
    }
}
