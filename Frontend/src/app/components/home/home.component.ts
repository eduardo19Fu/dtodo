import { Component, OnDestroy, OnInit } from '@angular/core';
import { Observable, Subscription } from 'rxjs';
import { finalize } from 'rxjs/operators';

import { IndicadoresMesDto, VentaVendedorDto } from '../../dtos/indicadores-dto';
import { PedidoDto, EstadoPedido, etiquetaEtapa } from '../../dtos/pedido-dto';
import { ProductoDto } from '../../dtos/productoDto';
import { AuthService } from '../../services/auth.service';
import { DespachoBodegaService } from '../../services/despacho-bodega.service';
import { IndicadoresService } from '../../services/indicadores.service';
import { PedidoService } from '../../services/pedido.service';
import { ProductoService } from '../../services/producto.service';
import { crearGraficaEntregas, GraficaEntregas, PuntoEntrega } from './home-charts';
import { DashboardInventario, DashboardPersonal, ResumenDocumentos } from '../../dtos/dashboard-dto';
import { DashboardService } from '../../services/dashboard.service';

interface ResumenCartera {
  total: number;
  porVencer: number;
  vencido: number;
  clientesConVencido: number;
}

interface AccesoInicio {
  titulo: string;
  ruta: string;
  icono: string;
  clase: string;
  roles: string[];
}

@Component({
  selector: 'app-home',
  templateUrl: './home.component.html',
  styleUrls: ['./home.component.css']
})
export class HomeComponent implements OnInit, OnDestroy {
  readonly title = 'Inicio';
  readonly etiquetaEtapa = etiquetaEtapa;
  readonly accesos: AccesoInicio[] = [
    { titulo: 'Pedidos', ruta: '/pedidos/index', icono: 'fa-dolly', clase: 'access-orders',
      roles: ['ROLE_ADMIN', 'ROLE_BODEGA', 'ROLE_VENDEDOR', 'ROLE_REPARTIDOR'] },
    { titulo: 'Productos', ruta: '/productos/index', icono: 'fa-box-open', clase: 'access-products',
      roles: ['ROLE_ADMIN', 'ROLE_INVENTARIO', 'ROLE_COBRADOR', 'ROLE_VENDEDOR'] },
    { titulo: 'Proformas', ruta: '/proformas/index', icono: 'fa-file-alt', clase: 'access-quotes',
      roles: ['ROLE_ADMIN', 'ROLE_INVENTARIO', 'ROLE_COBRADOR', 'ROLE_VENDEDOR'] },
    { titulo: 'Ventas', ruta: '/facturas/index', icono: 'fa-file-invoice-dollar', clase: 'access-sales',
      roles: ['ROLE_ADMIN', 'ROLE_COBRADOR'] },
    { titulo: 'Cobranza', ruta: '/cobranza/index', icono: 'fa-hand-holding-usd', clase: 'access-collections',
      roles: ['ROLE_ADMIN', 'ROLE_COBRADOR'] },
    { titulo: 'Bodegas', ruta: '/bodegas/index', icono: 'fa-warehouse', clase: 'access-warehouses',
      roles: ['ROLE_ADMIN', 'ROLE_BODEGA'] },
    { titulo: 'Reportes', ruta: '/reportes', icono: 'fa-chart-bar', clase: 'access-reports',
      roles: ['ROLE_ADMIN', 'ROLE_INVENTARIO', 'ROLE_BODEGA'] }
  ];

  hoy = new Date();
  anio = this.hoy.getFullYear();
  mes = this.hoy.getMonth() + 1;
  fechaConsulta: Date;
  indicadores: IndicadoresMesDto = null;
  personal: DashboardPersonal = null;
  inventarioResumen: DashboardInventario = null;
  graficaPersonal: GraficaEntregas = null;
  tipoActividad: 'ventas' | 'proformas' = 'proformas';
  cartera: ResumenCartera = null;
  pedidos: PedidoDto[] = [];
  productos: Array<ProductoDto & { stockMinimo?: number }> = [];
  totalProductos = 0;
  despachosPendientes: number = null;
  cargando: { [seccion: string]: boolean } = {};
  errores: { [seccion: string]: boolean } = {};
  modoGrafica: 'diario' | 'acumulado' = 'diario';
  grafica: GraficaEntregas = null;
  puntoActivo: PuntoEntrega = null;
  readonly etapas: Array<{ codigo: EstadoPedido; nombre: string; color: string }> = [
    { codigo: 'CONFIRMADA', nombre: 'Confirmados', color: '#a7cadc' },
    { codigo: 'EN_PREPARACION', nombre: 'Preparación', color: '#67a8ca' },
    { codigo: 'LISTO_PARA_EMPAQUE', nombre: 'Por empacar', color: '#4293bc' },
    { codigo: 'EMPACADA', nombre: 'Empacados', color: '#2783b7' },
    { codigo: 'EN_RUTA', nombre: 'En entrega', color: '#1c688f' },
    { codigo: 'ENTREGADA_PARCIAL', nombre: 'Parciales', color: '#c78a36' }
  ];
  private readonly suscripciones = new Subscription();

