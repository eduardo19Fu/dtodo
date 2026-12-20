export type MotivoFaltante = 'SIN_EXISTENCIA' | 'DANADO' | 'NO_ENCONTRADO' | 'OTRO';

export const ETIQUETAS_MOTIVO_FALTANTE: Record<MotivoFaltante, string> = {
  SIN_EXISTENCIA: 'Sin existencia',
  DANADO: 'Dañado',
  NO_ENCONTRADO: 'No se encontró',
  OTRO: 'Otro'
};

export class LineaEmpaqueDto {
  idEmpaqueDetalle: number;
  idDetalle: number;
  idProducto: number;
  codigo: string;
  producto: string;
  cantidadPedida: number;
  cantidadEmpacada: number;
  motivoFaltante: MotivoFaltante | null;
  observacionFaltante: string | null;
  lineaEliminada: boolean;
  observacion: string | null;
  /** Existencia actual en la sucursal; solo viene mientras el empaque está abierto. */
  existenciaSucursal?: number | null;
}

import { BultoDto } from './bulto-dto';

export class EmpaqueDto {
  idEmpaque: number;
  idProforma: number;
  noProforma: string;
  idCliente: number;
  cliente: string;
  ruta: string | null;
  modalidadEntrega: string | null;
  estadoPedido: string;
  /** ABIERTO o CERRADO. */
  estado: 'ABIERTO' | 'CERRADO';
  sucursal: string | null;
  totalPedido: number;
  usuarioAbre: string | null;
  fechaApertura: string;
  usuarioCierra: string | null;
  fechaCierre: string | null;
  motivoReapertura: string | null;
  /** Cuántas cajas se calcula que tendrá el pedido (el N de «Bulto n de N»). */
  cajasEstimadas: number | null;
  /** Los bultos del empaque (abierto y cerrados), en orden. */
  bultos: BultoDto[];
  /** El bulto que acaba de cerrar la última operación, para imprimir su etiqueta. */
  bultoCerrado: number | null;
  lineas: LineaEmpaqueDto[];
}

/** Lo que bodega cuenta: la cantidad empacada de cada línea y, si falta, el motivo. */
export class CuentaEmpaqueDto {
  lineas: Array<{
    idEmpaqueDetalle: number;
    cantidadEmpacada: number;
    motivoFaltante: MotivoFaltante | null;
    observacionFaltante: string | null;
  }>;
}

export class NoDespachadoDto {
  idEmpaque: number;
  idProforma: number;
  noProforma: string;
  idCliente: number;
  cliente: string;
  ruta: string | null;
  codigo: string;
  producto: string;
  cantidadPedida: number;
  cantidadEmpacada: number;
  faltante: number;
  motivo: MotivoFaltante;
  observacion: string | null;
  fechaCierre: string;
  sucursal: string | null;
}
