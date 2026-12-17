import { EstadoMovimiento } from './inventario.model';

/** Una fila del kardex valorizado (Formato 13.1 de la SUNAT). */
export interface KardexLineaResponse {
  movimientoId: number | null;
  fecha: string;
  tipoDocumento: string;
  tipoDocumentoDescripcion: string;
  serie: string | null;
  numero: string | null;
  tipoOperacion: string;
  tipoOperacionDescripcion: string;
  detalle: string;
  estado: EstadoMovimiento | null;
  reversion: boolean;
  entradaCantidad: number | null;
  entradaCostoUnitario: number | null;
  entradaCostoTotal: number | null;
  salidaCantidad: number | null;
  salidaCostoUnitario: number | null;
  salidaCostoTotal: number | null;
  saldoCantidad: number;
  saldoCostoUnitario: number;
  saldoCostoTotal: number;
}

export interface KardexResponse {
  fechaDesde: string;
  fechaHasta: string;
  ruc: string;
  razonSocial: string;
  establecimiento: string;
  productoId: number;
  codigoExistencia: string;
  tipoExistencia: string;
  descripcion: string;
  unidadMedida: string;
  metodoValuacion: string;
  saldoAnterior: KardexLineaResponse | null;
  lineas: KardexLineaResponse[];
  totalEntradasCantidad: number;
  totalEntradasCosto: number;
  totalSalidasCantidad: number;
  totalSalidasCosto: number;
  saldoFinalCantidad: number;
  saldoFinalCostoUnitario: number;
  saldoFinalCostoTotal: number;
}

export interface KardexFiltros {
  productoId: number;
  fechaDesde?: string;
  fechaHasta?: string;
}
