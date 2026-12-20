/**
 * Precio unitario con descuento a tres decimales (Q0.50 con 33 % queda en Q0.335) y el importe de una línea.
 * Debe dar lo mismo que PrecioConDescuento.java del backend.
 */

/** Un porcentaje con cuatro decimales (precio mayorista fijo) deja un error de hasta Q0.0005: se vuelve al precio de centavos. */
const MARGEN_AJUSTE = 0.0006;

/** Milésimas de quetzal (entero) del precio unitario con descuento. */
export function milesimasConDescuento(precio: number, descuento: number): number {
  if (!descuento || descuento <= 0) {
    return Math.round(precio * 1000);
  }
  const exacto = precio * (1 - descuento / 100);
  const centavos = Math.round(exacto * 100) / 100;
  if (Math.abs(exacto - centavos) < MARGEN_AJUSTE) {
    return Math.round(centavos * 1000);
  }
  return Math.round(exacto * 1000);
}

/** Precio unitario con el descuento aplicado, a tres decimales. */
export function precioUnitarioConDescuento(precio: number, descuento: number): number {
  return milesimasConDescuento(precio, descuento) / 1000;
}

/** Importe de la línea: el precio unitario con descuento por la cantidad, redondeado a centavos una sola vez. */
export function importeConDescuento(precio: number, descuento: number, cantidad: number): number {
  const milesimas = milesimasConDescuento(precio, descuento) * cantidad;
  return Math.floor((milesimas + 5) / 10) / 100;
}
