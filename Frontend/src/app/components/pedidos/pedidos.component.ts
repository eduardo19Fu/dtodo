import { Component, OnInit, HostListener } from '@angular/core';
import { Observable } from 'rxjs';

import {
  CategoriaHistorial, EntregaDto, EntregaSolicitudDto, EstadoPedido, ETIQUETAS_ESTADO_PEDIDO, ETIQUETAS_MODALIDAD, etiquetaEtapa, HistorialEventoDto, PedidoDetalleDto,
  PedidoDto
} from '../../dtos/pedido-dto';
import { ReporteSelectorOpcionDto } from '../../dtos/reporte-selector-opcion-dto';
import { AuthService } from '../../services/auth.service';
import { PedidoService } from '../../services/pedido.service';
import { SaldoService } from '../../services/saldo.service';
import { PedidoSaldoDto } from '../../dtos/saldo-dto';

import { dialogo, escaparHtml } from '../../shared/dialogo-swal';
import Swal from 'sweetalert2';

interface GrupoRuta {
  idRuta: number | null;
  ruta: string;
  pedidos: PedidoDto[];
  unidades: number;
}

/** Texto del botón que avanza cada etapa, y a cuál pasa. */
const ACCION_AVANCE: { [estado: string]: string } = {
  CONFIRMADA: 'Iniciar picking',
  EN_PREPARACION: 'Marcar listo para empaque',
  LISTO_PARA_EMPAQUE: 'Marcar empacado',
  EMPACADA: 'Cargar y salir a ruta'
};

/**
 * Pedidos mayoristas por entregar, agrupados por ruta. Bodega y el administrador avanzan las etapas e imprimen los
 * documentos; el vendedor ve solo los suyos. La entrega que descuenta inventario no está en esta pantalla todavía.
 */
@Component({
  selector: 'app-pedidos',
  templateUrl: './pedidos.component.html',
  styleUrls: ['./pedidos.component.css', '../shared/management-page.css']
})
export class PedidosComponent implements OnInit {

  title = 'Pedidos';
  pedidos: PedidoDto[] = [];
  cargando = false;
  errorCarga = false;
  estado: EstadoPedido | '' = '';
  idRuta: number | '' = '';
  fechaInicio = '';
  fechaFin = '';
  /** Pedido con una acción en curso, para bloquear sus botones y evitar un doble clic. */
  procesando: number = null;
  detalle: PedidoDetalleDto = null;
  cargandoDetalle = false;
  /** Se está generando un PDF (picking, empaque o nota de envío): no se pide otro hasta que termine. */
  generandoPdf = false;
  /** Paginación de las líneas del detalle (el servidor las manda todas; se reparten en el cliente). */
  paginaLineas = 0;
  tamanoPaginaLineas = 10;
  readonly opcionesTamanoPagina = [5, 10, 15, 25];

  /** Formulario de entrega abierto sobre el detalle. */
  registrandoEntrega = false;
  guardandoEntrega = false;
  errorEntrega = '';
  sucursales: ReporteSelectorOpcionDto[] = [];
  entrega = { idSucursal: null as number, fechaEntrega: '', entregadoPor: '', descontadoAMano: false, observaciones: '',
    entregarSinPago: false };
  /** Cantidad a entregar por línea, por idDetalle. */
  cantidades: { [idDetalle: number]: number } = {};
  private abrirEntregaAlCargar = false;
  private sucursalesCargadas = false;

  readonly estados: Array<{ codigo: EstadoPedido | ''; nombre: string }> = [
    { codigo: '', nombre: 'Por entregar' },
    { codigo: 'CONFIRMADA', nombre: ETIQUETAS_ESTADO_PEDIDO.CONFIRMADA },
    { codigo: 'EN_PREPARACION', nombre: ETIQUETAS_ESTADO_PEDIDO.EN_PREPARACION },
    { codigo: 'LISTO_PARA_EMPAQUE', nombre: ETIQUETAS_ESTADO_PEDIDO.LISTO_PARA_EMPAQUE },
    { codigo: 'EMPACADA', nombre: ETIQUETAS_ESTADO_PEDIDO.EMPACADA },
    { codigo: 'EN_RUTA', nombre: ETIQUETAS_ESTADO_PEDIDO.EN_RUTA },
    { codigo: 'ENTREGADA_PARCIAL', nombre: ETIQUETAS_ESTADO_PEDIDO.ENTREGADA_PARCIAL },
    { codigo: 'ENTREGADA', nombre: ETIQUETAS_ESTADO_PEDIDO.ENTREGADA }
  ];

