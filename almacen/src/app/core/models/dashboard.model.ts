import {
  EstadoMovimiento,
  MotivoMovimiento,
  TipoDocumento,
  TipoMovimiento
} from './inventario.model';

export interface ResumenMovimientos {
  cantidad: number;
  monto: number;
}

export interface DashboardIndicadores {
  valorInventario: number;
  productosActivos: number;
  mesDesde: string;
  mesHasta: string;
  ingresosMes: ResumenMovimientos;
  salidasMes: ResumenMovimientos;
}

export interface AlertaStock {
  productoId: number;
  codigo: string;
  descripcion: string;
  unidad: string | null;
  stockActual: number;
  stockMinimo: number;
}

export interface MovimientoReciente {
  id: number;
  tipo: TipoMovimiento;
  motivo: MotivoMovimiento;
  fecha: string;
  estado: EstadoMovimiento;
  tipoDocumento: TipoDocumento | null;
  numeroDocumento: string | null;
  proveedorRazonSocial: string | null;
  destino: string | null;
}

/** HU-13. `indicadores` llega en null para el Almacenero. */
export interface DashboardResponse {
  indicadores: DashboardIndicadores | null;
  alertasStock: AlertaStock[];
  ultimosMovimientos: MovimientoReciente[];
}
