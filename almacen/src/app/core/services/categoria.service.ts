import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CategoriaRequest, CategoriaResponse, PageResponse } from '../models/catalogo.model';

@Injectable({ providedIn: 'root' })
export class CategoriaService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/categorias`;

  listar(opciones: { page: number; size: number; soloActivas?: boolean }): Observable<PageResponse<CategoriaResponse>> {
    let params = new HttpParams().set('page', opciones.page).set('size', opciones.size);
    if (opciones.soloActivas) {
      params = params.set('soloActivas', true);
    }
    return this.http.get<PageResponse<CategoriaResponse>>(this.baseUrl, { params });
  }

  crear(request: CategoriaRequest): Observable<CategoriaResponse> {
    return this.http.post<CategoriaResponse>(this.baseUrl, request);
  }

  actualizar(id: number, request: CategoriaRequest): Observable<CategoriaResponse> {
    return this.http.put<CategoriaResponse>(`${this.baseUrl}/${id}`, request);
  }

  activar(id: number): Observable<CategoriaResponse> {
    return this.http.patch<CategoriaResponse>(`${this.baseUrl}/${id}/activar`, {});
  }

  desactivar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
