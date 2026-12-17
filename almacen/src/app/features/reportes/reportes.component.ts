import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { CategoriaResponse, ProductoResponse, ProveedorResponse } from '../../core/models/catalogo.model';
import { EstadoMovimiento, MotivoMovimiento, TipoMovimiento } from '../../core/models/inventario.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { CategoriaService } from '../../core/services/categoria.service';
import { ProductoService } from '../../core/services/producto.service';
import { ProveedorService } from '../../core/services/proveedor.service';
import {
  FiltrosReporte,
  FormatoReporte,
  ReporteService,
  TipoReporte
} from '../../core/services/reporte.service';
import { fechaHoyIso } from '../../shared/utils/fecha.util';

type OpcionReporte = 'EXISTENCIAS' | 'MOVIMIENTOS' | 'INGRESOS_PROVEEDOR' | 'SALIDAS_MOTIVO' | 'KARDEX';

interface DefinicionReporte {
  valor: OpcionReporte;
  etiqueta: string;
  descripcion: string;
}

@Component({
  selector: 'app-reportes',
  imports: [ReactiveFormsModule],
  templateUrl: './reportes.component.html',
  styleUrls: ['../../shared/styles/inventario-ui.css', './reportes.component.css']
})
export class ReportesComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(ReporteService);
  private readonly categoriaService = inject(CategoriaService);
  private readonly proveedorService = inject(ProveedorService);
  private readonly productoService = inject(ProductoService);
  private readonly apiError = inject(ApiErrorService);

  readonly hoy = fechaHoyIso();
  readonly categorias = signal<CategoriaResponse[]>([]);
  readonly proveedores = signal<ProveedorResponse[]>([]);
  readonly productos = signal<ProductoResponse[]>([]);
  readonly descargando = signal<FormatoReporte | null>(null);
  readonly error = signal('');
  readonly exito = signal('');

  readonly reportes: DefinicionReporte[] = [
    {
      valor: 'EXISTENCIAS',
      etiqueta: 'Existencias valorizadas',
      descripcion: 'Stock, costo promedio y valor de cada producto, con el total general del inventario.'
    },
    {
      valor: 'MOVIMIENTOS',
      etiqueta: 'Movimientos por fecha',
      descripcion: 'Ingresos, salidas y saldos iniciales del periodo, con su documento, estado y monto.'
    },
    {
      valor: 'INGRESOS_PROVEEDOR',
      etiqueta: 'Ingresos por proveedor',
      descripcion: 'Compras y devoluciones del periodo agrupadas por proveedor, con subtotales.'
    },
    {
      valor: 'SALIDAS_MOTIVO',
      etiqueta: 'Salidas por motivo',
      descripcion: 'Despachos a obra, consumo interno y mermas del periodo, con subtotales.'
    },
    {
      valor: 'KARDEX',
      etiqueta: 'Kardex de un producto',
      descripcion: 'Kardex valorizado con las columnas del Formato 13.1 de la SUNAT.'
    }
  ];

  readonly motivosSalida: { valor: MotivoMovimiento; etiqueta: string }[] = [
    { valor: 'DESPACHO_OBRA', etiqueta: 'Despacho a obra' },
    { valor: 'CONSUMO_INTERNO', etiqueta: 'Consumo interno' },
    { valor: 'MERMA', etiqueta: 'Merma' }
  ];

  readonly form = this.fb.group({
    reporte: this.fb.nonNullable.control<OpcionReporte>('EXISTENCIAS'),
    categoriaId: this.fb.control<number | null>(null),
    fechaDesde: this.fb.nonNullable.control(this.hoy.slice(0, 8) + '01'),
    fechaHasta: this.fb.nonNullable.control(this.hoy),
    tipo: this.fb.control<TipoMovimiento | null>(null),
    estado: this.fb.control<EstadoMovimiento | null>(null),
    proveedorId: this.fb.control<number | null>(null),
    motivo: this.fb.control<MotivoMovimiento | null>(null),
    productoId: this.fb.control<number | null>(null)
  });

  private readonly reporteActual = toSignal(this.form.controls.reporte.valueChanges, {
    initialValue: this.form.controls.reporte.value
  });

  readonly definicion = computed(
    () => this.reportes.find((reporte) => reporte.valor === this.reporteActual()) ?? this.reportes[0]
  );
  readonly usaFechas = computed(() => this.reporteActual() !== 'EXISTENCIAS');

  ngOnInit(): void {
    this.categoriaService.listar({ page: 0, size: 100 }).subscribe({
      next: (respuesta) => this.categorias.set(respuesta.content),
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
    this.proveedorService.listar({ page: 0, size: 100 }).subscribe({
      next: (respuesta) => this.proveedores.set(respuesta.content),
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
    this.productoService.listar({ page: 0, size: 100 }).subscribe({
      next: (respuesta) =>
        this.productos.set([...respuesta.content].sort((a, b) => a.codigo.localeCompare(b.codigo))),
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
    this.form.controls.reporte.valueChanges.subscribe(() => {
      this.error.set('');
      this.exito.set('');
    });
  }

  descargar(formato: FormatoReporte): void {
    const raw = this.form.getRawValue();
    this.error.set('');
    this.exito.set('');

    if (raw.reporte === 'KARDEX' && raw.productoId == null) {
      this.error.set('Selecciona un producto para exportar su kardex.');
      return;
    }
    if (this.usaFechas() && raw.fechaDesde && raw.fechaHasta && raw.fechaDesde > raw.fechaHasta) {
      this.error.set('La fecha desde no puede ser posterior a la fecha hasta.');
      return;
    }

    const [tipo, filtros] = this.solicitud(raw);
    this.descargando.set(formato);
    this.service.descargar(tipo, formato, filtros).subscribe({
      next: (nombre) => {
        this.exito.set(`Se descargó ${nombre}.`);
        this.descargando.set(null);
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(this.apiError.message(error));
        this.descargando.set(null);
      }
    });
  }

  private solicitud(raw: ReturnType<typeof this.form.getRawValue>): [TipoReporte, FiltrosReporte] {
    const periodo = { fechaDesde: raw.fechaDesde, fechaHasta: raw.fechaHasta };
    switch (raw.reporte) {
      case 'EXISTENCIAS':
        return ['existencias', { categoriaId: raw.categoriaId }];
      case 'MOVIMIENTOS':
        return ['movimientos', { ...periodo, tipo: raw.tipo, estado: raw.estado }];
      case 'INGRESOS_PROVEEDOR':
        return [
          'movimientos',
          { ...periodo, agrupacion: 'PROVEEDOR', proveedorId: raw.proveedorId, estado: raw.estado }
        ];
      case 'SALIDAS_MOTIVO':
        return [
          'movimientos',
          { ...periodo, agrupacion: 'MOTIVO', motivo: raw.motivo, estado: raw.estado }
        ];
      case 'KARDEX':
        return ['kardex', { ...periodo, productoId: raw.productoId }];
    }
  }
}
