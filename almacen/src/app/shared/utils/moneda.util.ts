export function formatearMoneda(valor: number | null | undefined, decimales = 2): string {
  const numero = Number(valor);
  if (!Number.isFinite(numero)) {
    return 'S/ 0.00';
  }
  return new Intl.NumberFormat('es-PE', {
    style: 'currency',
    currency: 'PEN',
    minimumFractionDigits: decimales,
    maximumFractionDigits: decimales
  }).format(numero);
}
