import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, from, map, switchMap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';

export type TipoReporte = 'existencias' | 'movimientos' | 'kardex';
export type FormatoReporte = 'PDF' | 'EXCEL';
export type FiltrosReporte = Record<string, string | number | null | undefined>;

/** Descarga los reportes de la HU-12 (PDF o Excel) que genera el backend. */
@Injectable({ providedIn: 'root' })
export class ReporteService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/reportes`;

  /** Descarga el archivo en el navegador y devuelve su nombre. */
  descargar(tipo: TipoReporte, formato: FormatoReporte, filtros: FiltrosReporte = {}): Observable<string> {
    let params = new HttpParams().set('formato', formato);
    for (const [clave, valor] of Object.entries(filtros)) {
      if (valor !== null && valor !== undefined && valor !== '') {
        params = params.set(clave, String(valor));
      }
    }

    return this.http
      .get(`${this.baseUrl}/${tipo}`, { params, observe: 'response', responseType: 'blob' })
      .pipe(
        map((respuesta) => {
          const extension = formato === 'PDF' ? 'pdf' : 'xlsx';
          const nombre =
            this.nombreArchivo(respuesta.headers.get('Content-Disposition')) ?? `${tipo}.${extension}`;
          this.guardar(respuesta.body as Blob, nombre);
          return nombre;
        }),
        // Con responseType 'blob' el error del backend también llega como Blob: se convierte a JSON
        // para que ApiErrorService pueda mostrar el mensaje, por ejemplo "No hay datos para exportar...".
        catchError((error: HttpErrorResponse) =>
          from(this.errorLegible(error)).pipe(switchMap((legible) => throwError(() => legible)))
        )
      );
  }

  private guardar(archivo: Blob, nombre: string): void {
    const url = URL.createObjectURL(archivo);
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = nombre;
    document.body.appendChild(enlace);
    enlace.click();
    enlace.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  private nombreArchivo(contentDisposition: string | null): string | null {
    if (!contentDisposition) {
      return null;
    }
    const utf8 = /filename\*=UTF-8''([^;]+)/i.exec(contentDisposition);
    if (utf8) {
      return decodeURIComponent(utf8[1]);
    }
    const simple = /filename="?([^";]+)"?/i.exec(contentDisposition);
    return simple ? simple[1] : null;
  }

  private async errorLegible(error: HttpErrorResponse): Promise<HttpErrorResponse> {
    if (error.error instanceof Blob) {
      try {
        const cuerpo = JSON.parse(await error.error.text());
        return new HttpErrorResponse({
          error: cuerpo,
          headers: error.headers,
          status: error.status,
          statusText: error.statusText,
          url: error.url ?? undefined
        });
      } catch {
        return error;
      }
    }
    return error;
  }
}