  /** El repartidor solo ve lo que está en ruta o con entrega parcial; los pedidos entregados no le aplican. */
  /** El nombre de la etapa elegida, para el rótulo de la tarjeta de filtros. */
  get opcionActual(): string {
    const opcion = this.opcionesEstado.find(o => o.codigo === this.estado);
    return opcion ? opcion.nombre : 'Todas las etapas';
  }

  get opcionesEstado(): Array<{ codigo: EstadoPedido | ''; nombre: string }> {
    return this.esRepartidor ? this.estados.filter(opcion => opcion.codigo !== 'ENTREGADA') : this.estados;
  }

  /** Línea de tiempo del pedido abierto; se carga al abrirla. */
  historial: HistorialEventoDto[] = null;
  historialAbierto = false;
  cargandoHistorial = false;
  errorHistorial = false;

  /** Cómo va el cobro del pedido abierto; solo lo consultan quienes pueden ver dinero. */
  cobro: PedidoSaldoDto = null;

  constructor(private pedidoService: PedidoService, public auth: AuthService, private saldoService: SaldoService) { }

  /** Administrador, cobrador y vendedor ven el cobro; bodega y el repartidor no ven dinero. */
  get puedeVerCobro(): boolean {
    return this.auth.hasRole('ROLE_ADMIN') || this.auth.hasRole('ROLE_COBRADOR') || this.auth.hasRole('ROLE_VENDEDOR');
  }

  /** Lo que falta cobrar para poder entregar (solo en un pedido de contado). */
  get faltaCobrar(): number {
    if (!this.cobro || this.cobro.condicionPago !== 'CONTADO') {
      return 0;
    }
    return Math.max(0, Math.round((Number(this.cobro.entregado) - Number(this.cobro.cobrado)) * 100) / 100);
  }

  private cargarCobro(detalle: PedidoDetalleDto): void {
    this.cobro = null;
    if (!this.puedeVerCobro) {
      return;
    }
    this.saldoService.pedido(detalle.idProforma).subscribe(cobro => this.cobro = cobro, () => this.cobro = null);
  }

  ngOnInit(): void {
    this.cargar();
  }

  /** Bodega y el administrador operan las etapas; el vendedor solo consulta. */
  get puedeOperar(): boolean {
    return this.auth.hasRole('ROLE_ADMIN') || this.auth.hasRole('ROLE_BODEGA');
  }

  /** Un repartidor ve solo sus pedidos y registra la entrega con lo mínimo: no decide sobre el inventario. */
  get esRepartidor(): boolean {
    return this.auth.esRepartidor();
  }

  get esAdmin(): boolean {
    return this.auth.hasRole('ROLE_ADMIN');
  }

  cargar(): void {
    this.cargando = true;
    this.errorCarga = false;
    this.pedidoService.listar(this.estado, this.fechaInicio, this.fechaFin).subscribe(pedidos => {
      this.pedidos = pedidos;
      this.cargando = false;
      if (this.idRuta !== '' && !this.rutas.some(ruta => ruta.idRuta === this.idRuta)) {
        this.idRuta = '';
      }
    }, () => {
      this.cargando = false;
      this.errorCarga = true;
    });
  }

  /** Rutas de los pedidos cargados, para el filtro. */
  get rutas(): Array<{ idRuta: number; nombre: string }> {
    const vistas = new Map<number, string>();
    this.pedidos.filter(pedido => pedido.idRuta).forEach(pedido => vistas.set(pedido.idRuta, pedido.ruta));
    return Array.from(vistas, ([idRuta, nombre]) => ({ idRuta, nombre })).sort((a, b) => a.nombre.localeCompare(b.nombre));
  }

  /** Los pedidos de la ruta elegida, agrupados por ruta con su total de unidades. */
  get grupos(): GrupoRuta[] {
    const porRuta = new Map<string, GrupoRuta>();
    this.pedidos
      .filter(pedido => this.idRuta === '' || pedido.idRuta === this.idRuta)
      .forEach(pedido => {
        const clave = String(pedido.idRuta);
        if (!porRuta.has(clave)) {
          porRuta.set(clave, { idRuta: pedido.idRuta || null, ruta: pedido.ruta || 'Sin ruta', pedidos: [], unidades: 0 });
        }
        const grupo = porRuta.get(clave);
        grupo.pedidos.push(pedido);
        grupo.unidades += Number(pedido.unidades) || 0;
      });
    return Array.from(porRuta.values());
  }

  /**
   * `grupos` y `rutas` se calculan en cada ciclo y devuelven objetos nuevos: sin trackBy Angular reconstruiría toda la
   * tabla cada vez que algo dispara la detección de cambios (por ejemplo, el hover de un tooltip), y el botón bajo el
   * cursor se reemplazaría antes de recibir el clic.
   */
  trackGrupo(_indice: number, grupo: GrupoRuta): string {
    return String(grupo.idRuta);
  }

