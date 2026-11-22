export interface RolResponse {
  id: number;
  nombre: string;
  descripcion: string | null;
  activo: boolean;
}

export interface UsuarioResponse {
  id: number;
  nombreCompleto: string;
  username: string;
  rolId: number;
  rol: string;
  activo: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface UsuarioRequest {
  nombreCompleto: string;
  username: string;
  password: string;
  rolId: number;
}

export interface UsuarioUpdateRequest {
  nombreCompleto: string;
  username: string;
  password?: string;
  rolId: number;
}
