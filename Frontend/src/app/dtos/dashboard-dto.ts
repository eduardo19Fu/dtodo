export interface ActividadDashboard {
  dia: number;
  cantidad: number;
  total: number;
}

export interface DocumentoDashboard {
  id: number;
  numero: string;
  fecha: string;
  cliente: string;
  estado: string;
  total: number;
}

export interface ResumenDocumentos {
  cantidad: number;
  total: number;
  actividad: ActividadDashboard[];
  recientes: DocumentoDashboard[];
}

export interface DashboardPersonal {
  anio: number;
  mes: number;
  ventas: ResumenDocumentos | null;
  proformas: ResumenDocumentos;
}

export interface DashboardInventario {
  productos: number;
  sinExistencia: number;
  bajoMinimo: number;
  menorExistencia: Array<{ codProducto: string; nombreProducto: string; stock: number; stockMinimo: number }>;
}