  trackPedido(_indice: number, pedido: PedidoDto): number {
    return pedido.idProforma;
  }

  trackRuta(_indice: number, ruta: { idRuta: number }): number {
    return ruta.idRuta;
  }

  // ------------------------------------------------------------ rutas plegables

  /** Apertura que el usuario eligió a mano; mientras no toque una ruta, manda la apertura por defecto. */
  private aperturaManual = new Map<string, boolean>();

  private claveGrupo(grupo: GrupoRuta): string {
    return String(grupo.idRuta);
  }

  /** Por defecto solo se abre la primera ruta; las demás quedan contraídas hasta que el usuario las abra. */
  private abiertoPorDefecto(grupo: GrupoRuta, todos: GrupoRuta[]): boolean {
    return todos.length > 0 && this.claveGrupo(todos[0]) === this.claveGrupo(grupo);
  }

  estaAbierto(grupo: GrupoRuta): boolean {
    const manual = this.aperturaManual.get(this.claveGrupo(grupo));
    return manual !== undefined ? manual : this.abiertoPorDefecto(grupo, this.grupos);
  }

  alternarGrupo(grupo: GrupoRuta): void {
    this.aperturaManual.set(this.claveGrupo(grupo), !this.estaAbierto(grupo));
  }

  expandirTodo(): void {
    this.grupos.forEach(grupo => this.aperturaManual.set(this.claveGrupo(grupo), true));
  }

  plegarTodo(): void {
    this.grupos.forEach(grupo => this.aperturaManual.set(this.claveGrupo(grupo), false));
  }

  /** Al pulsar Enter o espacio sobre el encabezado, no sobre un botón que lleve dentro. */
  alTeclaEncabezado(evento: Event, grupo: GrupoRuta): void {
    if (evento.target === evento.currentTarget) {
      evento.preventDefault();
      this.alternarGrupo(grupo);
    }
  }

  private tienePorCargar(grupo: GrupoRuta): boolean {
    return grupo.pedidos.some(pedido => pedido.estadoPedido === 'EMPACADA');
  }

  /** La ruta tiene algo para su nota de envío: pedidos empacados por cargar o ya en ruta. */
  tieneNotaEnvio(grupo: GrupoRuta): boolean {
    return !!grupo.idRuta && grupo.pedidos.some(pedido => pedido.estadoPedido === 'EMPACADA' || pedido.estadoPedido === 'EN_RUTA');
  }

  /** Cantidad de rutas con nota de envío, para el botón que las imprime todas. */
  get rutasConNotaEnvio(): number {
    return this.grupos.filter(grupo => this.tieneNotaEnvio(grupo)).length;
  }

  /** Cuántos pedidos hay en cada etapa de la ruta, en el orden del flujo, para los chips del encabezado. */
  resumenEtapas(grupo: GrupoRuta): Array<{ estado: string; cantidad: number; texto: string }> {
    const orden = ['CONFIRMADA', 'EN_PREPARACION', 'LISTO_PARA_EMPAQUE', 'EMPACADA', 'EN_RUTA', 'ENTREGADA_PARCIAL', 'ENTREGADA'];
    return orden
      .map(estado => ({ estado, cantidad: grupo.pedidos.filter(pedido => pedido.estadoPedido === estado).length }))
      .filter(etapa => etapa.cantidad > 0)
      .map(etapa => ({ ...etapa, texto: `${etapa.cantidad} ${this.etiquetaEstado(etapa.estado).toLowerCase()}` }));
  }

  imprimirNotasDeEnvio(): void {
    this.abrirPdf(() => this.pedidoService.notaEnvioTodas(), 'Generando notas de envío', 'Preparando las rutas con pedidos por cargar...');
  }

  /** El nombre de la etapa; si el pedido no va por la ruta, «En ruta» se dice según cómo se entrega. */
  etiquetaEstado(estado: string, modalidad?: string | null): string {
    return etiquetaEtapa(estado, modalidad);
  }

  /** Solo lo que sale por la ruta lleva piloto y entra a la nota de envío. */
  llevaPiloto(pedido: { modalidadEntrega?: string | null }): boolean {
    return !pedido.modalidadEntrega || pedido.modalidadEntrega === 'RUTA';
  }

  etiquetaModalidad(modalidad?: string | null): string {
    return (modalidad && ETIQUETAS_MODALIDAD[modalidad]) || '';
  }

  textoAvance(pedido: PedidoDto): string {
    if (pedido.estadoPedido === 'EMPACADA' && pedido.modalidadEntrega === 'TIENDA') {
      return 'Dejar listo para recoger';
    }
    if (pedido.estadoPedido === 'EMPACADA' && pedido.modalidadEntrega === 'TRANSPORTE') {
      return 'Enviar por transporte';
    }
    return ACCION_AVANCE[pedido.estadoPedido] || '';
  }

