import { DecimalPipe } from '@angular/common';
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
import { ActivatedRoute, Router } from '@angular/router';
import { ProductoResponse } from '../../core/models/catalogo.model';
import {
  MotivoMovimiento,
  SalidaDetalleRequest,
  SalidaRequest
} from '../../core/models/inventario.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { InventarioService } from '../../core/services/inventario.service';
import { ProductoService } from '../../core/services/producto.service';
import { MonedaPipe } from '../../shared/pipes/moneda.pipe';
import { fechaHoyIso } from '../../shared/utils/fecha.util';
import { formatearMoneda } from '../../shared/utils/moneda.util';

type MotivoSalida = Extract<MotivoMovimiento, 'DESPACHO_OBRA' | 'CONSUMO_INTERNO' | 'MERMA'>;

interface LineaSalidaControls {
  productoId: FormControl<number | null>;
  cantidad: FormControl<number | null>;
}

@Component({
  selector: 'app-salidas',
  imports: [DecimalPipe, ReactiveFormsModule, MonedaPipe],
  templateUrl: './salidas.component.html',
  styleUrls: ['./salidas.component.css', '../../shared/styles/inventario-ui.css']
})
export class SalidasComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(InventarioService);
  private readonly productoService = inject(ProductoService);
  private readonly apiError = inject(ApiErrorService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private preseleccionAplicada = false;

  readonly productos = signal<ProductoResponse[]>([]);
  readonly cargandoProductos = signal(false);
  readonly guardando = signal(false);
  readonly error = signal('');
  readonly exito = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});

  readonly motivos: { valor: MotivoSalida; etiqueta: string }[] = [
    { valor: 'DESPACHO_OBRA', etiqueta: 'Despacho a obra' },
    { valor: 'CONSUMO_INTERNO', etiqueta: 'Consumo interno' },
    { valor: 'MERMA', etiqueta: 'Merma' }
  ];

  readonly form = this.fb.nonNullable.group({
    fecha: [fechaHoyIso(), [Validators.required]],
    motivo: this.fb.control<MotivoSalida>('DESPACHO_OBRA', Validators.required),
    destino: ['', [Validators.required, Validators.maxLength(200)]],
    observacion: ['', [Validators.maxLength(255)]],
    detalles: this.fb.array<FormGroup<LineaSalidaControls>>([])
  });

  constructor() {
    this.agregarLinea();
  }

  get lineas(): FormArray<FormGroup<LineaSalidaControls>> {
    return this.form.controls.detalles;
  }

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  ngOnInit(): void {
    this.cargarProductos();
  }

  cargarProductos(): void {
    this.cargandoProductos.set(true);
    this.productoService.listar({ page: 0, size: 100, soloActivos: true }).subscribe({
      next: (respuesta) => {
        this.productos.set(respuesta.content);
        this.cargandoProductos.set(false);
        this.aplicarProductoPreseleccionado();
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

  productoDeLinea(linea: FormGroup<LineaSalidaControls>): ProductoResponse | undefined {
    const productoId = linea.controls.productoId.value;
    return this.productos().find((producto) => producto.id === productoId);
  }

  stockInsuficiente(linea: FormGroup<LineaSalidaControls>): boolean {
    const producto = this.productoDeLinea(linea);
    const cantidad = Number(linea.controls.cantidad.value ?? 0);
    return !!producto && cantidad > producto.stockActual;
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
    if (raw.motivo === null) {
      return;
    }
    const detalles: SalidaDetalleRequest[] = [];
    for (const detalle of raw.detalles) {
      if (detalle.productoId === null || detalle.cantidad === null) {
        return;
      }
      detalles.push({
        productoId: detalle.productoId,
        cantidad: detalle.cantidad
      });
    }

    const request: SalidaRequest = {
      fecha: raw.fecha,
      motivo: raw.motivo,
      destino: raw.destino.trim(),
      observacion: raw.observacion.trim() || null,
      detalles
    };

    this.guardando.set(true);
    this.error.set('');
    this.exito.set('');
    this.fieldErrors.set({});

    this.service.registrarSalida(request).subscribe({
      next: (movimiento) => {
        this.guardando.set(false);
        this.exito.set(
          `Salida registrada correctamente. Movimiento N.° ${movimiento.id}, valor ${formatearMoneda(movimiento.total)}.`
        );
        this.preseleccionAplicada = true;
        this.limpiarFormulario();
        this.cargarProductos();
        this.limpiarParametroProducto();
      },
      error: (error: HttpErrorResponse) => {
        this.guardando.set(false);
        this.error.set(this.apiError.message(error));
        this.fieldErrors.set(this.apiError.fieldErrors(error));
      }
    });
  }

  private aplicarProductoPreseleccionado(): void {
    if (this.preseleccionAplicada) {
      return;
    }
    this.preseleccionAplicada = true;

    const raw = this.route.snapshot.queryParamMap.get('productoId');
    const productoId = Number(raw);
    if (!raw || !Number.isInteger(productoId) || productoId <= 0) {
      return;
    }

    if (this.productos().some((producto) => producto.id === productoId)) {
      this.seleccionarProductoEnPrimeraLinea(productoId);
      return;
    }

    this.productoService.obtener(productoId).subscribe({
      next: (producto) => {
        if (!this.productos().some((item) => item.id === producto.id)) {
          this.productos.update((productos) => [...productos, producto]);
        }
        this.seleccionarProductoEnPrimeraLinea(producto.id);
      },
      error: () => undefined
    });
  }

  private seleccionarProductoEnPrimeraLinea(productoId: number): void {
    const linea = this.lineas.controls[0];
    if (linea) {
      linea.controls.productoId.setValue(productoId);
    }
  }

  private limpiarParametroProducto(): void {
    if (!this.route.snapshot.queryParamMap.has('productoId')) {
      return;
    }
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { productoId: null },
      queryParamsHandling: 'merge',
      replaceUrl: true
    });
  }

  private crearLinea(): FormGroup<LineaSalidaControls> {
    return this.fb.group<LineaSalidaControls>({
      productoId: this.fb.control<number | null>(null, Validators.required),
      cantidad: this.fb.control<number | null>(null, [Validators.required, Validators.min(0.001)])
    });
  }

  private limpiarFormulario(): void {
    this.form.controls.fecha.setValue(fechaHoyIso());
    this.form.controls.motivo.setValue('DESPACHO_OBRA');
    this.form.controls.destino.setValue('');
    this.form.controls.observacion.setValue('');
    this.lineas.clear();
    this.agregarLinea();
    this.form.markAsPristine();
    this.form.markAsUntouched();
  }
}
