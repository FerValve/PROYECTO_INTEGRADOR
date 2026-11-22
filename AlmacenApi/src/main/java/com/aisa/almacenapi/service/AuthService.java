package com.aisa.almacenapi.service;

import com.aisa.almacenapi.dto.request.LoginRequest;
import com.aisa.almacenapi.dto.response.AuthResponse;

public interface AuthService {

    AuthResponse login(LoginRequest request);
}