  constructor(
    public auth: AuthService,
    private indicadoresService: IndicadoresService,
    private pedidoService: PedidoService,
    private despachoService: DespachoBodegaService,
    private productoService: ProductoService,
    private dashboardService: DashboardService
  ) { }

  ngOnInit(): void {
    this.actualizar();
  }

  ngOnDestroy(): void {
    this.suscripciones.unsubscribe();
  }

  get esAdmin(): boolean { return this.auth.hasRole('ROLE_ADMIN'); }
  get puedeVerPedidos(): boolean { return this.tieneRol(['ROLE_ADMIN', 'ROLE_BODEGA', 'ROLE_VENDEDOR', 'ROLE_REPARTIDOR']); }
  get puedeVerCartera(): boolean { return this.esAdmin; }
  get puedeCrearVenta(): boolean { return this.tieneRol(['ROLE_ADMIN', 'ROLE_COBRADOR']); }
  get puedeVerInventario(): boolean { return this.tieneRol(['ROLE_ADMIN', 'ROLE_INVENTARIO']); }
  get puedeVerPersonal(): boolean { return !this.esAdmin && this.tieneRol(['ROLE_COBRADOR', 'ROLE_VENDEDOR']); }
  get puedeVerVentasPropias(): boolean { return this.auth.hasRole('ROLE_COBRADOR'); }
  get puedeCambiarPeriodo(): boolean { return this.esAdmin || this.puedeVerPersonal; }
  get esRepartidorAcotado(): boolean {
    return this.auth.hasRole('ROLE_REPARTIDOR') && !this.tieneRol([
      'ROLE_ADMIN', 'ROLE_BODEGA', 'ROLE_VENDEDOR', 'ROLE_COBRADOR', 'ROLE_INVENTARIO'
    ]);
  }
  get tituloDashboard(): string {
    if (this.esAdmin) { return 'Resumen del negocio'; }
    if (this.puedeVerPersonal) { return 'Mi actividad comercial'; }
    if (this.puedeVerBodega) { return 'Operación de bodega'; }
    if (this.puedeVerInventario) { return 'Inventario de sucursal'; }
    if (this.puedeVerPedidos) { return 'Mis entregas'; }
    return 'Inicio';
  }
  get alcancePedidos(): string {
    if (this.esRepartidorAcotado) { return 'Solo pedidos asignados a tu usuario'; }
    return this.auth.hasRole('ROLE_VENDEDOR') && !this.tieneRol(['ROLE_ADMIN', 'ROLE_COBRADOR', 'ROLE_INVENTARIO'])
      ? 'Solo pedidos creados por tu usuario' : 'Pedidos pendientes · situación actual';
  }
  get puedeVerBodega(): boolean { return this.tieneRol(['ROLE_ADMIN', 'ROLE_BODEGA']); }
  get actualizando(): boolean { return Object.keys(this.cargando).some(clave => this.cargando[clave]); }
  get accesosVisibles(): AccesoInicio[] { return this.accesos.filter(acceso => this.tieneRol(acceso.roles)); }

  get etiquetaFecha(): string {
    return this.hoy.toLocaleDateString('es-GT', { day: 'numeric', month: 'long', year: 'numeric' });
  }

  get etiquetaMes(): string {
    return new Date(this.anio, this.mes - 1, 1).toLocaleDateString('es-GT', { month: 'long', year: 'numeric' });
  }

  get esMesActual(): boolean { return this.anio === this.hoy.getFullYear() && this.mes === this.hoy.getMonth() + 1; }
  get puedeRetroceder(): boolean { return this.anio > 2020 || this.mes > 1; }

