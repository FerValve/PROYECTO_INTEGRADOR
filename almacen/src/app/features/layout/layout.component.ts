import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { ChatAsistenteComponent } from '../asistente/chat-asistente.component';

interface MenuItem {
  label: string;
  path: string;
  roles: string[];
}

@Component({
  selector: 'app-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, ChatAsistenteComponent],
  templateUrl: './layout.component.html',
  styleUrl: './layout.component.css'
})
export class LayoutComponent {
  private readonly auth = inject(AuthService);

  readonly user = this.auth.currentUser;
  readonly menu: MenuItem[] = [
    { label: 'Inicio', path: '/', roles: ['ADMINISTRADOR', 'ALMACENERO'] },
    { label: 'Categorías', path: '/categorias', roles: ['ADMINISTRADOR'] },
    { label: 'Productos', path: '/productos', roles: ['ADMINISTRADOR'] },
    { label: 'Proveedores', path: '/proveedores', roles: ['ADMINISTRADOR', 'ALMACENERO'] },
    { label: 'Carga inicial', path: '/carga-inicial', roles: ['ADMINISTRADOR'] },
    { label: 'Ingresos', path: '/ingresos', roles: ['ADMINISTRADOR', 'ALMACENERO'] },
    { label: 'Salidas', path: '/salidas', roles: ['ADMINISTRADOR', 'ALMACENERO'] },
    { label: 'Movimientos', path: '/movimientos', roles: ['ADMINISTRADOR'] },
    { label: 'Existencias', path: '/existencias', roles: ['ADMINISTRADOR', 'ALMACENERO'] },
    { label: 'Kardex', path: '/kardex', roles: ['ADMINISTRADOR'] },
    { label: 'Reportes', path: '/reportes', roles: ['ADMINISTRADOR'] },
    { label: 'Usuarios', path: '/usuarios', roles: ['ADMINISTRADOR'] }
  ];

  readonly visibleMenu = computed(() => {
    const items = this.menu.filter((item) => item.roles.some((role) => this.auth.hasRole(role)));
    if (this.auth.isAdmin()) {
      return items;
    }
    const ordenAlmacenero = ['/', '/existencias', '/ingresos', '/salidas', '/proveedores'];
    return [...items].sort(
      (a, b) => ordenAlmacenero.indexOf(a.path) - ordenAlmacenero.indexOf(b.path)
    );
  });

  activeOptions(path: string): { exact: boolean } {
    return { exact: path === '/' };
  }

  logout(): void {
    this.auth.logout();
  }
}
