import { Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

@Component({
  selector: 'app-placeholder',
  imports: [],
  templateUrl: './placeholder.component.html',
  styleUrl: './placeholder.component.css'
})
export class PlaceholderComponent {
  private readonly route = inject(ActivatedRoute);
  readonly titulo = (this.route.snapshot.data['titulo'] as string | undefined) ?? 'Módulo';
}