  actualizar(): void {
    if (this.actualizando) { return; }
    this.hoy = new Date();
    this.fechaConsulta = this.hoy;
    if (this.esAdmin) {
      this.cargarComercial();
    } else if (this.puedeVerPersonal) {
      this.cargarPersonal();
    }
    if (this.puedeVerPedidos) {
      this.pedidos = [];
      this.consultar('pedidos', this.pedidoService.listar(), datos => {
        this.pedidos = datos.filter(pedido => pedido.estadoPedido !== 'ENTREGADA');
      });
    }
    if (this.puedeVerBodega) {
      this.despachosPendientes = null;
      this.consultar('bodega', this.despachoService.getTotalPendientes(), total => this.despachosPendientes = total);
    }
    if (this.esAdmin) {
      this.productos = [];
      this.consultar('inventario', this.productoService.getProductosDtoPaginados(0, 5, 'stock', 'asc'), pagina => {
        this.productos = pagina.content;
        this.totalProductos = pagina.totalElements;
      });
    } else if (this.puedeVerInventario) {
      this.inventarioResumen = null;
      this.productos = [];
      this.consultar('inventario', this.dashboardService.inventario(), datos => {
        this.inventarioResumen = datos;
        this.totalProductos = datos.productos;
        this.productos = datos.menorExistencia.map(p => ({ codProducto: p.codProducto, nombre: p.nombreProducto,
          stock: p.stock, stockMinimo: p.stockMinimo } as ProductoDto & { stockMinimo?: number }));
      });
    }
  }

  cambiarMes(delta: number): void {
    if (!this.puedeCambiarPeriodo || this.actualizando || Math.abs(delta) !== 1
      || (delta < 0 && !this.puedeRetroceder) || (delta > 0 && this.esMesActual)) {
      return;
    }
    const fecha = new Date(this.anio, this.mes - 1 + delta, 1);
    this.anio = fecha.getFullYear();
    this.mes = fecha.getMonth() + 1;
    if (this.esAdmin) { this.cargarComercial(); } else { this.cargarPersonal(); }
  }

  get resumenActividad(): ResumenDocumentos | null { return this.personal?.[this.tipoActividad] || null; }

  get documentosPersonales(): Array<{ titulo: string; ruta: string; resumen: ResumenDocumentos }> {
    if (!this.personal) { return []; }
    const documentos = [{ titulo: 'Mis proformas recientes', ruta: '/proformas/index', resumen: this.personal.proformas }];
    if (this.puedeVerVentasPropias && this.personal.ventas) {
      documentos.unshift({ titulo: 'Mis ventas recientes', ruta: '/facturas/index', resumen: this.personal.ventas });
    }
    return documentos;
  }

  get unidadesPendientes(): number { return this.pedidos.reduce((total, pedido) => total + (pedido.unidades || 0), 0); }

  cambiarActividad(tipo: 'ventas' | 'proformas'): void {
    if (tipo === 'ventas' && !this.puedeVerVentasPropias) { return; }
    this.tipoActividad = tipo;
    this.construirGraficaPersonal();
  }

  private cargarPersonal(): void {
    this.personal = null;
    this.graficaPersonal = null;
    this.consultar('personal', this.dashboardService.personal(this.anio, this.mes), datos => {
      this.personal = datos;
      if (!datos.ventas) { this.tipoActividad = 'proformas'; }
      this.construirGraficaPersonal();
    });
  }

  private construirGraficaPersonal(): void {
    const resumen = this.resumenActividad;
    if (!resumen) { this.graficaPersonal = null; return; }
    const dias = this.esMesActual ? this.hoy.getDate() : new Date(this.anio, this.mes, 0).getDate();
    this.graficaPersonal = crearGraficaEntregas(Array.from({ length: dias }, (_, indice) => {
      const dia = indice + 1;
      const actividad = resumen.actividad.find(a => a.dia === dia);
      return { fecha: `${this.anio}-${String(this.mes).padStart(2, '0')}-${String(dia).padStart(2, '0')}`,
        importe: actividad ? actividad.cantidad : 0 };
    }), false);
    this.graficaPersonal.marcas = this.graficaPersonal.marcas.filter(marca => Number.isInteger(marca.valor));
  }

  get vendedores(): VentaVendedorDto[] {
    return this.indicadores ? this.indicadores.vendedores.slice().sort((a, b) => b.neto - a.neto).slice(0, 5) : [];
  }

  get variacion(): number | null {
    if (!this.indicadores || !(this.indicadores.netoMesAnterior > 0)) { return null; }
    return (this.indicadores.totalNeto - this.indicadores.netoMesAnterior) / this.indicadores.netoMesAnterior * 100;
  }

  anchoVenta(valor: number): number {
    if (!this.indicadores) { return 0; }
    const maximo = Math.max(0, this.indicadores.totalNeto, this.indicadores.netoMesAnterior);
    return maximo > 0 ? Math.max(0, Math.min(100, valor / maximo * 100)) : 0;
  }

