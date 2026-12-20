export type EstadoPedido = 'CONFIRMADA' | 'EN_PREPARACION' | 'LISTO_PARA_EMPAQUE' | 'EMPACADA' | 'EN_RUTA' | 'ENTREGADA_PARCIAL' | 'ENTREGADA';

export type ModalidadEntrega = 'RUTA' | 'TIENDA' | 'TRANSPORTE';

export const ETIQUETAS_MODALIDAD: { [modalidad: string]: string } = {
  RUTA: 'Entrega en ruta',
  TIENDA: 'Recoge en tienda',
  TRANSPORTE: 'Envío por transporte ajeno'
};

/**
 * El nombre de la etapa según cómo se entrega: «En ruta» solo es cierto cuando sale con el piloto; si lo recoge el cliente está
 * «Listo para recoger» y si va por transporte ajeno, «Enviado por transporte».
 */
export function etiquetaEtapa(estado: string, modalidad?: string | null): string {
  if (estado === 'EN_RUTA' && modalidad === 'TIENDA') {
    return 'Listo para recoger';
  }
  if (estado === 'EN_RUTA' && modalidad === 'TRANSPORTE') {
    return 'Enviado por transporte';
  }
  return ETIQUETAS_ESTADO_PEDIDO[estado] || estado;
}

export const ETIQUETAS_ESTADO_PEDIDO: { [estado: string]: string } = {
  CONFIRMADA: 'Confirmado',
  EN_PREPARACION: 'En preparación',
  LISTO_PARA_EMPAQUE: 'Listo para empaque',
  EMPACADA: 'Empacado',
  EN_RUTA: 'En ruta',
  ENTREGADA_PARCIAL: 'Entrega parcial',
  ENTREGADA: 'Entregado'
};

/** Una fila de la lista de pedidos. Sin importes: la lista es operativa. */
export class PedidoDto {
  idProforma: number;
  noProforma: string;
  fechaEmision: Date;
  /** yyyy-MM-dd */
  fechaEntregaEstimada?: string | null;
  cliente: string;
  negocio?: string | null;
  idRuta?: number | null;
  ruta?: string | null;
  vendedor: string;
  estadoPedido: EstadoPedido;
  /** Cómo recibe el cliente el pedido; nulo se toma como por la ruta. */
  modalidadEntrega?: ModalidadEntrega | null;
  /** Nombre del transporte cuando la modalidad es TRANSPORTE. */
  transporte?: string | null;
  unidades: number;
  estadoAutorizacion?: 'PENDIENTE' | 'APROBADA' | 'RECHAZADA' | null;
  /** Autorización del crédito cuando el pedido pasa del límite del cliente. */
  creditoAutorizacion?: 'PENDIENTE' | 'APROBADA' | 'RECHAZADA' | null;
  /** Piloto asignado al cargar el pedido a ruta. */
  idRepartidor?: number | null;
  repartidor?: string | null;
}

export class PedidoEtapaDto {
  idEtapa: number;
  etapa: EstadoPedido;
  usuario: string;
  responsable?: string | null;
  motivo?: string | null;
  /** ISO local, sin zona. */
  fecha: string;
}

export class PedidoLineaDto {
  idDetalle: number;
  codigo: string;
  producto: string;
  cantidad: number;
  observacion?: string | null;
  cantidadEntregada: number;
  /** Lo que falta por entregar. */
  pendiente: number;
}

export class EntregaLineaDto {
  idDetalle: number;
  producto: string;
  cantidad: number;
}

/** Una entrega del pedido; la anulada se conserva. */
export class EntregaDto {
  idEntrega: number;
  /** yyyy-MM-dd: la fecha real de la entrega. */
  fechaEntrega: string;
  /** ISO local, sin zona: cuándo se registró. */
  fechaRegistro: string;
  usuario: string;
  entregadoPor?: string | null;
  idSucursal: number;
  sucursal: string;
  descontadoAMano: boolean;
  observaciones?: string | null;
  anulada: boolean;
  fechaAnulacion?: string | null;
  motivoAnulacion?: string | null;
  lineas: EntregaLineaDto[] = [];
}

/** Lo que se envía para registrar una entrega. */
export class EntregaSolicitudDto {
  idSucursal: number;
  fechaEntrega?: string | null;
  entregadoPor?: string | null;
  descontadoAMano = false;
  observaciones?: string | null;
  /** Entregar sin cobrar un pedido de contado: solo lo acepta el servidor si quien lo pide es administrador. */
  entregarSinPago?: boolean;
  lineas: Array<{ idDetalle: number; cantidad: number }> = [];
}

/** Un bulto (caja) del empaque del pedido. */
export class BultoPedidoDto {
  numero: number;
  total: number;
  unidades: number;
  contenido: string[];
}

export class PedidoDetalleDto {
  /** Tiene su empaque cerrado: se entrega tal como se empacó. */
  conEmpaque?: boolean;
  bultos?: BultoPedidoDto[];
  idProforma: number;
  noProforma: string;
  fechaEmision: Date;
  fechaEntregaEstimada?: string | null;
  cliente: string;
  negocio?: string | null;
  direccion?: string | null;
  contacto?: string | null;
  telefonoContacto?: string | null;
  ruta?: string | null;
  vendedor: string;
  estadoPedido: EstadoPedido;
  /** Cómo recibe el cliente el pedido; nulo se toma como por la ruta. */
  modalidadEntrega?: ModalidadEntrega | null;
  /** Nombre del transporte cuando la modalidad es TRANSPORTE. */
  transporte?: string | null;
  estadoAutorizacion?: 'PENDIENTE' | 'APROBADA' | 'RECHAZADA' | null;
  idRepartidor?: number | null;
  repartidor?: string | null;
  condicionPago?: 'CONTADO' | 'CREDITO' | null;
  /** PENDIENTE o RECHAZADA impiden preparar y entregar; nulo si el pedido cabe en el límite de crédito. */
  creditoAutorizacion?: 'PENDIENTE' | 'APROBADA' | 'RECHAZADA' | null;
  excesoCredito?: number | null;
  diasCredito?: number | null;
  observaciones?: string | null;
  /** Sucursal de la proforma: la que se propone para descontar el inventario. */
  idSucursal?: number | null;
  sucursal?: string | null;
  lineas: PedidoLineaDto[] = [];
  etapas: PedidoEtapaDto[] = [];
  entregas: EntregaDto[] = [];
}

export type CategoriaHistorial = 'CREACION' | 'EDICION' | 'AUTORIZACION' | 'ETAPA' | 'ENTREGA' | 'DEVOLUCION' | 'FACTURA' | 'RECIBO' | 'ANULACION';

/** Un hecho de la línea de tiempo de un pedido: quién hizo qué y cuándo. No lleva importes. */
export class HistorialEventoDto {
  fecha: string;
  categoria: CategoriaHistorial;
  titulo: string;
  usuario?: string | null;
  /** Nombre de quien lo hizo cuando no tiene usuario. */
  responsable?: string | null;
  motivo?: string | null;
  /** Texto largo opcional (por ejemplo, el antes y el después de una edición). */
  detalle?: string | null;
}