  /** Datos del pedido que se muestran dentro de los diálogos, para confirmar que es el pedido correcto. */
  private resumenPedido(pedido: PedidoDto): string {
    return `<div class="app-dialog-resumen">
      <div class="ancho"><span>Cliente</span><strong>${escaparHtml(pedido.negocio || pedido.cliente)}</strong></div>
      <div><span>Ruta</span><strong>${escaparHtml(pedido.ruta || 'Sin ruta')}</strong></div>
      <div><span>Unidades</span><strong>${Number(pedido.unidades) || 0}</strong></div>
      <div><span>Etapa actual</span><strong>${escaparHtml(this.etiquetaEstado(pedido.estadoPedido, pedido.modalidadEntrega))}</strong></div>
      <div><span>Vendedor</span><strong>${escaparHtml(pedido.vendedor)}</strong></div>
    </div>`;
  }

  /** Puede avanzar si bodega lo opera, tiene una etapa siguiente y su descuento no está pendiente ni rechazado. */
  puedeAvanzar(pedido: PedidoDto): boolean {
    // «Listo para empaque» ya no avanza con un botón: bodega empaca el pedido en su pantalla, que lo deja «Empacado».
    return this.puedeOperar && !!ACCION_AVANCE[pedido.estadoPedido] && pedido.estadoPedido !== 'LISTO_PARA_EMPAQUE'
      && !this.bloqueadoPorAutorizacion(pedido);
  }

  /** Bodega empaca el pedido (cuenta lo que empaca y cierra) cuando está listo para empaque. */
  puedeEmpacar(pedido: PedidoDto): boolean {
    return this.puedeOperar && pedido.estadoPedido === 'LISTO_PARA_EMPAQUE' && !this.bloqueadoPorAutorizacion(pedido);
  }

  /** Un pedido ya empacado conserva el enlace a su empaque (donde el administrador puede reabrirlo). */
  puedeVerEmpaque(pedido: PedidoDto): boolean {
    return this.puedeOperar && pedido.estadoPedido === 'EMPACADA';
  }

  /** Un descuento o un crédito sin autorizar (pendiente o rechazado) impide que el pedido avance. */
  bloqueadoPorAutorizacion(pedido: PedidoDto): boolean {
    return pedido.estadoAutorizacion === 'PENDIENTE' || pedido.estadoAutorizacion === 'RECHAZADA'
      || pedido.creditoAutorizacion === 'PENDIENTE' || pedido.creditoAutorizacion === 'RECHAZADA';
  }

  /** Las etiquetas junto a la etapa que explican por qué el pedido no avanza. */
  bloqueos(pedido: PedidoDto): Array<{ texto: string; ayuda: string }> {
    const etiquetas: Array<{ texto: string; ayuda: string }> = [];
    if (pedido.estadoAutorizacion === 'PENDIENTE' || pedido.estadoAutorizacion === 'RECHAZADA') {
      const pendiente = pedido.estadoAutorizacion === 'PENDIENTE';
      etiquetas.push({
        texto: pendiente ? 'Por autorizar' : 'Rechazado',
        ayuda: pendiente ? 'El descuento espera la decisión de un administrador' : 'El descuento fue rechazado: hay que corregir la proforma'
      });
    }
    if (pedido.creditoAutorizacion === 'PENDIENTE' || pedido.creditoAutorizacion === 'RECHAZADA') {
      const pendiente = pedido.creditoAutorizacion === 'PENDIENTE';
      etiquetas.push({
        texto: pendiente ? 'Crédito por autorizar' : 'Crédito rechazado',
        ayuda: pendiente ? 'El pedido pasa del límite de crédito y espera la decisión de un administrador'
          : 'El crédito fue rechazado: hay que corregir la proforma'
      });
    }
    return etiquetas;
  }

  puedeRetroceder(pedido: PedidoDto): boolean {
    return this.esAdmin && pedido.estadoPedido !== 'CONFIRMADA' && pedido.estadoPedido !== 'ENTREGADA'
      && pedido.estadoPedido !== 'ENTREGADA_PARCIAL';
  }

