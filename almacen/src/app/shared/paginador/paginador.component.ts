import { Component, computed, input, output } from '@angular/core';

@Component({
  selector: 'app-paginador',
  templateUrl: './paginador.component.html',
  styleUrl: './paginador.component.css'
})
export class PaginadorComponent {
  readonly page = input.required<number>();
  readonly size = input.required<number>();
  readonly totalElements = input.required<number>();
  readonly totalPages = input.required<number>();
  readonly first = input.required<boolean>();
  readonly last = input.required<boolean>();

  readonly pageChange = output<number>();

  readonly pages = computed<number[]>(() => {
    const total = this.totalPages();
    if (total <= 0) {
      return [];
    }
    const current = this.page();
    const start = Math.max(0, Math.min(current - 2, total - 5));
    const end = Math.min(total, start + 5);
    return Array.from({ length: end - start }, (_, index) => start + index);
  });

  readonly desde = computed(() => (this.totalElements() === 0 ? 0 : this.page() * this.size() + 1));

  readonly hasta = computed(() => Math.min((this.page() + 1) * this.size(), this.totalElements()));
}
