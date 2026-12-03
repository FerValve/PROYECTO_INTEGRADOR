import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { RolResponse, UsuarioResponse } from '../../core/models/usuario.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { AuthService } from '../../core/services/auth.service';
import { UsuarioService } from '../../core/services/usuario.service';

@Component({
  selector: 'app-usuarios',
  imports: [ReactiveFormsModule],
  templateUrl: './usuarios.component.html',
  styleUrl: './usuarios.component.css'
})
export class UsuariosComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(UsuarioService);
  private readonly apiError = inject(ApiErrorService);
  private readonly auth = inject(AuthService);

  readonly modo = signal<'lista' | 'formulario'>('lista');
  readonly usuarios = signal<UsuarioResponse[]>([]);
  readonly roles = signal<RolResponse[]>([]);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly procesandoId = signal<number | null>(null);
  readonly editandoId = signal<number | null>(null);
  readonly error = signal('');
  readonly exito = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});

  readonly form = this.fb.nonNullable.group({
    nombreCompleto: ['', [Validators.required, Validators.maxLength(120)]],
    username: ['', [Validators.required, Validators.maxLength(50)]],
    password: ['', [Validators.minLength(6), Validators.maxLength(100)]],
    rolId: this.fb.control<number | null>(null, Validators.required)
  });

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  esUsuarioActual(usuario: UsuarioResponse): boolean {
    return this.auth.currentUser()?.username === usuario.username;
  }

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    forkJoin({
      usuarios: this.service.listar(),
      roles: this.service.listarRoles()
    }).subscribe({
      next: (data) => {
        this.usuarios.set(data.usuarios);
        this.roles.set(data.roles);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(this.apiError.message(error));
        this.cargando.set(false);
      }
    });
  }

  abrirNuevo(): void {
    this.editandoId.set(null);
    this.modo.set('formulario');
    this.form.reset({
      nombreCompleto: '',
      username: '',
      password: '',
      rolId: this.roles()[0]?.id ?? null
    });
    this.form.controls.password.setValidators([
      Validators.required,
      Validators.minLength(6),
      Validators.maxLength(100)
    ]);
    this.form.controls.password.updateValueAndValidity();
    this.limpiarErrores();
  }

  editar(usuario: UsuarioResponse): void {
    this.editandoId.set(usuario.id);
    this.modo.set('formulario');
    this.form.reset({
      nombreCompleto: usuario.nombreCompleto,
      username: usuario.username,
      password: '',
      rolId: usuario.rolId
    });
    this.form.controls.password.setValidators([Validators.minLength(6), Validators.maxLength(100)]);
    this.form.controls.password.updateValueAndValidity();
    this.limpiarErrores();
  }

  cancelar(): void {
    this.modo.set('lista');
    this.editandoId.set(null);
    this.form.reset({
      nombreCompleto: '',
      username: '',
      password: '',
      rolId: null
    });
    this.form.controls.password.setValidators([Validators.minLength(6), Validators.maxLength(100)]);
    this.form.controls.password.updateValueAndValidity();
    this.limpiarErrores();
  }

  guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    if (raw.rolId === null) {
      return;
    }
    const base = {
      nombreCompleto: raw.nombreCompleto,
      username: raw.username,
      rolId: raw.rolId
    };

    this.guardando.set(true);
    this.limpiarErrores();

    const id = this.editandoId();
    const request$ = id === null
      ? this.service.crear({ ...base, password: raw.password })
      : this.service.actualizar(id, raw.password ? { ...base, password: raw.password } : base);

    request$.subscribe({
      next: () => {
        this.guardando.set(false);
        this.modo.set('lista');
        this.editandoId.set(null);
        this.form.reset({
          nombreCompleto: '',
          username: '',
          password: '',
          rolId: null
        });
        this.exito.set(id === null ? 'Usuario guardado' : 'Usuario actualizado');
        this.cargar();
      },
      error: (error: HttpErrorResponse) => {
        this.guardando.set(false);
        this.error.set(this.apiError.message(error));
        this.fieldErrors.set(this.apiError.fieldErrors(error));
      }
    });
  }

  desactivar(usuario: UsuarioResponse): void {
    if (!usuario.activo || this.procesandoId() !== null || this.esUsuarioActual(usuario)) {
      return;
    }
    if (!window.confirm(`¿Desactivar al usuario "${usuario.username}"?`)) {
      return;
    }

    this.limpiarErrores();
    this.procesandoId.set(usuario.id);
    this.service.desactivar(usuario.id).subscribe({
      next: () => {
        this.procesandoId.set(null);
        this.exito.set(`Usuario "${usuario.username}" desactivado correctamente.`);
        this.cargar();
      },
      error: (error: HttpErrorResponse) => {
        this.procesandoId.set(null);
        this.error.set(this.apiError.message(error));
      }
    });
  }

  activar(usuario: UsuarioResponse): void {
    if (usuario.activo || this.procesandoId() !== null) {
      return;
    }

    this.limpiarErrores();
    this.procesandoId.set(usuario.id);
    this.service.activar(usuario.id).subscribe({
      next: () => {
        this.procesandoId.set(null);
        this.exito.set(`Usuario "${usuario.username}" activado correctamente.`);
        this.cargar();
      },
      error: (error: HttpErrorResponse) => {
        this.procesandoId.set(null);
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
