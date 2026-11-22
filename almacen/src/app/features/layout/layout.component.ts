import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

interface MenuItem {
  label: string;
  path: string;
  adminOnly?: boolean;
}

@Component({
  selector: 'app-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './layout.component.html',
  styleUrl: './layout.component.css'
})
export class LayoutComponent {
  private readonly auth = inject(AuthService);

  readonly user = this.auth.currentUser;
  readonly menu: MenuItem[] = [
    { label: 'Inicio', path: '/' },
    { label: 'Categorías', path: '/categorias' },
    { label: 'Productos', path: '/productos' },
    { label: 'Proveedores', path: '/proveedores' },
    { label: 'Ingresos', path: '/ingresos' },
    { label: 'Salidas', path: '/salidas' },
    { label: 'Kardex', path: '/kardex' },
    { label: 'Usuarios', path: '/usuarios', adminOnly: true }
  ];

  readonly visibleMenu = computed(() =>
    this.menu.filter((item) => !item.adminOnly || this.auth.isAdmin())
  );

  activeOptions(path: string): { exact: boolean } {
    return { exact: path === '/' };
  }

  logout(): void {
    this.auth.logout();
  }
}
