import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';
import { AccessDeniedComponent } from './features/access-denied/access-denied.component';
import { LoginComponent } from './features/auth/login/login.component';
import { CategoriasComponent } from './features/categorias/categorias.component';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { LayoutComponent } from './features/layout/layout.component';
import { PlaceholderComponent } from './features/placeholder/placeholder.component';
import { ProductosComponent } from './features/productos/productos.component';
import { ProveedoresComponent } from './features/proveedores/proveedores.component';
import { UsuariosComponent } from './features/usuarios/usuarios.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, title: 'Iniciar sesión' },
  {
    path: 'acceso-denegado',
    component: AccessDeniedComponent,
    canActivate: [authGuard],
    title: 'Acceso denegado'
  },
  {
    path: '',
    component: LayoutComponent,
    canActivate: [authGuard],
    children: [
      { path: '', component: DashboardComponent, title: 'Inicio' },
      {
        path: 'categorias',
        component: CategoriasComponent,
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR', 'ALMACENERO'] },
        title: 'Categorías'
      },
      {
        path: 'productos',
        component: ProductosComponent,
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR', 'ALMACENERO'] },
        title: 'Productos'
      },
      {
        path: 'proveedores',
        component: ProveedoresComponent,
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR', 'ALMACENERO'] },
        title: 'Proveedores'
      },
      {
        path: 'ingresos',
        component: PlaceholderComponent,
        data: { titulo: 'Ingresos' },
        title: 'Ingresos'
      },
      {
        path: 'salidas',
        component: PlaceholderComponent,
        data: { titulo: 'Salidas' },
        title: 'Salidas'
      },
      {
        path: 'kardex',
        component: PlaceholderComponent,
        data: { titulo: 'Kardex' },
        title: 'Kardex'
      },
      {
        path: 'usuarios',
        component: UsuariosComponent,
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR'] },
        title: 'Usuarios'
      }
    ]
  },
  { path: '**', redirectTo: '' }
];
