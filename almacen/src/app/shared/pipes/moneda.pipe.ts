import { Pipe, PipeTransform } from '@angular/core';
import { formatearMoneda } from '../utils/moneda.util';

@Pipe({ name: 'moneda', standalone: true })
export class MonedaPipe implements PipeTransform {
  transform(value: number | null | undefined, decimales = 2): string {
    return formatearMoneda(value, decimales);
  }
}