  get porcentajeVencido(): number {
    return this.cartera && this.cartera.total > 0 ? Math.max(0, Math.min(100, this.cartera.vencido / this.cartera.total * 100)) : 0;
  }

  cambiarGrafica(modo: 'diario' | 'acumulado'): void {
    this.modoGrafica = modo;
    this.construirGrafica();
  }

  construirGrafica(): void {
    this.grafica = crearGraficaEntregas(this.indicadores?.entregasDiarias, this.modoGrafica === 'acumulado');
    this.puntoActivo = null;
  }

  seleccionarPunto(punto: PuntoEntrega): void { this.puntoActivo = punto; }

  get hayEntregasDiarias(): boolean { return !!this.grafica?.puntos.some(punto => punto.valor > 0); }

  get etapasConCantidad(): Array<{ codigo: EstadoPedido; nombre: string; color: string; cantidad: number; altura: number }> {
    const cantidades = this.etapas.map(etapa => this.pedidos.filter(pedido => pedido.estadoPedido === etapa.codigo).length);
    const maximo = Math.max(1, ...cantidades);
    return this.etapas.map((etapa, indice) => ({ ...etapa, cantidad: cantidades[indice], altura: cantidades[indice] / maximo * 100 }));
  }

  get anchoVendedorMaximo(): number { return Math.max(1, ...this.vendedores.map(vendedor => Math.abs(vendedor.neto))); }

  anchoVendedor(valor: number): number { return Math.min(100, Math.abs(valor) / this.anchoVendedorMaximo * 100); }

  get porcentajePuntual(): number | null {
    const valor = this.indicadores?.porcentajeATiempo;
    return valor === null || valor === undefined ? null : Math.max(0, Math.min(100, Number(valor)));
  }

  get colorPuntualidad(): string {
    return this.porcentajePuntual === null ? '#cbd6df' : this.porcentajePuntual >= 90 ? '#25826f'
      : this.porcentajePuntual >= 70 ? '#bd852f' : '#bf5d55';
  }

  formatoEje(valor: number): string {
    return Math.abs(valor) >= 1000000 ? `Q${(valor / 1000000).toLocaleString('es-GT', { maximumFractionDigits: 1 })} M`
      : Math.abs(valor) >= 1000 ? `Q${(valor / 1000).toLocaleString('es-GT', { maximumFractionDigits: 1 })} mil`
      : `Q${valor.toLocaleString('es-GT', { maximumFractionDigits: 0 })}`;
  }

  get fechaHoy(): string {
    return `${this.hoy.getFullYear()}-${String(this.hoy.getMonth() + 1).padStart(2, '0')}-${String(this.hoy.getDate()).padStart(2, '0')}`;
  }

  estaAtrasado(pedido: PedidoDto): boolean {
    return !!pedido.fechaEntregaEstimada && pedido.fechaEntregaEstimada < this.fechaHoy;
  }

  get pedidosAtrasados(): number { return this.pedidos.filter(pedido => this.estaAtrasado(pedido)).length; }
  get pedidosParaHoy(): number { return this.pedidos.filter(pedido => pedido.fechaEntregaEstimada === this.fechaHoy).length; }
  get pedidosBloqueados(): number {
    return this.pedidos.filter(pedido => pedido.estadoAutorizacion === 'PENDIENTE' || pedido.creditoAutorizacion === 'PENDIENTE').length;
  }

  get proximasEntregas(): PedidoDto[] {
    return this.pedidos.slice().sort((a, b) => {
      const diferencia = (a.fechaEntregaEstimada || '9999').localeCompare(b.fechaEntregaEstimada || '9999');
      return diferencia || a.idProforma - b.idProforma;
    }).slice(0, 6);
  }

  private tieneRol(roles: string[]): boolean { return roles.some(rol => this.auth.hasRole(rol)); }

  private cargarComercial(): void {
    this.indicadores = null;
    this.cartera = null;
    this.grafica = null;
    this.puntoActivo = null;
    this.consultar('comercial', this.indicadoresService.mes(this.anio, this.mes), datos => {
      this.indicadores = datos;
      this.cartera = datos.cuentasPorCobrar;
      this.construirGrafica();
    });
  }

  private consultar<T>(seccion: string, consulta: Observable<T>, recibir: (valor: T) => void): void {
    this.cargando[seccion] = true;
    this.errores[seccion] = false;
    this.suscripciones.add(consulta.pipe(finalize(() => this.cargando[seccion] = false)).subscribe(recibir, () => {
      this.errores[seccion] = true;
    }));
  }
}
