package com.aisa.almacenapi.controller;

import com.aisa.almacenapi.dto.response.DashboardResponse;
import com.aisa.almacenapi.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HU-13: pantalla principal. El valor del inventario y los montos solo se envían al Administrador. */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private static final String ROL_ADMINISTRADOR = "ROLE_ADMINISTRADOR";

    private final DashboardService dashboardService;

    @GetMapping
    public DashboardResponse obtener(Authentication authentication) {
        boolean esAdministrador = authentication.getAuthorities().stream()
                .anyMatch(a -> ROL_ADMINISTRADOR.equals(a.getAuthority()));
        return dashboardService.obtener(esAdministrador);
    }
}
