import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import {
  FormArray,
  FormBuilder,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators
} from '@angular/forms';
import { ProductoResponse } from '../../core/models/catalogo.model';
import { SaldoInicialDetalleRequest, SaldoInicialRequest } from '../../core/models/inventario.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { InventarioService } from '../../core/services/inventario.service';
import { ProductoService } from '../../core/services/producto.service';
import { MonedaPipe } from '../../shared/pipes/moneda.pipe';
import { fechaHoyIso } from '../../shared/utils/fecha.util';
import { formatearMoneda } from '../../shared/utils/moneda.util';

interface LineaSaldoControls {
  productoId: FormControl<number | null>;
  cantidad: FormControl<number | null>;
  costoUnitario: FormControl<number | null>;
}

@Component({
  selector: 'app-carga-inicial',
  imports: [ReactiveFormsModule, MonedaPipe],
  templateUrl: './carga-inicial.component.html',
  styleUrls: ['./carga-inicial.component.css', '../../shared/styles/inventario-ui.css']
})
export class CargaInicialComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(InventarioService);
  private readonly productoService = inject(ProductoService);
  private readonly apiError = inject(ApiErrorService);

  readonly productos = signal<ProductoResponse[]>([]);
  readonly cargandoProductos = signal(false);
  readonly guardando = signal(false);
  readonly error = signal('');
  readonly exito = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});

  readonly form = this.fb.nonNullable.group({
    fecha: [fechaHoyIso(), [Validators.required]],
    observacion: ['', [Validators.maxLength(255)]],
    detalles: this.fb.array<FormGroup<LineaSaldoControls>>([])
  });

  constructor() {
    this.agregarLinea();
  }

  get lineas(): FormArray<FormGroup<LineaSaldoControls>> {
    return this.form.controls.detalles;
  }

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  get total(): number {
    return this.lineas.controls.reduce((total, linea) => total + this.subtotalLinea(linea), 0);
  }

  ngOnInit(): void {
    this.cargarProductos();
  }

  cargarProductos(): void {
    this.cargandoProductos.set(true);
    this.productoService.listar({ page: 0, size: 100 }).subscribe({
      next: (respuesta) => {
        this.productos.set(respuesta.content);
        this.cargandoProductos.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(this.apiError.message(error));
        this.cargandoProductos.set(false);
      }
    });
  }

  agregarLinea(): void {
    this.lineas.push(this.crearLinea());
  }

  quitarLinea(index: number): void {
    if (this.lineas.length > 1 && !this.guardando()) {
      this.lineas.removeAt(index);
    }
  }

  subtotalLinea(linea: FormGroup<LineaSaldoControls>): number {
    const cantidad = Number(linea.controls.cantidad.value ?? 0);
    const costo = Number(linea.controls.costoUnitario.value ?? 0);
    return cantidad * costo;
  }

  errorLinea(index: number, campo: string): string {
    return this.fieldErrors()[`detalles[${index}].${campo}`] ?? '';
  }

  guardar(): void {
    if (this.form.invalid || this.lineas.length === 0 || this.guardando()) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const detalles: SaldoInicialDetalleRequest[] = [];
    for (const detalle of raw.detalles) {
      if (
        detalle.productoId === null ||
        detalle.cantidad === null ||
        detalle.costoUnitario === null
      ) {
        return;
      }
      detalles.push({
        productoId: detalle.productoId,
        cantidad: detalle.cantidad,
        costoUnitario: detalle.costoUnitario
      });
    }

    const request: SaldoInicialRequest = {
      fecha: raw.fecha,
      observacion: raw.observacion.trim() || null,
      detalles
    };

    this.guardando.set(true);
    this.error.set('');
    this.exito.set('');
    this.fieldErrors.set({});

    this.service.registrarSaldoInicial(request).subscribe({
      next: (movimiento) => {
        this.guardando.set(false);
        this.exito.set(
          `Carga inicial registrada correctamente. Movimiento N.° ${movimiento.id}, total ${formatearMoneda(movimiento.total)}.`
        );
        this.limpiarFormulario();
      },
      error: (error: HttpErrorResponse) => {
        this.guardando.set(false);
        this.error.set(this.apiError.message(error));
        this.fieldErrors.set(this.apiError.fieldErrors(error));
      }
    });
  }

  private crearLinea(): FormGroup<LineaSaldoControls> {
    return this.fb.group<LineaSaldoControls>({
      productoId: this.fb.control<number | null>(null, Validators.required),
      cantidad: this.fb.control<number | null>(null, [Validators.required, Validators.min(0.001)]),
      costoUnitario: this.fb.control<number | null>(null, [
        Validators.required,
        Validators.min(0.0001)
      ])
    });
  }

  private limpiarFormulario(): void {
    this.form.controls.fecha.setValue(fechaHoyIso());
    this.form.controls.observacion.setValue('');
    this.lineas.clear();
    this.agregarLinea();
    this.form.markAsPristine();
    this.form.markAsUntouched();
  }

}
