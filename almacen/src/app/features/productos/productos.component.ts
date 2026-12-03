import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { forkJoin } from 'rxjs';
import {
  CategoriaResponse,
  ProductoRequest,
  ProductoResponse,
  UnidadMedidaRequest,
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
export class ProductosComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(ProductoService);
  private readonly categoriaService = inject(CategoriaService);
  private readonly unidadService = inject(UnidadMedidaService);
  private readonly auth = inject(AuthService);
  private readonly apiError = inject(ApiErrorService);
  private ultimaCarga = 0;
  private busquedaTimer: ReturnType<typeof setTimeout> | null = null;

  readonly modo = signal<'lista' | 'formulario'>('lista');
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
  readonly activandoId = signal<number | null>(null);
  readonly editandoId = signal<number | null>(null);
  readonly stockActual = signal(0);
  readonly error = signal('');
  readonly exito = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});
  readonly mostrarUnidades = signal(false);
  readonly guardandoUnidad = signal(false);
  readonly eliminandoUnidadId = signal<number | null>(null);
  readonly errorUnidades = signal('');
  readonly fieldErrorsUnidad = signal<Record<string, string>>({});

  readonly puedeEditar = computed(() => this.auth.isAdmin());

  readonly form = this.fb.nonNullable.group({
    codigo: ['', [Validators.required, Validators.maxLength(50)]],
    descripcion: ['', [Validators.required, Validators.maxLength(255)]],
    categoriaId: this.fb.control<number | null>(null, Validators.required),
    unidadMedidaId: this.fb.control<number | null>(null, Validators.required),
    stockMinimo: this.fb.control<number | null>(null, [Validators.required, Validators.min(0)])
  });

  readonly unidadForm = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(50), Validators.pattern(/\S/)]]
  });

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  get fieldErrorUnidadList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrorsUnidad()).map(([campo, mensaje]) => ({ campo, mensaje }));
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

  ngOnDestroy(): void {
    this.cancelarBusquedaProgramada();
  }

  cargar(): void {
    this.cargando.set(true);
    const cargaId = ++this.ultimaCarga;
    this.service
      .listar({
        page: this.page(),
        size: this.size(),
        q: this.busqueda(),
        soloActivos: this.soloActivos()
      })
      .subscribe({
        next: (respuesta) => {
          if (cargaId !== this.ultimaCarga) {
            return;
          }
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
          if (cargaId !== this.ultimaCarga) {
            return;
          }
          this.error.set(this.apiError.message(error));
          this.cargando.set(false);
        }
      });
  }

  buscar(): void {
    this.cancelarBusquedaProgramada();
    this.page.set(0);
    this.cargar();
  }

  actualizarBusqueda(event: Event): void {
    this.busqueda.set((event.target as HTMLInputElement).value);
    this.page.set(0);
    this.programarCarga();
  }

  limpiarBusqueda(): void {
    this.busqueda.set('');
    this.buscar();
  }

  alternarSoloActivos(): void {
    this.soloActivos.update((valor) => !valor);
    this.buscar();
  }

  irAPagina(page: number): void {
    this.page.set(page);
    this.cargar();
  }

  abrirUnidades(): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.unidadForm.reset({ nombre: '' });
    this.unidadForm.markAsPristine();
    this.unidadForm.markAsUntouched();
    this.limpiarErroresUnidad();
    this.mostrarUnidades.set(true);
  }

  cerrarUnidades(): void {
    this.mostrarUnidades.set(false);
    this.limpiarErroresUnidad();
  }

  agregarUnidad(): void {
    if (!this.puedeEditar() || this.guardandoUnidad()) {
      return;
    }
    if (this.unidadForm.invalid) {
      this.unidadForm.markAllAsTouched();
      return;
    }

    const nombre = this.unidadForm.getRawValue().nombre.trim();
    if (!nombre) {
      this.unidadForm.controls.nombre.markAsTouched();
      return;
    }

    this.guardandoUnidad.set(true);
    this.limpiarErroresUnidad();
    const request: UnidadMedidaRequest = { nombre };
    this.unidadService.crear(request).subscribe({
      next: (unidad) => {
        this.guardandoUnidad.set(false);
        this.unidades.update((actuales) => [...actuales, unidad]);
        if (this.form.controls.unidadMedidaId.value === null) {
          this.form.controls.unidadMedidaId.setValue(unidad.id);
        }
        this.unidadForm.reset({ nombre: '' });
      },
      error: (error: HttpErrorResponse) => {
        this.guardandoUnidad.set(false);
        this.errorUnidades.set(this.apiError.message(error));
        this.fieldErrorsUnidad.set(this.apiError.fieldErrors(error));
      }
    });
  }

  eliminarUnidad(unidad: UnidadMedidaResponse): void {
    if (!this.puedeEditar() || this.eliminandoUnidadId() !== null) {
      return;
    }
    if (!window.confirm(`¿Eliminar la unidad de medida "${unidad.nombre}"?`)) {
      return;
    }

    this.eliminandoUnidadId.set(unidad.id);
    this.limpiarErroresUnidad();
    this.unidadService.eliminar(unidad.id).subscribe({
      next: () => {
        this.eliminandoUnidadId.set(null);
        const restantes = this.unidades().filter((item) => item.id !== unidad.id);
        this.unidades.set(restantes);
        if (this.form.controls.unidadMedidaId.value === unidad.id) {
          this.form.controls.unidadMedidaId.setValue(restantes[0]?.id ?? null);
        }
      },
      error: (error: HttpErrorResponse) => {
        this.eliminandoUnidadId.set(null);
        this.errorUnidades.set(this.apiError.message(error));
        this.fieldErrorsUnidad.set(this.apiError.fieldErrors(error));
      }
    });
  }

  unidadErrorCampo(campo: string): string {
    return this.fieldErrorsUnidad()[campo] ?? '';
  }

  abrirNuevo(): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.editandoId.set(null);
    this.stockActual.set(0);
    this.modo.set('formulario');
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
    this.modo.set('formulario');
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
    this.modo.set('lista');
    this.editandoId.set(null);
    this.stockActual.set(0);
    this.form.reset({
      codigo: '',
      descripcion: '',
      categoriaId: null,
      unidadMedidaId: null,
      stockMinimo: 0
    });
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
        this.modo.set('lista');
        this.editandoId.set(null);
        this.stockActual.set(0);
        this.form.reset({
          codigo: '',
          descripcion: '',
          categoriaId: null,
          unidadMedidaId: null,
          stockMinimo: 0
        });
        this.exito.set(id === null ? 'Producto guardado' : 'Producto actualizado');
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

  activar(producto: ProductoResponse): void {
    if (!this.puedeEditar() || producto.activo || this.activandoId() !== null) {
      return;
    }
    this.limpiarErrores();
    this.activandoId.set(producto.id);
    this.service.activar(producto.id).subscribe({
      next: () => {
        this.activandoId.set(null);
        this.exito.set(`Producto "${producto.codigo}" activado correctamente.`);
        this.cargar();
      },
      error: (error: HttpErrorResponse) => {
        this.activandoId.set(null);
        this.error.set(this.apiError.message(error));
      }
    });
  }

  private programarCarga(): void {
    this.cancelarBusquedaProgramada();
    this.busquedaTimer = setTimeout(() => {
      this.busquedaTimer = null;
      this.cargar();
    }, 300);
  }

  private cancelarBusquedaProgramada(): void {
    if (this.busquedaTimer !== null) {
      clearTimeout(this.busquedaTimer);
      this.busquedaTimer = null;
    }
  }

  private limpiarErrores(): void {
    this.error.set('');
    this.exito.set('');
    this.fieldErrors.set({});
  }

  private limpiarErroresUnidad(): void {
    this.errorUnidades.set('');
    this.fieldErrorsUnidad.set({});
  }
}
