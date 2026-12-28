export type EstadoConteo = 'ABIERTO' | 'EN_REVISION' | 'APROBADO' | 'ANULADO';
export type TipoUbicacionConteo = 'SUCURSAL' | 'BODEGA';
export type AlcanceConteo = 'TODO' | 'CATEGORIA' | 'MARCA' | 'PRODUCTOS';

export const ETIQUETAS_ESTADO_CONTEO: Record<EstadoConteo, string> = {
  ABIERTO: 'Abierto',
  EN_REVISION: 'En revisión',
  APROBADO: 'Aprobado',
  ANULADO: 'Anulado'
};

export const CLASES_ESTADO_CONTEO: Record<EstadoConteo, string> = {
  ABIERTO: 'listing-status-info',
  EN_REVISION: 'listing-status-warning',
  APROBADO: 'listing-status-success',
  ANULADO: 'listing-status-danger'
};

export interface Conteo {
  idConteo: number;
  tipoUbicacion: TipoUbicacionConteo;
  ubicacion: string;
  estado: EstadoConteo;
  alcance: AlcanceConteo;
  descripcionAlcance: string;
  fechaCorte: string;
  fechaCierre: string;
  usuarioAbre: string;
  usuarioCierra: string;
  observaciones: string;
  totalLineas: number;
  lineasContadas: number;
}

export interface AbrirConteo {
  tipoUbicacion: TipoUbicacionConteo;
  idUbicacion: number;
  alcance: AlcanceConteo;
  idReferencia?: number;
  codigos?: string[];
  observaciones?: string;
}

export interface LineaConteo {
  idProducto: number;
  codigo: string;
  nombre: string;
  cantidadContada: number;
  fechaConteo: string;
  contadoPor: string;
  /** Solo en pantalla: cantidad escrita y todavía sin guardar. */
  captura?: number;
}

export interface DiferenciaConteo {
  idProducto: number;
  codigo: string;
  nombre: string;
  existenciaCorte: number;
  existenciaAlContar: number;
  cantidadContada: number;
  diferencia: number;
  costoUnitario: number;
}

export interface ResumenConteo {
  faltanteUnidades: number;
  faltanteCosto: number;
  sobranteUnidades: number;
  sobranteCosto: number;
  noContados: number;
}
