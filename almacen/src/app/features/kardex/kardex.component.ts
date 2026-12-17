import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { ProductoResponse } from '../../core/models/catalogo.model';
import { KardexLineaResponse, KardexResponse } from '../../core/models/kardex.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { KardexService } from '../../core/services/kardex.service';
import { ProductoService } from '../../core/services/producto.service';
import { FormatoReporte, ReporteService } from '../../core/services/reporte.service';
import { FechaPipe } from '../../shared/pipes/fecha.pipe';
import { MonedaPipe } from '../../shared/pipes/moneda.pipe';
import { fechaHoyIso } from '../../shared/utils/fecha.util';

@Component({
  selector: 'app-kardex',
  imports: [DecimalPipe, ReactiveFormsModule, FechaPipe, MonedaPipe],
  templateUrl: './kardex.component.html',
  styleUrls: ['./kardex.component.css', '../../shared/styles/inventario-ui.css']
})
export class KardexComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(KardexService);
  private readonly productoService = inject(ProductoService);
  private readonly reporteService = inject(ReporteService);
  private readonly apiError = inject(ApiErrorService);
  private readonly route = inject(ActivatedRoute);
  private readonly tamanoCarga = 100;

  readonly productos = signal<ProductoResponse[]>([]);
  readonly kardex = signal<KardexResponse | null>(null);
  readonly cargando = signal(false);
  readonly exportando = signal<FormatoReporte | null>(null);
  readonly error = signal('');
  readonly hoy = fechaHoyIso();

  readonly filtrosForm = this.fb.group({
    productoId: this.fb.control<number | null>(null),
    fechaDesde: this.fb.nonNullable.control(this.hoy.slice(0, 8) + '01'),
    fechaHasta: this.fb.nonNullable.control(this.hoy)
  });

  ngOnInit(): void {
    this.cargarProductos(0, []);
  }

  generar(): void {
    const raw = this.filtrosForm.getRawValue();
    if (raw.productoId == null) {
      this.error.set('Selecciona un producto para generar el kardex.');
      return;
    }
    if (raw.fechaDesde && raw.fechaHasta && raw.fechaDesde > raw.fechaHasta) {
      this.error.set('La fecha desde no puede ser posterior a la fecha hasta.');
      return;
    }

    this.cargando.set(true);
    this.error.set('');
    this.service
      .generar({
        productoId: raw.productoId,
        fechaDesde: raw.fechaDesde || undefined,
        fechaHasta: raw.fechaHasta || undefined
      })
      .subscribe({
        next: (respuesta) => {
          this.kardex.set(respuesta);
          this.cargando.set(false);
        },
        error: (error: HttpErrorResponse) => {
          this.kardex.set(null);
          this.error.set(this.apiError.message(error));
          this.cargando.set(false);
        }
      });
  }

  imprimir(): void {
    window.print();
  }

  /** HU-12: descarga el kardex mostrado en PDF o Excel, con las columnas del Formato 13.1. */
  exportar(formato: FormatoReporte): void {
    const k = this.kardex();
    if (!k) {
      return;
    }
    this.exportando.set(formato);
    this.error.set('');
    this.reporteService
      .descargar('kardex', formato, {
        productoId: k.productoId,
        fechaDesde: k.fechaDesde,
        fechaHasta: k.fechaHasta
      })
      .subscribe({
        next: () => this.exportando.set(null),
        error: (error: HttpErrorResponse) => {
          this.error.set(this.apiError.message(error));
          this.exportando.set(null);
        }
      });
  }

  documento(linea: KardexLineaResponse): string {
    if (!linea.serie && !linea.numero) {
      return '—';
    }
    return [linea.serie, linea.numero].filter(Boolean).join('-');
  }

  /** Carga todos los productos (paginando) para el selector, ordenados por código. */
  private cargarProductos(page: number, acumulado: ProductoResponse[]): void {
    this.productoService.listar({ page, size: this.tamanoCarga }).subscribe({
      next: (respuesta) => {
        const todos = [...acumulado, ...respuesta.content];
        if (page + 1 < respuesta.totalPages) {
          this.cargarProductos(page + 1, todos);
          return;
        }
        todos.sort((a, b) => a.codigo.localeCompare(b.codigo));
        this.productos.set(todos);
        this.seleccionarDesdeUrl();
      },
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
  }

  /** Permite abrir /kardex?productoId=5 y generar el kardex directamente. */
  private seleccionarDesdeUrl(): void {
    const id = Number(this.route.snapshot.queryParamMap.get('productoId'));
    if (id && this.productos().some((producto) => producto.id === id)) {
      this.filtrosForm.controls.productoId.setValue(id);
      this.generar();
    }
  }
}
