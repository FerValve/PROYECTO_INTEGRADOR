import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse, UnidadMedidaResponse } from '../models/catalogo.model';

@Injectable({ providedIn: 'root' })
export class UnidadMedidaService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/unidades-medida`;

  listar(soloActivas = false): Observable<PageResponse<UnidadMedidaResponse>> {
    let params = new HttpParams().set('page', 0).set('size', 100);
    if (soloActivas) {
      params = params.set('soloActivas', true);
    }
    return this.http.get<PageResponse<UnidadMedidaResponse>>(this.baseUrl, { params });
  }
}