  avanzar(pedido: PedidoDto): void {
    if (pedido.estadoPedido === 'EMPACADA' && this.llevaPiloto(pedido)) {
      this.elegirPiloto(`${this.textoAvance(pedido)}: pedido ${pedido.noProforma}`, this.textoAvance(pedido)).then(idRepartidor => {
        if (idRepartidor) {
          this.ejecutar(pedido, this.pedidoService.avanzar(pedido.idProforma, undefined, idRepartidor));
        }
      });
      return;
    }
    dialogo({
      iconoFa: 'fa-dolly',
      title: `${this.textoAvance(pedido)}`,
      html: `<p class="mb-2">Pedido <strong>${escaparHtml(pedido.noProforma)}</strong></p>${this.resumenPedido(pedido)}`,
      input: 'text',
      inputLabel: '¿Quién lo hizo? (opcional, si no tiene usuario)',
      inputPlaceholder: 'Nombre de quien lo preparó',
      inputAttributes: { maxlength: '150' },
      showCancelButton: true,
      confirmButtonText: this.textoAvance(pedido),
      cancelButtonText: 'Cancelar'
    }).then(resultado => {
      if (resultado.isConfirmed) {
        this.ejecutar(pedido, this.pedidoService.avanzar(pedido.idProforma, String(resultado.value || '').trim()));
      }
    });
  }

  /** Puede cambiar de piloto un pedido que ya salió a ruta (por ejemplo, si el camión falla). */
  puedeCambiarPiloto(pedido: PedidoDto): boolean {
    return this.puedeOperar && (pedido.estadoPedido === 'EN_RUTA' || pedido.estadoPedido === 'ENTREGADA_PARCIAL');
  }

  cambiarPiloto(pedido: PedidoDto): void {
    this.elegirPiloto(`Cambiar el piloto del pedido ${pedido.noProforma}`, 'Cambiar piloto').then(idRepartidor => {
      if (idRepartidor) {
        this.ejecutar(pedido, this.pedidoService.asignarRepartidor(pedido.idProforma, idRepartidor));
      }
    });
  }

  /** Pide elegir un repartidor activo; devuelve su id o {@code null} si se cancela o no hay repartidores. */
  private elegirPiloto(titulo: string, boton: string): Promise<number> {
    return new Promise<number>(resolver => {
      this.pedidoService.repartidores().subscribe(repartidores => {
        if (!repartidores.length) {
          Swal.fire('No hay repartidores', 'Pide al administrador que cree el usuario del piloto con el rol Repartidor.', 'info');
          resolver(null);
          return;
        }
        const opciones: { [id: string]: string } = {};
        repartidores.forEach(repartidor => opciones[String(repartidor.valor)] = repartidor.etiqueta);
        dialogo({
          iconoFa: 'fa-truck',
          tono: 'azul',
          title: titulo,
          input: 'select',
          inputOptions: opciones,
          inputPlaceholder: 'Elige el piloto',
          inputLabel: 'Piloto que lleva el pedido (obligatorio)',
          showCancelButton: true,
          confirmButtonText: boton,
          cancelButtonText: 'Cancelar',
          inputValidator: valor => valor ? null : 'Elige el piloto.'
        }).then(resultado => resolver(resultado.isConfirmed ? Number(resultado.value) : null));
      }, error => {
        Swal.fire('No se pudieron cargar los pilotos', error.error?.message || 'Ha ocurrido un error inesperado', 'error');
        resolver(null);
      });
    });
  }

  retroceder(pedido: PedidoDto): void {
    dialogo({
      iconoFa: 'fa-undo',
      tono: 'rojo',
      title: 'Regresar a la etapa anterior',
      html: `<p class="mb-2">Pedido <strong>${escaparHtml(pedido.noProforma)}</strong></p>${this.resumenPedido(pedido)}`,
      input: 'textarea',
      inputLabel: 'Motivo (obligatorio, queda en el historial)',
      inputPlaceholder: 'Explica por qué se regresa el pedido',
      inputAttributes: { maxlength: '500' },
      showCancelButton: true,
      confirmButtonText: 'Regresar',
      cancelButtonText: 'Cancelar',
      inputValidator: valor => !valor || !valor.trim() ? 'Indica el motivo.' : null
    }).then(resultado => {
      if (resultado.isConfirmed) {
        this.ejecutar(pedido, this.pedidoService.retroceder(pedido.idProforma, String(resultado.value).trim()));
      }
    });
  }

  private ejecutar(pedido: PedidoDto, llamada: Observable<PedidoDetalleDto>): void {
    this.procesando = pedido.idProforma;
    llamada.subscribe(() => {
      this.procesando = null;
      this.cargar();
    }, error => {
      this.procesando = null;
      Swal.fire('No se pudo actualizar el pedido', error.error?.message || error.error?.mensaje || 'Ha ocurrido un error inesperado',
        'error');
      this.cargar();
    });
  }

