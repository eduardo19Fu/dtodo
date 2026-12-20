import { importeConDescuento, precioUnitarioConDescuento } from './precio-con-descuento';

describe('precio con descuento a tres decimales', () => {
  it('papel china a Q0.50 con 33 % de fardo queda en Q0.335', () => {
    expect(precioUnitarioConDescuento(0.5, 33)).toBe(0.335);
    expect(importeConDescuento(0.5, 33, 100)).toBe(33.5);
  });

  it('sin descuento conserva el precio', () => {
    expect(precioUnitarioConDescuento(12.5, 0)).toBe(12.5);
    expect(importeConDescuento(12.5, 0, 4)).toBe(50);
  });

  it('el importe se redondea una sola vez, al final', () => {
    // 0.335 x 3 = 1.005 -> Q1.01, no 3 x 0.34 = 1.02 ni 3 x 0.33 = 0.99
    expect(importeConDescuento(0.5, 33, 3)).toBe(1.01);
    expect(importeConDescuento(0.5, 33, 1)).toBe(0.34);
  });

  it('un precio mayorista fijo no se ensucia con el porcentaje de cuatro decimales', () => {
    const lista = 540.21;
    const fijo = 486.19;
    const porcentaje = Math.round((1 - fijo / lista) * 100 * 10000) / 10000;

    expect(precioUnitarioConDescuento(lista, porcentaje)).toBe(fijo);
  });

  it('un descuento de 100 % deja el importe en cero', () => {
    expect(importeConDescuento(15, 100, 3)).toBe(0);
  });
});
