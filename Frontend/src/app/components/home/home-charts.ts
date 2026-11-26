export interface PuntoEntrega {
  fecha: string;
  valor: number;
  x: number;
  y: number;
}

export interface GraficaEntregas {
  puntos: PuntoEntrega[];
  linea: string;
  area: string;
  marcas: Array<{ valor: number; y: number }>;
  etiquetas: PuntoEntrega[];
  maximo: number;
}

/** El eje temporal solo usa fechas de la API; nunca se reparte un total para inventar una tendencia. */
export function crearGraficaEntregas(dias: Array<{ fecha: string; importe: number }>, acumulado: boolean): GraficaEntregas {
  const ordenados = (dias || []).slice().sort((a, b) => a.fecha.localeCompare(b.fecha));
  let suma = 0;
  const valores = ordenados.map(dia => {
    const importe = Number(dia.importe) || 0;
    suma += importe;
    return acumulado ? suma : importe;
  });
  const mayor = Math.max(1, ...valores);
  const base = Math.pow(10, Math.floor(Math.log10(mayor / 4)));
  const paso = [1, 2, 2.5, 5, 10].map(valor => valor * base).find(valor => valor >= mayor / 4) || base * 10;
  const maximo = paso * 4;
  const puntos = ordenados.map((dia, indice) => ({
    fecha: dia.fecha, valor: valores[indice],
    x: 58 + indice / Math.max(1, ordenados.length - 1) * 682,
    y: 230 - Math.max(0, valores[indice]) / maximo * 210
  }));
  const linea = puntos.map((punto, indice) => `${indice ? 'L' : 'M'} ${punto.x} ${punto.y}`).join(' ');
  return {
    puntos, linea, maximo,
    area: puntos.length ? `${linea} L ${puntos[puntos.length - 1].x} 230 L ${puntos[0].x} 230 Z` : '',
    marcas: Array.from({ length: 5 }, (_, indice) => ({ valor: paso * indice, y: 230 - indice * 52.5 })),
    etiquetas: puntos.filter((_, indice) => indice === 0 || indice === puntos.length - 1 || (indice + 1) % 5 === 0)
  };
}
