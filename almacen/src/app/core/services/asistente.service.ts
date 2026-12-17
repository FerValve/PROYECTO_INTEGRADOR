import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ChatRequest, ChatResponse } from '../models/asistente.model';

@Injectable({ providedIn: 'root' })
export class AsistenteService {
  private readonly http = inject(HttpClient);

  enviar(mensaje: string): Observable<ChatResponse> {
    const body: ChatRequest = { mensaje };
    return this.http.post<ChatResponse>(`${environment.apiUrl}/chat`, body);
  }
}
