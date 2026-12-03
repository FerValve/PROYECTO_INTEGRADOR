import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse } from '../models/catalogo.model';
import {
  AnulacionRequest,
  IngresoRequest,
  MovimientoFiltros,
  MovimientoResumenResponse,
  MovimientoResponse,
  SaldoInicialRequest,
  SalidaRequest
} from '../models/inventario.model';

@Injectable({ providedIn: 'root' })
export class InventarioService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/inventario`;

  registrarSaldoInicial(request: SaldoInicialRequest): Observable<MovimientoResponse> {
    return this.http.post<MovimientoResponse>(`${this.baseUrl}/saldo-inicial`, request);
  }

  registrarIngreso(request: IngresoRequest): Observable<MovimientoResponse> {
    return this.http.post<MovimientoResponse>(`${this.baseUrl}/ingresos`, request);
  }

  registrarSalida(request: SalidaRequest): Observable<MovimientoResponse> {
    return this.http.post<MovimientoResponse>(`${this.baseUrl}/salidas`, request);
  }

  listarMovimientos(filtros: MovimientoFiltros): Observable<PageResponse<MovimientoResumenResponse>> {
    let params = new HttpParams().set('page', filtros.page).set('size', filtros.size);
    if (filtros.tipo) {
      params = params.set('tipo', filtros.tipo);
    }
    if (filtros.estado) {
      params = params.set('estado', filtros.estado);
    }
    if (filtros.fechaDesde) {
      params = params.set('fechaDesde', filtros.fechaDesde);
    }
    if (filtros.fechaHasta) {
      params = params.set('fechaHasta', filtros.fechaHasta);
    }
    if (filtros.productoId != null) {
      params = params.set('productoId', filtros.productoId);
    }
    return this.http.get<PageResponse<MovimientoResumenResponse>>(`${this.baseUrl}/movimientos`, {
      params
    });
  }

  obtenerMovimiento(id: number): Observable<MovimientoResponse> {
    return this.http.get<MovimientoResponse>(`${this.baseUrl}/movimientos/${id}`);
  }

  anularMovimiento(id: number, request: AnulacionRequest): Observable<MovimientoResponse> {
    return this.http.post<MovimientoResponse>(`${this.baseUrl}/movimientos/${id}/anular`, request);
  }
}
