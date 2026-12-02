import { Pipe, PipeTransform } from '@angular/core';

@Pipe({ name: 'fecha', standalone: true })
export class FechaPipe implements PipeTransform {
  transform(value: string | null | undefined, conHora = false): string {
    if (!value) {
      return '—';
    }
    const [fecha, horaCompleta] = value.split('T');
    const [anio, mes, dia] = (fecha ?? '').split('-');
    if (!anio || !mes || !dia) {
      return value;
    }
    const base = `${dia}/${mes}/${anio}`;
    if (!conHora || !horaCompleta) {
      return base;
    }
    return `${base} ${horaCompleta.slice(0, 5)}`;
  }
}
