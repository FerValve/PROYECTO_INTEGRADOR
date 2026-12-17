export type AccionAsistente =
  | 'ULTIMOS_INGRESOS'
  | 'STOCK_MINIMO'
  | 'SIN_MOVIMIENTO'
  | 'AYUDA_INGRESO'
  | 'SOLO_CONSULTA'
  | 'FUERA_DE_ALCANCE';

export interface ChatRequest {
  mensaje: string;
}

export interface ChatResponse {
  respuesta: string;
  accion: AccionAsistente;
  datos: unknown;
  respaldo: boolean;
}

export interface IngresoItem {
  fecha: string;
  producto: string;
  cantidad: number;
  proveedor: string | null;
  movimientoId: number;
  productoCodigo: string;
}

export interface AlertaStockItem {
  productoId: number;
  codigo: string;
  descripcion: string;
  unidad: string;
  stockActual: number;
  stockMinimo: number;
}

export interface SinMovimientoItem {
  id: number;
  codigo: string;
  descripcion: string;
  unidadMedida: string | null;
  stockActual: number;
}

export interface SinMovimientoData {
  dias: number;
  desde: string;
  productos: SinMovimientoItem[];
}
