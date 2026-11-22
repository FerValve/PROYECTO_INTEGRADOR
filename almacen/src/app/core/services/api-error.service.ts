import { HttpErrorResponse } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { ApiErrorResponse } from '../models/api-error.model';

@Injectable({ providedIn: 'root' })
export class ApiErrorService {
  message(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con el servidor.';
    }
    const body = error.error as ApiErrorResponse | null;
    return body?.message ?? 'No se pudo completar la solicitud. Intenta nuevamente.';
  }

  fieldErrors(error: HttpErrorResponse): Record<string, string> {
    const body = error.error as ApiErrorResponse | null;
    return body?.fieldErrors ?? {};
  }
}
