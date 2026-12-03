import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse } from '../models/catalogo.model';
import { ExistenciaFiltros, ExistenciaResponse } from '../models/inventario.model';

@Injectable({ providedIn: 'root' })
export class ExistenciaService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/existencias`;

  listar(filtros: ExistenciaFiltros): Observable<PageResponse<ExistenciaResponse>> {
    let params = new HttpParams().set('page', filtros.page).set('size', filtros.size);
    if (filtros.categoriaId != null) {
      params = params.set('categoriaId', filtros.categoriaId);
    }
    const q = filtros.q?.trim();
    if (q) {
      params = params.set('q', q);
    }
    return this.http.get<PageResponse<ExistenciaResponse>>(this.baseUrl, { params });
  }
}
