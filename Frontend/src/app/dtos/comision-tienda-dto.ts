/** Un beneficiario (colaborador o vendedor de ruta) con lo que suma en el trimestre. */
export class FilaTiendaDto {
  idUsuario: number;
  nombre: string;
  rol: 'COLABORADOR' | 'VENDEDOR_RUTA';
  facturado: number;
  notasCredito: number;
  base: number;
  comision: number;
  documentos: number;
}

/** Una factura (suma) o una nota de crédito (resta) que cuenta para un beneficiario. */
export class DetalleTiendaDto {
  idUsuario: number;
  beneficiario: string;
  rol: 'COLABORADOR' | 'VENDEDOR_RUTA';
  tipo: 'FACTURA' | 'NOTA_CREDITO';
  documento: string;
  fecha: string;
  cliente: string;
  monto: number;
  comision: number;
}

export class ComisionTiendaDto {
  anio: number;
  trimestre: number;
  desde: string;
  hasta: string;
  porcentaje: number;
  trimestreTerminado: boolean;
  liquidado: boolean;
  fechaLiquidacion: string | null;
  liquidadoPor: string | null;
  filas: FilaTiendaDto[];
  detalle: DetalleTiendaDto[];
  totalFacturado: number;
  totalNotasCredito: number;
  totalComision: number;
}

export class ColaboradorTiendaDto {
  idUsuario: number;
  nombre: string;
  usuario: string;
  activo: boolean;
}

export class CambioPorcentajeTiendaDto {
  porcentaje: number;
  usuario: string;
  motivo: string | null;
  fecha: string;
}

export class ConfigComisionTiendaDto {
  porcentaje: number;
  historial: CambioPorcentajeTiendaDto[];
}
