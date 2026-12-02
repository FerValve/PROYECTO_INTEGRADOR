import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ProveedorRequest, ProveedorResponse } from '../../core/models/catalogo.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { AuthService } from '../../core/services/auth.service';
import { ProveedorService } from '../../core/services/proveedor.service';
import { PaginadorComponent } from '../../shared/paginador/paginador.component';

@Component({
  selector: 'app-proveedores',
  imports: [ReactiveFormsModule, PaginadorComponent],
  templateUrl: './proveedores.component.html',
  styleUrl: './proveedores.component.css'
})
export class ProveedoresComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(ProveedorService);
  private readonly auth = inject(AuthService);
  private readonly apiError = inject(ApiErrorService);

  readonly modo = signal<'lista' | 'formulario'>('lista');
  readonly proveedores = signal<ProveedorResponse[]>([]);
  readonly page = signal(0);
  readonly size = signal(10);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  readonly first = signal(true);
  readonly last = signal(true);
  readonly soloActivos = signal(false);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly activandoId = signal<number | null>(null);
  readonly editandoId = signal<number | null>(null);
  readonly error = signal('');
  readonly exito = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});

  readonly puedeEditar = computed(() => this.auth.isAdmin());

  readonly form = this.fb.nonNullable.group({
    ruc: ['', [Validators.required, Validators.pattern(/^\d{11}$/)]],
    razonSocial: ['', [Validators.required, Validators.maxLength(150)]],
    direccion: [''],
    telefono: [''],
    email: ['', [Validators.email]],
    contacto: ['']
  });

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.service
      .listar({ page: this.page(), size: this.size(), soloActivos: this.soloActivos() })
      .subscribe({
        next: (respuesta) => {
          this.proveedores.set(respuesta.content);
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

  alternarSoloActivos(): void {
    this.soloActivos.update((valor) => !valor);
    this.page.set(0);
    this.cargar();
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
    this.modo.set('formulario');
    this.form.reset({
      ruc: '',
      razonSocial: '',
      direccion: '',
      telefono: '',
      email: '',
      contacto: ''
    });
    this.limpiarErrores();
  }

  editar(proveedor: ProveedorResponse): void {
    if (!this.puedeEditar()) {
      return;
    }
    this.editandoId.set(proveedor.id);
    this.modo.set('formulario');
    this.form.reset({
      ruc: proveedor.ruc,
      razonSocial: proveedor.razonSocial,
      direccion: proveedor.direccion ?? '',
      telefono: proveedor.telefono ?? '',
      email: proveedor.email ?? '',
      contacto: proveedor.contacto ?? ''
    });
    this.limpiarErrores();
  }

  cancelar(): void {
    this.modo.set('lista');
    this.editandoId.set(null);
    this.form.reset({
      ruc: '',
      razonSocial: '',
      direccion: '',
      telefono: '',
      email: '',
      contacto: ''
    });
    this.limpiarErrores();
  }

  guardar(): void {
    if (!this.puedeEditar() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const request: ProveedorRequest = {
      ruc: raw.ruc.trim(),
      razonSocial: raw.razonSocial.trim(),
      direccion: raw.direccion.trim() || null,
      telefono: raw.telefono.trim() || null,
      email: raw.email.trim() || null,
      contacto: raw.contacto.trim() || null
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
        this.form.reset({
          ruc: '',
          razonSocial: '',
          direccion: '',
          telefono: '',
          email: '',
          contacto: ''
        });
        this.exito.set(id === null ? 'Proveedor guardado' : 'Proveedor actualizado');
        this.cargar();
      },
      error: (error: HttpErrorResponse) => {
        this.guardando.set(false);
        this.error.set(this.apiError.message(error));
        this.fieldErrors.set(this.apiError.fieldErrors(error));
      }
    });
  }

  desactivar(proveedor: ProveedorResponse): void {
    if (!this.puedeEditar() || !proveedor.activo) {
      return;
    }
    if (!window.confirm(`¿Desactivar al proveedor "${proveedor.razonSocial}"?`)) {
      return;
    }
    this.limpiarErrores();
    this.service.desactivar(proveedor.id).subscribe({
      next: () => this.cargar(),
      error: (error: HttpErrorResponse) => this.error.set(this.apiError.message(error))
    });
  }

  activar(proveedor: ProveedorResponse): void {
    if (!this.puedeEditar() || proveedor.activo || this.activandoId() !== null) {
      return;
    }
    this.limpiarErrores();
    this.activandoId.set(proveedor.id);
    this.service.activar(proveedor.id).subscribe({
      next: () => {
        this.activandoId.set(null);
        this.exito.set(`Proveedor "${proveedor.razonSocial}" activado correctamente.`);
        this.cargar();
      },
      error: (error: HttpErrorResponse) => {
        this.activandoId.set(null);
        this.error.set(this.apiError.message(error));
      }
    });
  }

  private limpiarErrores(): void {
    this.error.set('');
    this.exito.set('');
    this.fieldErrors.set({});
  }
}
