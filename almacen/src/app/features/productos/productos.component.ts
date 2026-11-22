import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { forkJoin } from 'rxjs';
import {
  CategoriaResponse,
  ProductoRequest,
  ProductoResponse,
  UnidadMedidaResponse
} from '../../core/models/catalogo.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { AuthService } from '../../core/services/auth.service';
import { CategoriaService } from '../../core/services/categoria.service';
import { ProductoService } from '../../core/services/producto.service';
import { UnidadMedidaService } from '../../core/services/unidad-medida.service';
import { PaginadorComponent } from '../../shared/paginador/paginador.component';

@Component({
  selector: 'app-productos',
  imports: [ReactiveFormsModule, PaginadorComponent],
  templateUrl: './productos.component.html',
  styleUrl: './productos.component.css'
})
export class ProductosComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(ProductoService);
  private readonly categoriaService = inject(CategoriaService);
  private readonly unidadService = inject(UnidadMedidaService);
  private readonly auth = inject(AuthService);
  private readonly apiError = inject(ApiErrorService);

  readonly productos = signal<ProductoResponse[]>([]);
  readonly categorias = signal<CategoriaResponse[]>([]);
  readonly unidades = signal<UnidadMedidaResponse[]>([]);
  readonly page = signal(0);
  readonly size = signal(10);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  readonly first = signal(true);
  readonly last = signal(true);
  readonly busqueda = signal('');
  readonly soloActivos = signal(false);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly mostrarFormulario = signal(false);
  readonly editandoId = signal<number | null>(null);
  readonly stockActual = signal(0);
  readonly error = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});

  readonly puedeEditar = computed(() => this.auth.isAdmin());

  readonly form = this.fb.nonNullable.group({
    codigo: ['', [Validators.required, Validators.maxLength(50)]],
    descripcion: ['', [Validators.required, Validators.maxLength(255)]],
    categoriaId: this.fb.control<number | null>(null, Validators.required),
    unidadMedidaId: this.fb.control<number | null>(null, Validators.required),
    stockMinimo: this.fb.control<number | null>(null, [Validators.required, Validators.min(0)])
  });

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  ngOnInit(): void {
    forkJoin({
      categorias: this.categoriaService.listar({ page: 0, size: 100, soloActivas: true }),
      unidades: this.unidadService.listar(true)
    }).subscribe({
      next: (data) => {
        this.categorias.set(data.categorias.content);
        this.unidades.set(data.unidades.content);
      },
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.service
      .listar({
        page: this.page(),
        size: this.size(),
        q: this.busqueda(),
        soloActivos: this.soloActivos()
      })
      .subscribe({
        next: (respuesta) => {
          this.productos.set(respuesta.content);
          this.page.set(respuesta.page);
          this.size.set(respuesta.size);
          this.totalElements.set(respuesta.totalElements);
          this.totalPages.set(respuesta.totalPages);
          this.first.set(respuesta.first);
          this.last.set(respuesta.last);
          this.cargando.set(false);
        },
        error: (error: HttpErrorResponse) => {
          this.error.set(this.apiError.message(error));
          this.cargando.set(false);
        }
      });
  }

  buscar(): void {
    this.page.set(0);
    this.cargar();
  }

  alternarSoloActivos(): void {
    this.soloActivos.update((valor) => !valor);
    this.buscar();
  }

  irAPagina(page: number): void {
    this.page.set(page);
    this.cargar();
  }

  abrirNuevo(): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.editandoId.set(null);
    this.stockActual.set(0);
    this.mostrarFormulario.set(true);
    this.form.reset({
      codigo: '',
      descripcion: '',
      categoriaId: this.categorias()[0]?.id ?? null,
      unidadMedidaId: this.unidades()[0]?.id ?? null,
      stockMinimo: 0
    });
    this.limpiarErrores();
  }

  editar(producto: ProductoResponse): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.editandoId.set(producto.id);
    this.stockActual.set(producto.stockActual);
    this.mostrarFormulario.set(true);
    this.form.reset({
      codigo: producto.codigo,
      descripcion: producto.descripcion,
      categoriaId: producto.categoriaId,
      unidadMedidaId: producto.unidadMedidaId,
      stockMinimo: producto.stockMinimo
    });
    this.limpiarErrores();
  }

  cancelar(): void {
    this.mostrarFormulario.set(false);
    this.limpiarErrores();
  }

  guardar(): void {
    if (!this.puedeEditar() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    if (raw.categoriaId === null || raw.unidadMedidaId === null || raw.stockMinimo === null) {
      return;
    }
    const request: ProductoRequest = {
      codigo: raw.codigo.trim(),
      descripcion: raw.descripcion.trim(),
      categoriaId: raw.categoriaId,
      unidadMedidaId: raw.unidadMedidaId,
      stockMinimo: raw.stockMinimo
    };
    this.guardando.set(true);
    this.limpiarErrores();

    const id = this.editandoId();
    const peticion = id === null ? this.service.crear(request) : this.service.actualizar(id, request);
    peticion.subscribe({
      next: () => {
        this.guardando.set(false);
        this.mostrarFormulario.set(false);
        this.cargar();
      },
      error: (error: HttpErrorResponse) => {
        this.guardando.set(false);
        this.error.set(this.apiError.message(error));
        this.fieldErrors.set(this.apiError.fieldErrors(error));
      }
    });
  }

  desactivar(producto: ProductoResponse): void {
    if (!this.puedeEditar() || !producto.activo) {
      return;
    }
    if (!window.confirm(`¿Desactivar el producto "${producto.codigo}"?`)) {
      return;
    }
    this.limpiarErrores();
    this.service.desactivar(producto.id).subscribe({
      next: () => this.cargar(),
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
  }

  private limpiarErrores(): void {
    this.error.set('');
    this.fieldErrors.set({});
  }
}
