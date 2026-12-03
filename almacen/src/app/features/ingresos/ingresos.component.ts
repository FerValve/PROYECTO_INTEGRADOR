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
import { forkJoin } from 'rxjs';
import { ProductoResponse, ProveedorResponse } from '../../core/models/catalogo.model';
import {
  IngresoDetalleRequest,
  IngresoRequest,
  MotivoMovimiento,
  TipoDocumento
} from '../../core/models/inventario.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { InventarioService } from '../../core/services/inventario.service';
import { ProductoService } from '../../core/services/producto.service';
import { ProveedorService } from '../../core/services/proveedor.service';
import { MonedaPipe } from '../../shared/pipes/moneda.pipe';
import { fechaHoyIso } from '../../shared/utils/fecha.util';
import { formatearMoneda } from '../../shared/utils/moneda.util';

type MotivoIngreso = Extract<MotivoMovimiento, 'COMPRA' | 'DEVOLUCION'>;

interface LineaIngresoControls {
  productoId: FormControl<number | null>;
  cantidad: FormControl<number | null>;
  costoUnitario: FormControl<number | null>;
}

@Component({
  selector: 'app-ingresos',
  imports: [ReactiveFormsModule, MonedaPipe],
  templateUrl: './ingresos.component.html',
  styleUrls: ['./ingresos.component.css', '../../shared/styles/inventario-ui.css']
})
export class IngresosComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(InventarioService);
  private readonly productoService = inject(ProductoService);
  private readonly proveedorService = inject(ProveedorService);
  private readonly apiError = inject(ApiErrorService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private preseleccionAplicada = false;

  readonly productos = signal<ProductoResponse[]>([]);
  readonly proveedores = signal<ProveedorResponse[]>([]);
  readonly cargandoCatalogos = signal(false);
  readonly guardando = signal(false);
  readonly error = signal('');
  readonly exito = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});

  readonly tiposDocumento: { valor: TipoDocumento; etiqueta: string }[] = [
    { valor: 'FACTURA', etiqueta: 'Factura' },
    { valor: 'GUIA_REMISION', etiqueta: 'Guía de remisión' }
  ];

  readonly motivos: { valor: MotivoIngreso; etiqueta: string }[] = [
    { valor: 'COMPRA', etiqueta: 'Compra' },
    { valor: 'DEVOLUCION', etiqueta: 'Devolución' }
  ];

  readonly form = this.fb.nonNullable.group({
    fecha: [fechaHoyIso(), [Validators.required]],
    proveedorId: this.fb.control<number | null>(null, Validators.required),
    tipoDocumento: this.fb.control<TipoDocumento>('FACTURA', Validators.required),
    numeroDocumento: ['', [Validators.required, Validators.maxLength(50)]],
    motivo: this.fb.control<MotivoIngreso>('COMPRA', Validators.required),
    observacion: ['', [Validators.maxLength(255)]],
    detalles: this.fb.array<FormGroup<LineaIngresoControls>>([])
  });

  constructor() {
    this.agregarLinea();
  }

  get lineas(): FormArray<FormGroup<LineaIngresoControls>> {
    return this.form.controls.detalles;
  }

  get fieldErrorList(): { campo: string; mensaje: string }[] {
    return Object.entries(this.fieldErrors()).map(([campo, mensaje]) => ({ campo, mensaje }));
  }

  get total(): number {
    return this.lineas.controls.reduce((total, linea) => total + this.subtotalLinea(linea), 0);
  }

  ngOnInit(): void {
    this.cargarCatalogos();
  }

  cargarCatalogos(): void {
    this.cargandoCatalogos.set(true);
    forkJoin({
      productos: this.productoService.listar({ page: 0, size: 100, soloActivos: true }),
      proveedores: this.proveedorService.listar({ page: 0, size: 100, soloActivos: true })
    }).subscribe({
      next: (data) => {
        this.productos.set(data.productos.content);
        this.proveedores.set(data.proveedores.content);
        this.cargandoCatalogos.set(false);
        this.aplicarProductoPreseleccionado();
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(this.apiError.message(error));
        this.cargandoCatalogos.set(false);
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

  subtotalLinea(linea: FormGroup<LineaIngresoControls>): number {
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
    if (raw.proveedorId === null || raw.tipoDocumento === null || raw.motivo === null) {
      return;
    }

    const detalles: IngresoDetalleRequest[] = [];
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

    const request: IngresoRequest = {
      fecha: raw.fecha,
      proveedorId: raw.proveedorId,
      tipoDocumento: raw.tipoDocumento,
      numeroDocumento: raw.numeroDocumento.trim(),
      motivo: raw.motivo,
      observacion: raw.observacion.trim() || null,
      detalles
    };

    this.guardando.set(true);
    this.error.set('');
    this.exito.set('');
    this.fieldErrors.set({});

    this.service.registrarIngreso(request).subscribe({
      next: (movimiento) => {
        this.guardando.set(false);
        this.exito.set(
          `Ingreso registrado correctamente. Movimiento N.° ${movimiento.id}, total ${formatearMoneda(movimiento.total)}.`
        );
        this.limpiarFormulario();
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

  private crearLinea(): FormGroup<LineaIngresoControls> {
    return this.fb.group<LineaIngresoControls>({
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
    this.form.controls.proveedorId.setValue(null);
    this.form.controls.tipoDocumento.setValue('FACTURA');
    this.form.controls.numeroDocumento.setValue('');
    this.form.controls.motivo.setValue('COMPRA');
    this.form.controls.observacion.setValue('');
    this.lineas.clear();
    this.agregarLinea();
    this.form.markAsPristine();
    this.form.markAsUntouched();
  }
}
