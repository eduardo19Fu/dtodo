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
  totalDelDia: number;
  usuario: string | null;
  fechaCreacion: string;
  lineas: LineaBultoDto[];
}

export class LineaPendienteDto {
  idEmpaqueDetalle: number;
  idProforma: number;
  noProforma: string;
  codigo: string;
  producto: string;
  empacada: number;
  enBultos: number;
  pendiente: number;
  /** Lo que el usuario pone en el bulto que está armando; solo en la pantalla. */
  enEsteBulto?: number;
}

export class PendienteBultoDto {
  idCliente: number;
  cliente: string | null;
  lineas: LineaPendienteDto[];
  bultos: BultoDto[];
}

export class CrearBultoDto {
  lineas: Array<{ idEmpaqueDetalle: number; cantidad: number }>;
}
