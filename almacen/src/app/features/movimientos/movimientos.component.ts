import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, forkJoin, of } from 'rxjs';
import { ProductoResponse } from '../../core/models/catalogo.model';
import {
  EstadoMovimiento,
  MotivoMovimiento,
  MovimientoFila,
  MovimientoResponse,
  TipoDocumento,
  TipoMovimiento
} from '../../core/models/inventario.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { AuthService } from '../../core/services/auth.service';
import { InventarioService } from '../../core/services/inventario.service';
import { ProductoService } from '../../core/services/producto.service';
import { FechaPipe } from '../../shared/pipes/fecha.pipe';
import { MonedaPipe } from '../../shared/pipes/moneda.pipe';
import { PaginadorComponent } from '../../shared/paginador/paginador.component';

@Component({
  selector: 'app-movimientos',
  imports: [DecimalPipe, ReactiveFormsModule, FechaPipe, MonedaPipe, PaginadorComponent],
  templateUrl: './movimientos.component.html',
  styleUrls: ['./movimientos.component.css', '../../shared/styles/inventario-ui.css']
})
export class MovimientosComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(InventarioService);
  private readonly productoService = inject(ProductoService);
  private readonly auth = inject(AuthService);
  private readonly apiError = inject(ApiErrorService);

  readonly movimientos = signal<MovimientoFila[]>([]);
  readonly productos = signal<ProductoResponse[]>([]);
  readonly page = signal(0);
  readonly size = signal(10);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  readonly first = signal(true);
  readonly last = signal(true);
  readonly cargando = signal(false);
  readonly error = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});
  readonly exito = signal('');

  readonly detalle = signal<MovimientoResponse | null>(null);
  readonly mostrarDetalle = signal(false);
  readonly cargandoDetalle = signal(false);
  readonly errorDetalle = signal('');
  readonly mostrarAnulacion = signal(false);
  readonly anulando = signal(false);
  readonly errorAnulacion = signal('');
  readonly fieldErrorsAnulacion = signal<Record<string, string>>({});

  readonly puedeAnular = computed(() => this.auth.isAdmin());
  readonly anulacionDisponible = computed(() => {
    const movimiento = this.detalle();
    return !!movimiento && movimiento.estado === 'REGISTRADO' && movimiento.tipo !== 'SALDO_INICIAL';
  });

  readonly filtrosForm = this.fb.nonNullable.group({
    tipo: this.fb.control<TipoMovimiento | ''>(''),
    estado: this.fb.control<EstadoMovimiento | ''>(''),
    fechaDesde: [''],
    fechaHasta: [''],
    productoId: this.fb.control<number | null>(null)
  });

  readonly anulacionForm = this.fb.nonNullable.group({
    motivo: ['', [Validators.required, Validators.maxLength(255)]]
  });

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  get fieldErrorAnulacionList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrorsAnulacion()).map(([campo, mensaje]) => ({
      campo,
      mensaje
    }));
  }

  ngOnInit(): void {
    this.productoService.listar({ page: 0, size: 100 }).subscribe({
      next: (respuesta) => this.productos.set(respuesta.content),
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set('');
    this.fieldErrors.set({});

    const raw = this.filtrosForm.getRawValue();
    this.service
      .listarMovimientos({
        page: this.page(),
        size: this.size(),
        tipo: raw.tipo || undefined,
        estado: raw.estado || undefined,
        fechaDesde: raw.fechaDesde || undefined,
        fechaHasta: raw.fechaHasta || undefined,
        productoId: raw.productoId ?? undefined
      })
      .subscribe({
        next: (respuesta) => {
          this.movimientos.set(respuesta.content);
          this.page.set(respuesta.page);
          this.size.set(respuesta.size);
          this.totalElements.set(respuesta.totalElements);
          this.totalPages.set(respuesta.totalPages);
          this.first.set(respuesta.first);
          this.last.set(respuesta.last);
          this.cargando.set(false);
          this.enriquecerAnulados(respuesta.content);
        },
        error: (error: HttpErrorResponse) => {
          this.error.set(this.apiError.message(error));
          this.fieldErrors.set(this.apiError.fieldErrors(error));
          this.cargando.set(false);
        }
      });
  }

  buscar(): void {
    this.page.set(0);
    this.cargar();
  }

  limpiarFiltros(): void {
    this.filtrosForm.reset({
      tipo: '',
      estado: '',
      fechaDesde: '',
      fechaHasta: '',
      productoId: null
    });
    this.buscar();
  }

  irAPagina(page: number): void {
    this.page.set(page);
    this.cargar();
  }

  verDetalle(id: number): void {
    this.mostrarDetalle.set(true);
    this.cargandoDetalle.set(true);
    this.detalle.set(null);
    this.errorDetalle.set('');

    this.service.obtenerMovimiento(id).subscribe({
      next: (detalle) => {
        this.detalle.set(detalle);
        this.cargandoDetalle.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.errorDetalle.set(this.apiError.message(error));
        this.cargandoDetalle.set(false);
      }
    });
  }

  cerrarDetalle(): void {
    if (this.anulando()) {
      return;
    }
    this.mostrarDetalle.set(false);
    this.mostrarAnulacion.set(false);
    this.detalle.set(null);
    this.errorDetalle.set('');
  }

  abrirAnulacion(): void {
    if (!this.puedeAnular() || !this.anulacionDisponible()) {
      return;
    }
    this.anulacionForm.reset({ motivo: '' });
    this.anulacionForm.markAsPristine();
    this.anulacionForm.markAsUntouched();
    this.errorAnulacion.set('');
    this.fieldErrorsAnulacion.set({});
    this.mostrarAnulacion.set(true);
  }

  cancelarAnulacion(): void {
    if (!this.anulando()) {
      this.mostrarAnulacion.set(false);
    }
  }

  confirmarAnulacion(): void {
    if (this.anulacionForm.invalid || this.anulando()) {
      this.anulacionForm.markAllAsTouched();
      return;
    }
    const movimiento = this.detalle();
    if (!movimiento) {
      return;
    }

    this.anulando.set(true);
    this.errorAnulacion.set('');
    this.fieldErrorsAnulacion.set({});

    this.service
      .anularMovimiento(movimiento.id, { motivo: this.anulacionForm.getRawValue().motivo.trim() })
      .subscribe({
        next: (actualizado) => {
          this.anulando.set(false);
          this.mostrarAnulacion.set(false);
          this.detalle.set(actualizado);
          this.exito.set(`Movimiento N.° ${actualizado.id} anulado correctamente.`);
          this.cargar();
        },
        error: (error: HttpErrorResponse) => {
          this.anulando.set(false);
          this.errorAnulacion.set(this.apiError.message(error));
          this.fieldErrorsAnulacion.set(this.apiError.fieldErrors(error));
        }
      });
  }

  errorAnulacionCampo(campo: string): string {
    return this.fieldErrorsAnulacion()[campo] ?? '';
  }

  tipoLabel(tipo: TipoMovimiento): string {
    const etiquetas: Record<TipoMovimiento, string> = {
      SALDO_INICIAL: 'Saldo inicial',
      INGRESO: 'Ingreso',
      SALIDA: 'Salida'
    };
    return etiquetas[tipo];
  }

  motivoLabel(motivo: MotivoMovimiento): string {
    const etiquetas: Record<MotivoMovimiento, string> = {
      SALDO_INICIAL: 'Saldo inicial',
      COMPRA: 'Compra',
      DEVOLUCION: 'Devolución',
      DESPACHO_OBRA: 'Despacho a obra',
      CONSUMO_INTERNO: 'Consumo interno',
      MERMA: 'Merma'
    };
    return etiquetas[motivo];
  }

  documentoLabel(tipo: TipoDocumento | null): string {
    if (!tipo) {
      return '—';
    }
    return tipo === 'FACTURA' ? 'Factura' : 'Guía de remisión';
  }

  esSaldoInicial(movimiento: MovimientoResponse): boolean {
    return movimiento.tipo === 'SALDO_INICIAL';
  }

  private enriquecerAnulados(filas: MovimientoFila[]): void {
    const anulados = filas.filter((fila) => fila.estado === 'ANULADO');
    if (anulados.length === 0) {
      return;
    }

    forkJoin(
      anulados.map((fila) =>
        this.service.obtenerMovimiento(fila.id).pipe(catchError(() => of(null)))
      )
    ).subscribe({
      next: (detalles) => {
        const porId = new Map<number, MovimientoResponse>();
        for (const detalle of detalles) {
          if (detalle) {
            porId.set(detalle.id, detalle);
          }
        }
        this.movimientos.update((actuales) =>
          actuales.map((fila) => {
            const detalle = porId.get(fila.id);
            if (!detalle) {
              return fila;
            }
            return {
              ...fila,
              anuladoPorNombre: detalle.anuladoPorNombre,
              anuladoAt: detalle.anuladoAt,
              motivoAnulacion: detalle.motivoAnulacion
            };
          })
        );
      },
      error: () => {
        // Si falla la carga complementaria, la fila conserva su estado visual de anulada.
      }
    });
  }
}