  verDetalle(pedido: PedidoDto, abrirEntrega = false): void {
    if (this.cargandoDetalle) {
      return;
    }
    Swal.fire({
      toast: true,
      position: 'top-end',
      icon: 'info',
      title: 'Cargando detalle',
      text: `Preparando el pedido ${pedido.noProforma}...`,
      showConfirmButton: false,
      customClass: { popup: 'app-loading-toast' },
      didOpen: () => Swal.showLoading()
    });
    this.cargandoDetalle = true;
    this.paginaLineas = 0;
    this.detalle = null;
    this.registrandoEntrega = false;
    this.abrirEntregaAlCargar = abrirEntrega;
    this.pedidoService.detalle(pedido.idProforma).subscribe(detalle => {
      Swal.close();
      this.detalle = detalle;
      this.reiniciarHistorial();
      this.cargarCobro(detalle);
      this.cargandoDetalle = false;
      if (this.abrirEntregaAlCargar && this.puedeEntregarDetalle(detalle)) {
        this.abrirEntrega();
      }
      this.abrirEntregaAlCargar = false;
    }, error => {
      this.cargandoDetalle = false;
      Swal.fire('No se pudo cargar el pedido', error.error?.message || 'Ha ocurrido un error inesperado', 'error');
    });
  }

  /** Escape cierra el detalle, como en los demás modales del sistema. */
  @HostListener('document:keydown.escape')
  alPresionarEscape(): void {
    if (this.detalle && !this.registrandoEntrega) {
      this.cerrarDetalle();
    }
  }

  // ------------------------------------------------------------ paginación de las líneas del detalle

  get totalLineas(): number {
    return this.detalle ? this.detalle.lineas.length : 0;
  }

  get totalPaginasLineas(): number {
    return Math.max(1, Math.ceil(this.totalLineas / this.tamanoPaginaLineas));
  }

  get lineasPagina(): any[] {
    if (!this.detalle) {
      return [];
    }
    const inicio = this.paginaLineas * this.tamanoPaginaLineas;
    return this.detalle.lineas.slice(inicio, inicio + this.tamanoPaginaLineas);
  }

  get primeraLineaPagina(): number {
    return this.totalLineas === 0 ? 0 : this.paginaLineas * this.tamanoPaginaLineas + 1;
  }

  get ultimaLineaPagina(): number {
    return this.paginaLineas * this.tamanoPaginaLineas + this.lineasPagina.length;
  }

  get paginasVisiblesLineas(): number[] {
    const paginas: number[] = [];
    const inicio = Math.max(0, Math.min(this.paginaLineas - 2, this.totalPaginasLineas - 5));
    const fin = Math.min(this.totalPaginasLineas - 1, inicio + 4);
    for (let pagina = inicio; pagina <= fin; pagina++) {
      paginas.push(pagina);
    }
    return paginas;
  }

  irAPaginaLineas(pagina: number): void {
    this.paginaLineas = Math.min(Math.max(pagina, 0), this.totalPaginasLineas - 1);
  }

  cambiarTamanoPaginaLineas(tamano: number): void {
    this.tamanoPaginaLineas = Number(tamano) || 10;
    this.paginaLineas = 0;
  }

  cerrarDetalle(): void {
    this.detalle = null;
    this.registrandoEntrega = false;
    this.reiniciarHistorial();
  }

  private reiniciarHistorial(): void {
    this.historial = null;
    this.historialAbierto = false;
    this.cargandoHistorial = false;
    this.errorHistorial = false;
  }

  /** El repartidor no ve el historial: trae el de auditoría. */
  get puedeVerHistorial(): boolean {
    return !this.esRepartidor;
  }

  /** Abre o cierra la línea de tiempo; la trae del servidor la primera vez. */
  alternarHistorial(): void {
    if (this.historialAbierto) {
      this.historialAbierto = false;
      return;
    }
    this.historialAbierto = true;
    if (this.historial || !this.detalle) {
      return;
    }
    this.cargandoHistorial = true;
    this.errorHistorial = false;
    this.pedidoService.historial(this.detalle.idProforma).subscribe(eventos => {
      this.historial = eventos;
      this.cargandoHistorial = false;
    }, () => {
      this.cargandoHistorial = false;
      this.errorHistorial = true;
    });
  }

  /** Icono de Font Awesome según la clase de hecho. */
  iconoHistorial(categoria: CategoriaHistorial): string {
    const iconos: { [clave: string]: string } = {
      CREACION: 'fa-file-signature', EDICION: 'fa-pen', AUTORIZACION: 'fa-user-check', ETAPA: 'fa-flag-checkered',
      ENTREGA: 'fa-truck', DEVOLUCION: 'fa-undo-alt', FACTURA: 'fa-file-invoice', RECIBO: 'fa-receipt', ANULACION: 'fa-ban'
    };
    return iconos[categoria] || 'fa-circle';
  }

  // ------------------------------------------------------------------ entrega

