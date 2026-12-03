export type TipoMovimiento = 'SALDO_INICIAL' | 'INGRESO' | 'SALIDA';

export type EstadoMovimiento = 'REGISTRADO' | 'ANULADO';

export type MotivoMovimiento =
  | 'SALDO_INICIAL'
  | 'COMPRA'
  | 'DEVOLUCION'
  | 'DESPACHO_OBRA'
  | 'CONSUMO_INTERNO'
  | 'MERMA';

export type TipoDocumento = 'FACTURA' | 'GUIA_REMISION';

export interface SaldoInicialDetalleRequest {
  productoId: number;
  cantidad: number;
  costoUnitario: number;
}

export interface SaldoInicialRequest {
  fecha: string;
  observacion?: string | null;
  detalles: SaldoInicialDetalleRequest[];
}

export interface IngresoDetalleRequest {
  productoId: number;
  cantidad: number;
  costoUnitario: number;
}

export interface IngresoRequest {
  fecha: string;
  proveedorId: number;
  tipoDocumento: TipoDocumento;
  numeroDocumento: string;
  motivo: Extract<MotivoMovimiento, 'COMPRA' | 'DEVOLUCION'>;
  observacion?: string | null;
  detalles: IngresoDetalleRequest[];
}

export interface SalidaDetalleRequest {
  productoId: number;
  cantidad: number;
}

export interface SalidaRequest {
  fecha: string;
  motivo: Extract<MotivoMovimiento, 'DESPACHO_OBRA' | 'CONSUMO_INTERNO' | 'MERMA'>;
  destino: string;
  observacion?: string | null;
  detalles: SalidaDetalleRequest[];
}

export interface AnulacionRequest {
  motivo: string;
}

export interface MovimientoDetalleResponse {
  id: number;
  productoId: number | null;
  codigo: string | null;
  descripcion: string | null;
  unidadMedidaAbreviatura: string | null;
  cantidad: number;
  costoUnitario: number;
  subtotal: number;
  saldoCantidad: number;
  saldoCostoPromedio: number;
  saldoAnuladoCantidad: number | null;
  saldoAnuladoCostoPromedio: number | null;
}

export interface MovimientoResponse {
  id: number;
  tipo: TipoMovimiento;
  motivo: MotivoMovimiento;
  fecha: string;
  estado: EstadoMovimiento;
  proveedorId: number | null;
  proveedorRazonSocial: string | null;
  tipoDocumento: TipoDocumento | null;
  numeroDocumento: string | null;
  destino: string | null;
  observacion: string | null;
  usuarioId: number | null;
  usuarioNombre: string | null;
  createdAt: string | null;
  updatedAt: string | null;
  anuladoPorId: number | null;
  anuladoPorNombre: string | null;
  anuladoAt: string | null;
  motivoAnulacion: string | null;
  total: number;
  detalles: MovimientoDetalleResponse[];
}

export interface MovimientoResumenResponse {
  id: number;
  tipo: TipoMovimiento;
  motivo: MotivoMovimiento;
  fecha: string;
  estado: EstadoMovimiento;
  proveedorId: number | null;
  proveedorRazonSocial: string | null;
  tipoDocumento: TipoDocumento | null;
  numeroDocumento: string | null;
  destino: string | null;
  usuarioNombre: string | null;
  createdAt: string | null;
}

export type MovimientoFila = MovimientoResumenResponse & {
  anuladoPorNombre?: string | null;
  anuladoAt?: string | null;
  motivoAnulacion?: string | null;
};

export interface ExistenciaResponse {
  id: number;
  codigo: string;
  descripcion: string;
  categoriaId: number | null;
  categoriaCodigo: string | null;
  categoria: string | null;
  unidadMedidaId: number | null;
  unidad: string | null;
  stockActual: number;
  stockMinimo: number;
  costoPromedio: number;
  valorTotal: number;
  bajoMinimo: boolean;
  activo: boolean;
}

export interface MovimientoFiltros {
  page: number;
  size: number;
  tipo?: TipoMovimiento;
  estado?: EstadoMovimiento;
  fechaDesde?: string;
  fechaHasta?: string;
  productoId?: number;
}

export interface ExistenciaFiltros {
  page: number;
  size: number;
  categoriaId?: number;
  q?: string;
}
