import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { CategoriaResponse } from '../../core/models/catalogo.model';
import { ExistenciaResponse } from '../../core/models/inventario.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { CategoriaService } from '../../core/services/categoria.service';
import { ExistenciaService } from '../../core/services/existencia.service';
import { MonedaPipe } from '../../shared/pipes/moneda.pipe';
import { PaginadorComponent } from '../../shared/paginador/paginador.component';

@Component({
  selector: 'app-existencias',
  imports: [DecimalPipe, ReactiveFormsModule, MonedaPipe, PaginadorComponent],
  templateUrl: './existencias.component.html',
  styleUrls: ['./existencias.component.css', '../../shared/styles/inventario-ui.css']
})
export class ExistenciasComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(ExistenciaService);
  private readonly categoriaService = inject(CategoriaService);
  private readonly apiError = inject(ApiErrorService);
  private readonly router = inject(Router);
  private readonly tamanoCargaCompleta = 100;

  private busquedaTimer: ReturnType<typeof setTimeout> | null = null;
  private ultimaCarga = 0;

  readonly existencias = signal<ExistenciaResponse[]>([]);
  readonly existenciasTodas = signal<ExistenciaResponse[]>([]);
  readonly categorias = signal<CategoriaResponse[]>([]);
  readonly page = signal(0);
  readonly size = signal(10);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  readonly first = signal(true);
  readonly last = signal(true);
  readonly soloActivos = signal(false);
  readonly cargando = signal(false);
  readonly error = signal('');

  readonly filtrosForm = this.fb.nonNullable.group({
    categoriaId: this.fb.control<number | null>(null),
    q: ['']
  });

  readonly existenciasFiltradas = computed(() => {
    if (!this.soloActivos()) {
      return this.existencias();
    }
    return this.existenciasTodas().filter((existencia) => existencia.activo);
  });

  readonly existenciasPagina = computed(() => {
    if (!this.soloActivos()) {
      return this.existencias();
    }
    const inicio = this.page() * this.size();
    return this.existenciasFiltradas().slice(inicio, inicio + this.size());
  });

  readonly totalElementsVisibles = computed(() =>
    this.soloActivos() ? this.existenciasFiltradas().length : this.totalElements()
  );

  readonly totalPagesVisibles = computed(() =>
    this.soloActivos() ? Math.ceil(this.existenciasFiltradas().length / this.size()) : this.totalPages()
  );

  readonly firstVisible = computed(() => (this.soloActivos() ? this.page() === 0 : this.first()));

  readonly lastVisible = computed(() =>
    this.soloActivos() ? this.page() >= this.totalPagesVisibles() - 1 : this.last()
  );

  ngOnInit(): void {
    this.categoriaService.listar({ page: 0, size: 100 }).subscribe({
      next: (respuesta) => this.categorias.set(respuesta.content),
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
    this.cargar();
  }

  ngOnDestroy(): void {
    this.cancelarBusquedaProgramada();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set('');
    const cargaId = ++this.ultimaCarga;

    if (this.soloActivos()) {
      this.cargarTodas(cargaId, 0, []);
      return;
    }

    this.existenciasTodas.set([]);
    const raw = this.filtrosForm.getRawValue();

    this.service
      .listar({
        page: this.page(),
        size: this.size(),
        categoriaId: raw.categoriaId ?? undefined,
        q: raw.q
      })
      .subscribe({
        next: (respuesta) => {
          if (cargaId !== this.ultimaCarga) {
            return;
          }
          this.existencias.set(respuesta.content);
          this.page.set(respuesta.page);
          this.size.set(respuesta.size);
          this.totalElements.set(respuesta.totalElements);
          this.totalPages.set(respuesta.totalPages);
          this.first.set(respuesta.first);
          this.last.set(respuesta.last);
          this.cargando.set(false);
        },
        error: (error: HttpErrorResponse) => {
          if (cargaId !== this.ultimaCarga) {
            return;
          }
          this.error.set(this.apiError.message(error));
          this.cargando.set(false);
        }
      });
  }

  programarBusqueda(): void {
    this.page.set(0);
    this.cancelarBusquedaProgramada();
    this.busquedaTimer = setTimeout(() => {
      this.busquedaTimer = null;
      this.cargar();
    }, 300);
  }

  buscar(): void {
    this.cancelarBusquedaProgramada();
    this.page.set(0);
    this.cargar();
  }

  alternarSoloActivos(): void {
    this.soloActivos.update((valor) => !valor);
    this.buscar();
  }

  limpiarBusqueda(): void {
    this.filtrosForm.controls.q.setValue('');
    this.buscar();
  }

  irAPagina(page: number): void {
    this.page.set(page);
    if (this.soloActivos()) {
      return;
    }
    this.cargar();
  }

  irAIngreso(productoId: number): void {
    void this.router.navigate(['/ingresos'], { queryParams: { productoId } });
  }

  irASalida(productoId: number): void {
    void this.router.navigate(['/salidas'], { queryParams: { productoId } });
  }

  puedeRegistrarSalida(existencia: ExistenciaResponse): boolean {
    return existencia.activo && existencia.stockActual > 0;
  }

  private cargarTodas(cargaId: number, page: number, acumulado: ExistenciaResponse[]): void {
    const raw = this.filtrosForm.getRawValue();

    this.service
      .listar({
        page,
        size: this.tamanoCargaCompleta,
        categoriaId: raw.categoriaId ?? undefined,
        q: raw.q
      })
      .subscribe({
        next: (respuesta) => {
          if (cargaId !== this.ultimaCarga) {
            return;
          }

          const todos = [...acumulado, ...respuesta.content];
          if (page + 1 < respuesta.totalPages) {
            this.cargarTodas(cargaId, page + 1, todos);
            return;
          }

          this.existenciasTodas.set(todos);
          const totalPaginas = Math.ceil(todos.length / this.size());
          this.page.set(totalPaginas === 0 ? 0 : Math.min(this.page(), totalPaginas - 1));
          this.cargando.set(false);
        },
        error: (error: HttpErrorResponse) => {
          if (cargaId !== this.ultimaCarga) {
            return;
          }
          this.error.set(this.apiError.message(error));
          this.cargando.set(false);
        }
      });
  }

  private cancelarBusquedaProgramada(): void {
    if (this.busquedaTimer !== null) {
      clearTimeout(this.busquedaTimer);
      this.busquedaTimer = null;
    }
  }
}