  /** Administrador, bodega y vendedor (los suyos) registran la entrega de un pedido en ruta o con entrega parcial. */
  puedeEntregar(pedido: PedidoDto): boolean {
    return (this.puedeOperar || this.auth.hasRole('ROLE_VENDEDOR') || this.esRepartidor)
      && (pedido.estadoPedido === 'EN_RUTA' || pedido.estadoPedido === 'ENTREGADA_PARCIAL') && !this.bloqueadoPorAutorizacion(pedido);
  }

  puedeEntregarDetalle(detalle: PedidoDetalleDto): boolean {
    return (this.puedeOperar || this.auth.hasRole('ROLE_VENDEDOR') || this.esRepartidor)
      && (detalle.estadoPedido === 'EN_RUTA' || detalle.estadoPedido === 'ENTREGADA_PARCIAL')
      && detalle.estadoAutorizacion !== 'PENDIENTE' && detalle.estadoAutorizacion !== 'RECHAZADA';
  }

  get hoy(): string {
    return this.formatoFecha(new Date());
  }

  /** La entrega puede ser de hasta 7 días atrás. */
  get fechaMinimaEntrega(): string {
    const fecha = new Date();
    fecha.setDate(fecha.getDate() - 7);
    return this.formatoFecha(fecha);
  }

  private formatoFecha(fecha: Date): string {
    const dos = (n: number) => String(n).padStart(2, '0');
    return `${fecha.getFullYear()}-${dos(fecha.getMonth() + 1)}-${dos(fecha.getDate())}`;
  }

  abrirEntrega(): void {
    if (!this.detalle) {
      return;
    }
    if (!this.esRepartidor) {
      this.cargarSucursales();
    }
    this.errorEntrega = '';
    this.entrega = { idSucursal: this.detalle.idSucursal || null, fechaEntrega: this.hoy, entregadoPor: '',
      descontadoAMano: false, observaciones: '', entregarSinPago: false };
    this.cantidades = {};
    this.detalle.lineas.forEach(linea => this.cantidades[linea.idDetalle] = linea.pendiente);
    this.registrandoEntrega = true;
  }

  cancelarEntrega(): void {
    this.registrandoEntrega = false;
    this.errorEntrega = '';
  }

  private cargarSucursales(): void {
    if (this.sucursalesCargadas) {
      return;
    }
    this.sucursalesCargadas = true;
    this.pedidoService.sucursales().subscribe(opciones => this.sucursales = opciones, () => this.sucursalesCargadas = false);
  }

  /** Lo que se va a entregar, o el primer problema que impide registrarlo. */
  validarEntrega(): string {
    if (!this.esRepartidor && !this.entrega.idSucursal) {
      return 'Elige la sucursal de la que se descuenta el inventario.';
    }
    if (!this.entrega.fechaEntrega || this.entrega.fechaEntrega > this.hoy || this.entrega.fechaEntrega < this.fechaMinimaEntrega) {
      return 'La fecha de entrega debe ser de hoy o de los últimos 7 días.';
    }
    let algunaEntregada = false;
    for (const linea of this.detalle.lineas) {
      const cantidad = Number(this.cantidades[linea.idDetalle]) || 0;
      if (!Number.isInteger(cantidad) || cantidad < 0) {
        return `La cantidad de ${linea.producto} no es válida.`;
      }
      if (cantidad > linea.pendiente) {
        return `De ${linea.producto} solo quedan ${linea.pendiente} por entregar.`;
      }
      algunaEntregada = algunaEntregada || cantidad > 0;
    }
    return algunaEntregada ? '' : 'Indica la cantidad entregada de al menos un producto.';
  }

  confirmarEntrega(): void {
    this.errorEntrega = this.validarEntrega();
    if (this.errorEntrega || this.guardandoEntrega) {
      return;
    }
    const solicitud: EntregaSolicitudDto = {
      idSucursal: this.entrega.idSucursal,
      fechaEntrega: this.entrega.fechaEntrega,
      entregadoPor: this.esRepartidor ? null : this.entrega.entregadoPor.trim() || null,
      descontadoAMano: !this.esRepartidor && this.entrega.descontadoAMano,
      entregarSinPago: this.esAdmin && this.entrega.entregarSinPago,
      observaciones: this.entrega.observaciones.trim() || null,
      lineas: this.detalle.lineas.map(linea => ({ idDetalle: linea.idDetalle, cantidad: Number(this.cantidades[linea.idDetalle]) || 0 }))
        .filter(linea => linea.cantidad > 0)
    };
    this.guardandoEntrega = true;
    this.pedidoService.registrarEntrega(this.detalle.idProforma, solicitud).subscribe(detalle => {
      this.guardandoEntrega = false;
      this.registrandoEntrega = false;
      this.detalle = detalle;
      this.cargar();
    }, error => {
      this.guardandoEntrega = false;
      this.errorEntrega = error.error?.message || error.error?.mensaje || 'No fue posible registrar la entrega.';
    });
  }

