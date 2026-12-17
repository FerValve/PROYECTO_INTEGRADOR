import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, ViewChild, inject, signal } from '@angular/core';
import { AsistenteService } from '../../core/services/asistente.service';
import {
  AlertaStockItem,
  ChatResponse,
  IngresoItem,
  SinMovimientoData
} from '../../core/models/asistente.model';

interface ChatMessage {
  autor: 'usuario' | 'asistente';
  texto: string;
  accion?: ChatResponse['accion'];
  datos?: unknown;
  respaldo?: boolean;
}

@Component({
  selector: 'app-chat-asistente',
  imports: [CommonModule],
  templateUrl: './chat-asistente.component.html',
  styleUrl: './chat-asistente.component.css'
})
export class ChatAsistenteComponent {
  private readonly asistenteService = inject(AsistenteService);

  @ViewChild('mensajesContenedor') mensajesContenedor?: ElementRef<HTMLDivElement>;

  readonly abierto = signal(false);
  readonly cargando = signal(false);
  readonly mensaje = signal('');
  readonly mensajes = signal<ChatMessage[]>([
    {
      autor: 'asistente',
      texto: 'Hola, soy AISA Intelligence. Puedo ayudarte a consultar información del almacén.'
    }
  ]);

  readonly sugerencias = [
    'Últimos ingresos',
    'Productos en stock mínimo',
    'Productos sin movimiento',
    '¿Cómo registro un ingreso?'
  ];

  readonly maxCaracteres = 300;

  get contador(): string {
    return `${this.mensaje().length}/${this.maxCaracteres}`;
  }

  toggle(): void {
    this.abierto.update((v) => !v);
    if (this.abierto()) {
      setTimeout(() => this.scrollAlFinal(), 0);
    }
  }

  cerrar(): void {
    this.abierto.set(false);
  }

  onInput(event: Event): void {
    const value = (event.target as HTMLTextAreaElement).value;
    this.mensaje.set(value.slice(0, this.maxCaracteres));
  }

  onKeydown(event: KeyboardEvent): void {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      this.enviar();
    }
  }

  usarSugerencia(texto: string): void {
    this.mensaje.set(texto);
    this.enviar();
  }

  enviar(): void {
    const texto = this.mensaje().trim();
    if (!texto || this.cargando()) {
      return;
    }
    if (texto.length > this.maxCaracteres) {
      this.agregarMensajeAsistente('Escribe un mensaje de hasta 300 caracteres.');
      return;
    }

    this.mensajes.update((lista) => [...lista, { autor: 'usuario', texto }]);
    this.mensaje.set('');
    this.cargando.set(true);
    this.scrollAlFinal();

    this.asistenteService.enviar(texto).subscribe({
      next: (response) => {
        this.mensajes.update((lista) => [
          ...lista,
          {
            autor: 'asistente',
            texto: response.respuesta,
            accion: response.accion,
            datos: response.datos,
            respaldo: response.respaldo
          }
        ]);
        this.cargando.set(false);
        this.scrollAlFinal();
      },
      error: (error: HttpErrorResponse) => {
        const textoError = this.mensajeError(error);
        if (textoError) {
          this.agregarMensajeAsistente(textoError);
        }
        this.cargando.set(false);
        this.scrollAlFinal();
      }
    });
  }

  private mensajeError(error: HttpErrorResponse): string | null {
    if (error.status === 400) {
      return 'Escribe un mensaje de hasta 300 caracteres.';
    }
    if (error.status === 401) {
      return null; // el interceptor redirige al login
    }
    return 'El asistente no está disponible, intenta de nuevo.';
  }

  private agregarMensajeAsistente(texto: string): void {
    this.mensajes.update((lista) => [...lista, { autor: 'asistente', texto }]);
  }

  private scrollAlFinal(): void {
    setTimeout(() => {
      const el = this.mensajesContenedor?.nativeElement;
      if (el) {
        el.scrollTop = el.scrollHeight;
      }
    }, 0);
  }

  esUltimosIngresos(msg: ChatMessage): boolean {
    return msg.autor === 'asistente' && msg.accion === 'ULTIMOS_INGRESOS' && Array.isArray(msg.datos);
  }

  esStockMinimo(msg: ChatMessage): boolean {
    return msg.autor === 'asistente' && msg.accion === 'STOCK_MINIMO' && Array.isArray(msg.datos);
  }

  esSinMovimiento(msg: ChatMessage): boolean {
    return msg.autor === 'asistente' && msg.accion === 'SIN_MOVIMIENTO' && !!msg.datos;
  }

  ingresos(msg: ChatMessage): IngresoItem[] {
    return (msg.datos as IngresoItem[]) ?? [];
  }

  alertas(msg: ChatMessage): AlertaStockItem[] {
    return (msg.datos as AlertaStockItem[]) ?? [];
  }

  sinMovimiento(msg: ChatMessage): SinMovimientoData | null {
    const data = msg.datos as SinMovimientoData;
    return data && Array.isArray(data.productos) ? data : null;
  }
}
