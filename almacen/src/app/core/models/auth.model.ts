export interface LoginRequest {
  username: string;
  password: string;
}

export interface AuthResponse {
  token: string;
  tipo: string;
  expiresIn: number;
  username: string;
  rol: string;
}

export interface CurrentUser {
  nombre: string;
  username: string;
  rol: string;
}