  /** Solo administrador: anula una entrega con motivo y reingresa lo que descontó. */
  anularEntrega(entrega: EntregaDto): void {
    this.pedirMotivo(`Anular la entrega #${entrega.idEntrega}`, 'Anular entrega').then(motivo => {
      if (motivo) {
        this.actualizarDetalle(this.pedidoService.anularEntrega(this.detalle.idProforma, entrega.idEntrega, motivo));
      }
    });
  }

  /** Solo administrador: da por entregado un pedido parcial aunque falte parte. */
  cerrarPedido(): void {
    this.pedirMotivo('Cerrar el pedido con lo entregado', 'Cerrar pedido').then(motivo => {
      if (motivo) {
        this.actualizarDetalle(this.pedidoService.cerrarConLoEntregado(this.detalle.idProforma, motivo));
      }
    });
  }

  private pedirMotivo(titulo: string, boton: string): Promise<string> {
    return dialogo({
      iconoFa: 'fa-exclamation-triangle',
      tono: 'rojo',
      title: titulo,
      input: 'textarea',
      inputLabel: 'Motivo (obligatorio, queda en el historial)',
      inputPlaceholder: 'Explica el motivo',
      inputAttributes: { maxlength: '500' },
      showCancelButton: true,
      confirmButtonText: boton,
      cancelButtonText: 'Cancelar',
      inputValidator: valor => !valor || !valor.trim() ? 'Indica el motivo.' : null
    }).then(resultado => resultado.isConfirmed ? String(resultado.value).trim() : null);
  }

  private actualizarDetalle(llamada: Observable<PedidoDetalleDto>): void {
    llamada.subscribe(detalle => {
      this.detalle = detalle;
      this.cargar();
    }, error => Swal.fire('No se pudo completar la operación',
      error.error?.message || error.error?.mensaje || 'Ha ocurrido un error inesperado', 'error'));
  }

  imprimirPicking(pedido: PedidoDto): void {
    this.abrirPdf(() => this.pedidoService.picking(pedido.idProforma), 'Generando hoja de picking', `Preparando el pedido ${pedido.noProforma}...`);
  }

  imprimirEmpaque(pedido: PedidoDto): void {
    this.abrirPdf(() => this.pedidoService.empaque(pedido.idProforma), 'Generando lista de empaque', `Preparando el pedido ${pedido.noProforma}...`);
  }

  imprimirNotaEnvio(grupo: GrupoRuta): void {
    if (!grupo.idRuta) {
      Swal.fire('Pedidos sin ruta', 'La nota de envío se imprime por ruta.', 'info');
      return;
    }
    this.abrirPdf(() => this.pedidoService.notaEnvio(grupo.idRuta), 'Generando nota de envío', `Preparando la ruta ${grupo.ruta || ''}...`);
  }

  /** Genera el PDF con el mismo aviso de carga (toast) que el detalle del pedido; no deja pedir otro mientras se genera. */
  private abrirPdf(origen: () => Observable<Blob>, titulo = 'Generando documento', texto = 'Esto puede tardar unos segundos...'): void {
    if (this.generandoPdf) {
      return;
    }
    this.generandoPdf = true;
    Swal.fire({
      toast: true,
      position: 'top-end',
      icon: 'info',
      title: titulo,
      text: texto,
      showConfirmButton: false,
      customClass: { popup: 'app-loading-toast' },
      didOpen: () => Swal.showLoading()
    });
    origen().subscribe(blob => {
      this.generandoPdf = false;
      Swal.close();
      const url = window.URL.createObjectURL(new Blob([blob], { type: 'application/pdf' }));
      window.open(url, '_blank');
      window.URL.revokeObjectURL(url);
    }, error => {
      this.generandoPdf = false;
      Swal.close();
      this.mostrarErrorPdf(error);
    });
  }

  private mostrarErrorPdf(error: any): void {
    const mostrar = (detalle: any): void => {
      Swal.fire('No se pudo generar el documento',
        detalle && detalle.message ? detalle.message : 'Ha ocurrido un error inesperado', 'error');
    };
    if (error && error.error instanceof Blob) {
      const lector = new FileReader();
      lector.onload = () => {
        try {
          mostrar(JSON.parse(lector.result as string));
        } catch (_) {
          mostrar({ message: lector.result as string });
        }
      };
      lector.onerror = () => mostrar(null);
      lector.readAsText(error.error);
      return;
    }
    mostrar(error && error.error);
  }
}
