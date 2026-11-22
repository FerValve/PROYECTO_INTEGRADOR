import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { CategoriaRequest, CategoriaResponse } from '../../core/models/catalogo.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { AuthService } from '../../core/services/auth.service';
import { CategoriaService } from '../../core/services/categoria.service';
import { PaginadorComponent } from '../../shared/paginador/paginador.component';

@Component({
  selector: 'app-categorias',
  imports: [ReactiveFormsModule, PaginadorComponent],
  templateUrl: './categorias.component.html',
  styleUrl: './categorias.component.css'
})
export class CategoriasComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(CategoriaService);
  private readonly auth = inject(AuthService);
  private readonly apiError = inject(ApiErrorService);

  readonly categorias = signal<CategoriaResponse[]>([]);
  readonly page = signal(0);
  readonly size = signal(10);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  readonly first = signal(true);
  readonly last = signal(true);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly mostrarFormulario = signal(false);
  readonly editandoId = signal<number | null>(null);
  readonly error = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});

  readonly puedeEditar = computed(() => this.auth.isAdmin());

  readonly form = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(100), Validators.pattern(/\S/)]],
    descripcion: ['']
  });

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.service.listar({ page: this.page(), size: this.size() }).subscribe({
      next: (respuesta) => {
        this.categorias.set(respuesta.content);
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

  irAPagina(page: number): void {
    this.page.set(page);
    this.cargar();
  }

  abrirNuevo(): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.editandoId.set(null);
    this.mostrarFormulario.set(true);
    this.form.reset({ nombre: '', descripcion: '' });
    this.limpiarErrores();
  }

  editar(categoria: CategoriaResponse): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.editandoId.set(categoria.id);
    this.mostrarFormulario.set(true);
    this.form.reset({
      nombre: categoria.nombre,
      descripcion: categoria.descripcion ?? ''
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
    const request: CategoriaRequest = {
      nombre: raw.nombre.trim(),
      descripcion: raw.descripcion.trim() || null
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

  desactivar(categoria: CategoriaResponse): void {
    if (!this.puedeEditar() || !categoria.activo) {
      return;
    }
    if (!window.confirm(`¿Desactivar la categoría "${categoria.nombre}"?`)) {
      return;
    }
    this.limpiarErrores();
    this.service.desactivar(categoria.id).subscribe({
      next: () => this.cargar(),
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
  }

  private limpiarErrores(): void {
    this.error.set('');
    this.fieldErrors.set({});
  }
}
