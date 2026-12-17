import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DashboardResponse, MovimientoReciente } from '../../core/models/dashboard.model';
import { MotivoMovimiento, TipoMovimiento } from '../../core/models/inventario.model';
import { ApiErrorService } from '../../core/services/api-error.service';
import { AuthService } from '../../core/services/auth.service';
import { DashboardService } from '../../core/services/dashboard.service';
import { FechaPipe } from '../../shared/pipes/fecha.pipe';
import { MonedaPipe } from '../../shared/pipes/moneda.pipe';

/** HU-13: pantalla principal con indicadores, alertas de stock mínimo y últimos movimientos. */
@Component({
  selector: 'app-dashboard',
  imports: [DecimalPipe, RouterLink, FechaPipe, MonedaPipe],
  templateUrl: './dashboard.component.html',
  styleUrls: ['../../shared/styles/inventario-ui.css', './dashboard.component.css']
})
export class DashboardComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly dashboardService = inject(DashboardService);
  private readonly apiError = inject(ApiErrorService);

  readonly user = this.auth.currentUser;
  readonly esAdmin = this.auth.isAdmin();
  readonly datos = signal<DashboardResponse | null>(null);
  readonly cargando = signal(false);
  readonly error = signal('');

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set('');
    this.dashboardService.obtener().subscribe({
      next: (datos) => {
        this.datos.set(datos);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(this.apiError.message(error));
        this.cargando.set(false);
      }
    });
  }

  tipoLabel(tipo: TipoMovimiento): string {
    const etiquetas: Record<TipoMovimiento, string> = {
      SALDO_INICIAL: 'Saldo inicial',
      INGRESO: 'Ingreso',
      SALIDA: 'Salida'
    };
    return etiquetas[tipo];
  }

  motivoLabel(motivo: MotivoMovimiento): string {
    const etiquetas: Record<MotivoMovimiento, string> = {
      SALDO_INICIAL: 'Saldo inicial',
      COMPRA: 'Compra',
      DEVOLUCION: 'Devolución',
      DESPACHO_OBRA: 'Despacho a obra',
      CONSUMO_INTERNO: 'Consumo interno',
      MERMA: 'Merma'
    };
    return etiquetas[motivo];
  }

  /** Proveedor en los ingresos; destino en las salidas. */
  contraparte(m: MovimientoReciente): string {
    return m.proveedorRazonSocial || m.destino || '—';
  }

  cantidadTexto(cantidad: number): string {
    return cantidad === 1 ? '1 movimiento' : `${cantidad} movimientos`;
  }

  agotado(stockActual: number): boolean {
    return stockActual <= 0;
  }
}
