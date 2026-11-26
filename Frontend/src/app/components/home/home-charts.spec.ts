import { crearGraficaEntregas } from './home-charts';

describe('Gráfica de entregas del dashboard', () => {
  it('usa fechas e importes reales en orden cronológico y no modifica la respuesta', () => {
    const dias = [{ fecha: '2026-11-03', importe: 300 }, { fecha: '2026-11-01', importe: 100 }];
    const grafica = crearGraficaEntregas(dias, false);
    expect(grafica.puntos.map(punto => punto.fecha)).toEqual(['2026-11-01', '2026-11-03']);
    expect(grafica.puntos.map(punto => punto.valor)).toEqual([100, 300]);
    expect(dias[0].fecha).toBe('2026-11-03');
    expect(grafica.puntos.length).toBe(2);
    expect(grafica.puntos.every(punto => punto.y >= 20 && punto.y <= 230)).toBeTrue();
  });

  it('calcula el acumulado con los importes diarios en vez de interpolar el total mensual', () => {
    const grafica = crearGraficaEntregas([
      { fecha: '2026-11-01', importe: 100 }, { fecha: '2026-11-02', importe: 0 }, { fecha: '2026-11-03', importe: 300 }
    ], true);
    expect(grafica.puntos.map(punto => punto.valor)).toEqual([100, 100, 400]);
    expect(grafica.linea).not.toContain('NaN');
    expect(grafica.area).toContain(' Z');
  });

  it('representa días sin movimiento y diferencia la falta de serie de una serie en cero', () => {
    expect(crearGraficaEntregas(undefined, false).puntos).toEqual([]);
    expect(crearGraficaEntregas([], false).area).toBe('');
    const vacia = crearGraficaEntregas([{ fecha: '2026-11-01', importe: 0 }], false);
    expect(vacia.puntos.length).toBe(1);
    expect(vacia.puntos[0].y).toBe(230);
    expect(vacia.linea).not.toContain('NaN');
  });
});
