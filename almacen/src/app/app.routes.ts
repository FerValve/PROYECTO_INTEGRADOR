import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';
import { LayoutComponent } from './features/layout/layout.component';

const ROLES_ALMACEN = ['ADMINISTRADOR', 'ALMACENERO'];
const ROLES_ADMIN = ['ADMINISTRADOR'];

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/login/login.component').then((m) => m.LoginComponent),
    title: 'Iniciar sesión'
  },
  {
    path: 'acceso-denegado',
    loadComponent: () =>
      import('./features/access-denied/access-denied.component').then(
        (m) => m.AccessDeniedComponent
      ),
    canActivate: [authGuard],
    title: 'Acceso denegado'
  },
  {
    path: '',
    component: LayoutComponent,
    canActivate: [authGuard],
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
        canActivate: [roleGuard],
        data: { roles: ROLES_ALMACEN },
        title: 'Inicio'
      },
      {
        path: 'categorias',
        loadComponent: () =>
          import('./features/categorias/categorias.component').then((m) => m.CategoriasComponent),
        canActivate: [roleGuard],
        data: { roles: ROLES_ADMIN },
        title: 'Categorías'
      },
      {
        path: 'productos',
        loadComponent: () =>
          import('./features/productos/productos.component').then((m) => m.ProductosComponent),
        canActivate: [roleGuard],
        data: { roles: ROLES_ADMIN },
        title: 'Productos'
      },
      {
        path: 'proveedores',
        loadComponent: () =>
          import('./features/proveedores/proveedores.component').then(
            (m) => m.ProveedoresComponent
          ),
        canActivate: [roleGuard],
        data: { roles: ROLES_ALMACEN },
        title: 'Proveedores'
      },
      {
        path: 'carga-inicial',
        loadComponent: () =>
          import('./features/carga-inicial/carga-inicial.component').then(
            (m) => m.CargaInicialComponent
          ),
        canActivate: [roleGuard],
        data: { roles: ROLES_ADMIN },
        title: 'Carga inicial'
      },
      {
        path: 'ingresos',
        loadComponent: () =>
          import('./features/ingresos/ingresos.component').then((m) => m.IngresosComponent),
        canActivate: [roleGuard],
        data: { roles: ROLES_ALMACEN },
        title: 'Ingresos'
      },
      {
        path: 'salidas',
        loadComponent: () =>
          import('./features/salidas/salidas.component').then((m) => m.SalidasComponent),
        canActivate: [roleGuard],
        data: { roles: ROLES_ALMACEN },
        title: 'Salidas'
      },
      {
        path: 'movimientos',
        loadComponent: () =>
          import('./features/movimientos/movimientos.component').then(
            (m) => m.MovimientosComponent
          ),
        canActivate: [roleGuard],
        data: { roles: ROLES_ADMIN },
        title: 'Movimientos'
      },
      {
        path: 'existencias',
        loadComponent: () =>
          import('./features/existencias/existencias.component').then(
            (m) => m.ExistenciasComponent
          ),
        canActivate: [roleGuard],
        data: { roles: ROLES_ALMACEN },
        title: 'Existencias'
      },
      {
        path: 'kardex',
        loadComponent: () =>
          import('./features/kardex/kardex.component').then((m) => m.KardexComponent),
        canActivate: [roleGuard],
        data: { roles: ROLES_ADMIN },
        title: 'Kardex'
      },
      {
        path: 'reportes',
        loadComponent: () =>
          import('./features/reportes/reportes.component').then((m) => m.ReportesComponent),
        canActivate: [roleGuard],
        data: { roles: ROLES_ADMIN },
        title: 'Reportes'
      },
      {
        path: 'usuarios',
        loadComponent: () =>
          import('./features/usuarios/usuarios.component').then((m) => m.UsuariosComponent),
        canActivate: [roleGuard],
        data: { roles: ROLES_ADMIN },
        title: 'Usuarios'
      }
    ]
  },
  { path: '**', redirectTo: '' }
];
