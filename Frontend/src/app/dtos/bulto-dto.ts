export class ClienteEmpacadoDto {
  idCliente: number;
  cliente: string;
  pedidos: number;
}

export class LineaBultoDto {
  idEmpaqueDetalle: number;
  idProforma: number;
  noProforma: string;
  codigo: string;
  producto: string;
  cantidad: number;
}

export class BultoDto {
  idBulto: number;
  idCliente: number;
  cliente: string;
  numero: number;
  /** El N de «Bulto n de N»: las cajas estimadas del pedido. */
  total: number;
  /** ABIERTO mientras se llena la caja; CERRADO cuando se imprimió su etiqueta. */
  estado: 'ABIERTO' | 'CERRADO';
  /** La etiqueta se imprimió con otro N: hay que reimprimirla. */
  etiquetaDesactualizada: boolean;
  usuario: string | null;
  fechaCreacion: string;
  lineas: LineaBultoDto[];
}
