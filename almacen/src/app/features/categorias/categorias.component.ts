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

  readonly modo = signal<'lista' | 'formulario'>('lista');
  readonly todas = signal<CategoriaResponse[]>([]);
  readonly busqueda = signal('');
  readonly soloActivas = signal(false);
  readonly page = signal(0);
  readonly size = signal(10);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly activandoId = signal<number | null>(null);
  readonly editandoId = signal<number | null>(null);
  readonly error = signal('');
  readonly exito = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});

  readonly filtradas = computed(() => {
    const termino = this.busqueda().trim().toLocaleLowerCase();
    const soloActivas = this.soloActivas();
    return this.todas().filter((categoria) => {
      if (soloActivas && !categoria.activo) {
        return false;
      }
      if (!termino) {
        return true;
      }
      return categoria.codigo.toLocaleLowerCase().includes(termino)
        || categoria.nombre.toLocaleLowerCase().includes(termino)
        || (categoria.descripcion ?? '').toLocaleLowerCase().includes(termino);
    });
  });

  readonly totalElements = computed(() => this.filtradas().length);
  readonly totalPages = computed(() => Math.max(1, Math.ceil(this.totalElements() / this.size())));
  readonly categorias = computed(() => {
    const pagina = Math.min(this.page(), this.totalPages() - 1);
    const inicio = pagina * this.size();
    return this.filtradas().slice(inicio, inicio + this.size());
  });
  readonly first = computed(() => this.page() === 0);
  readonly last = computed(() => this.page() >= this.totalPages() - 1);
  readonly puedeEditar = computed(() => this.auth.isAdmin());

  readonly form = this.fb.nonNullable.group({
    codigo: ['', [Validators.required, Validators.maxLength(50)]],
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
    this.cargarPagina(0, []);
  }

  irAPagina(page: number): void {
    if (page < 0 || page >= this.totalPages()) {
      return;
    }
    this.page.set(page);
  }

  actualizarBusqueda(event: Event): void {
    this.busqueda.set((event.target as HTMLInputElement).value);
    this.page.set(0);
  }

  limpiarBusqueda(): void {
    this.busqueda.set('');
    this.page.set(0);
  }

  alternarSoloActivas(): void {
    this.soloActivas.update((valor) => !valor);
    this.page.set(0);
  }

  abrirNuevo(): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.editandoId.set(null);
    this.modo.set('formulario');
    this.form.reset({ codigo: '', nombre: '', descripcion: '' });
    this.limpiarErrores();
  }

  editar(categoria: CategoriaResponse): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.editandoId.set(categoria.id);
    this.modo.set('formulario');
    this.form.reset({
      codigo: categoria.codigo,
      nombre: categoria.nombre,
      descripcion: categoria.descripcion ?? ''
    });
    this.limpiarErrores();
  }

  volver(): void {
    this.modo.set('lista');
    this.editandoId.set(null);
    this.form.reset({ codigo: '', nombre: '', descripcion: '' });
    this.limpiarErrores();
  }

  guardar(): void {
    if (!this.puedeEditar() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const request: CategoriaRequest = {
      codigo: raw.codigo.trim(),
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
        this.modo.set('lista');
        this.editandoId.set(null);
        this.form.reset({ codigo: '', nombre: '', descripcion: '' });
        this.exito.set(id === null ? 'Categoría guardada' : 'Categoría actualizada');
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

  activar(categoria: CategoriaResponse): void {
    if (!this.puedeEditar() || categoria.activo || this.activandoId() !== null) {
      return;
    }
    this.limpiarErrores();
    this.activandoId.set(categoria.id);
    this.service.activar(categoria.id).subscribe({
      next: () => {
        this.activandoId.set(null);
        this.exito.set(`Categoría "${categoria.nombre}" activada correctamente.`);
        this.cargar();
      },
      error: (error: HttpErrorResponse) => {
        this.activandoId.set(null);
        this.error.set(this.apiError.message(error));
      }
    });
  }

  private cargarPagina(page: number, acumulado: CategoriaResponse[]): void {
    this.service.listar({ page, size: 100 }).subscribe({
      next: (respuesta) => {
        const categorias = [...acumulado, ...respuesta.content];
        if (page + 1 < respuesta.totalPages) {
          this.cargarPagina(page + 1, categorias);
          return;
        }
        this.todas.set(categorias);
        this.cargando.set(false);
        this.ajustarPagina();
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(this.apiError.message(error));
        this.cargando.set(false);
      }
    });
  }

  private ajustarPagina(): void {
    const ultimaPagina = Math.max(0, this.totalPages() - 1);
    if (this.page() > ultimaPagina) {
      this.page.set(ultimaPagina);
    }
  }

  private limpiarErrores(): void {
    this.error.set('');
    this.exito.set('');
    this.fieldErrors.set({});
  }
}
