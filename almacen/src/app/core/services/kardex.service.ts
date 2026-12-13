import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { KardexFiltros, KardexResponse } from '../models/kardex.model';

@Injectable({ providedIn: 'root' })
export class KardexService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/kardex`;

  generar(filtros: KardexFiltros): Observable<KardexResponse> {
    let params = new HttpParams().set('productoId', filtros.productoId);
    if (filtros.fechaDesde) {
      params = params.set('fechaDesde', filtros.fechaDesde);
    }
    if (filtros.fechaHasta) {
      params = params.set('fechaHasta', filtros.fechaHasta);
    }
    return this.http.get<KardexResponse>(this.baseUrl, { params });
  }
}
