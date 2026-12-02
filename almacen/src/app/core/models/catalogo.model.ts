export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface CategoriaRequest {
  codigo?: string;
  nombre: string;
  descripcion?: string | null;
}

export interface CategoriaResponse {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string | null;
  activo: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface UnidadMedidaRequest {
  nombre: string;
}

export interface UnidadMedidaResponse {
  id: number;
  nombre: string;
  abreviatura: string | null;
  activo: boolean;
}

export interface ProductoRequest {
  codigo: string;
  descripcion: string;
  categoriaId: number;
  unidadMedidaId: number;
  stockMinimo: number;
}

export interface ProductoResponse {
  id: number;
  codigo: string;
  descripcion: string;
  categoriaId: number;
  categoriaCodigo: string | null;
  categoriaNombre: string;
  unidadMedidaId: number;
  unidadMedidaNombre: string;
  unidadMedidaAbreviatura: string | null;
  stockMinimo: number;
  stockActual: number;
  costoPromedio: number;
  activo: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface ProveedorRequest {
  ruc: string;
  razonSocial: string;
  direccion?: string | null;
  telefono?: string | null;
  email?: string | null;
  contacto?: string | null;
}

export interface ProveedorResponse {
  id: number;
  ruc: string;
  razonSocial: string;
  direccion: string | null;
  telefono: string | null;
  email: string | null;
  contacto: string | null;
  activo: boolean;
  createdAt?: string;
  updatedAt?: string;
}
