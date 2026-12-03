import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse, ProveedorRequest, ProveedorResponse } from '../models/catalogo.model';

@Injectable({ providedIn: 'root' })
export class ProveedorService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/proveedores`;

  listar(opciones: { page: number; size: number; soloActivos?: boolean }): Observable<PageResponse<ProveedorResponse>> {
    let params = new HttpParams().set('page', opciones.page).set('size', opciones.size);
    if (opciones.soloActivos) {
      params = params.set('soloActivos', true);
    }
    return this.http.get<PageResponse<ProveedorResponse>>(this.baseUrl, { params });
  }

  crear(request: ProveedorRequest): Observable<ProveedorResponse> {
    return this.http.post<ProveedorResponse>(this.baseUrl, request);
  }

  actualizar(id: number, request: ProveedorRequest): Observable<ProveedorResponse> {
    return this.http.put<ProveedorResponse>(`${this.baseUrl}/${id}`, request);
  }

  activar(id: number): Observable<ProveedorResponse> {
    return this.http.patch<ProveedorResponse>(`${this.baseUrl}/${id}/activar`, {});
  }

  desactivar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
