import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse, ProductoRequest, ProductoResponse } from '../models/catalogo.model';

@Injectable({ providedIn: 'root' })
export class ProductoService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/productos`;

  listar(opciones: {
    page: number;
    size: number;
    q?: string;
    soloActivos?: boolean;
  }): Observable<PageResponse<ProductoResponse>> {
    let params = new HttpParams().set('page', opciones.page).set('size', opciones.size);
    const q = opciones.q?.trim();
    if (q) {
      params = params.set('q', q);
    }
    if (opciones.soloActivos) {
      params = params.set('soloActivos', true);
    }
    return this.http.get<PageResponse<ProductoResponse>>(this.baseUrl, { params });
  }

  obtener(id: number): Observable<ProductoResponse> {
    return this.http.get<ProductoResponse>(`${this.baseUrl}/${id}`);
  }

  crear(request: ProductoRequest): Observable<ProductoResponse> {
    return this.http.post<ProductoResponse>(this.baseUrl, request);
  }

  actualizar(id: number, request: ProductoRequest): Observable<ProductoResponse> {
    return this.http.put<ProductoResponse>(`${this.baseUrl}/${id}`, request);
  }

  activar(id: number): Observable<ProductoResponse> {
    return this.http.patch<ProductoResponse>(`${this.baseUrl}/${id}/activar`, {});
  }

  desactivar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
