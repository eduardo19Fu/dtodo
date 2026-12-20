import { ETIQUETAS_MODALIDAD } from '../../../dtos/pedido-dto';
import { Component, HostListener, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { forkJoin, Subject, Subscription } from 'rxjs';
import { debounceTime } from 'rxjs/operators';

import { Producto } from '../../../models/producto';
import { Cliente } from '../../../models/cliente';
import { Proforma } from '../../../models/proforma';
import { UsuarioAuxiliar } from '../../../models/auxiliar/usuario-auxiliar';
import { DetalleProforma } from '../../../models/detalle-proforma';
import {
  ETIQUETAS_TIPO_DESCUENTO, OpcionDescuento, OpcionesDescuento, TipoDescuento
} from '../../../dtos/descuento-dto';

import { AuthService } from '../../../services/auth.service';
import { ProductoService } from '../../../services/producto.service';
import { ClienteService } from '../../../services/cliente.service';
import { ClienteCreateService } from '../../../services/facturas/cliente-create.service';
import { UsuarioService } from '../../../services/usuarios/usuario.service';
import { ProformaService } from '../../../services/proformas/proforma.service';
import { DescuentoService } from '../../../services/descuento.service';
import swal from 'sweetalert2';

type CampoDetalleEditable = 'cantidad' | 'descuento';

@Component({
  selector: 'app-create-proforma',
  templateUrl: './create-proforma.component.html',
  styleUrls: [
    '../../productos/create-producto/create-producto.component.css',
    './create-proforma.component.css'
  ]
})
export class CreateProformaComponent implements OnInit, OnDestroy {

  title: string;
  nitIngresado: string;
  nitBusqueda = '';
  noProforma: string;
  cantidadProducto: number = null;
  descuentoProducto = 0;
  isSaving = false;
  modalProductoVisible = false;
  modalClienteVisible = false;

  edicionDetalleAbierta = false;
  campoDetalleEdicion: CampoDetalleEditable = null;
  indiceDetalleEdicion = -1;
  valorDetalleAnterior: number = null;
  valorDetalleNuevo: number = null;
  errorEdicionDetalle = '';

  private elementoOrigenEdicion: HTMLElement;

  /** Descuentos que ofrece el sistema para el producto elegido y el cliente mayorista; nulo si no aplican. */
  opciones: OpcionesDescuento = null;
  tipoDescuento: TipoDescuento = 'MANUAL';
  nivelSeleccionado: number = null;
  selectorDescuentoAbierto = false;
  /** Líneas cuya nota se está escribiendo; el resto muestra solo el botón o la nota guardada. */
  private notasAbiertas = new Set<DetalleProforma>();
  readonly etiquetasTipoDescuento = ETIQUETAS_TIPO_DESCUENTO;
  private tipoElegidoPorUsuario = false;
  private idClienteDescuentos: number = null;
  private cantidadCambio$ = new Subject<void>();
  private cantidadSubscription: Subscription;

  producto: Producto;
  cliente: Cliente;
  usuario: UsuarioAuxiliar;
  proforma: Proforma;
  proformaCargada: Proforma;

  constructor(
    private proformaService: ProformaService,
    private productoService: ProductoService,
    private clienteService: ClienteService,
    private clienteCreateService: ClienteCreateService,
    private usuarioService: UsuarioService,
    public authService: AuthService,
    private activatedRoute: ActivatedRoute,
    private router: Router,
    private descuentoService: DescuentoService
  ) {
    this.title = 'Crear Proforma';
    this.producto = new Producto();
    this.cliente = new Cliente();
    this.usuario = new UsuarioAuxiliar();
    this.proforma = new Proforma();
    this.proformaCargada = new Proforma();
  }

  ngOnInit(): void {
    this.loadUsuario();
    this.cargarProforma();
    // Al cambiar la cantidad pueden aplicar o dejar de aplicar el ciento o el fardo.
    this.cantidadSubscription = this.cantidadCambio$.pipe(debounceTime(300)).subscribe(() => this.cargarOpciones());
  }

  ngOnDestroy(): void {
    if (this.cantidadSubscription) {
      this.cantidadSubscription.unsubscribe();
    }
  }

  // ------------------------------------------------------------ descuentos del cliente mayorista

  get esClienteMayorista(): boolean {
    return !!this.cliente && this.cliente.tipoCliente === 'MAYORISTA';
  }

  /** Proforma mayorista: cliente mayorista con ruta. Habilita observaciones, entrega estimada y las dos copias. */
  get esProformaMayorista(): boolean {
    return this.esClienteMayorista && !!this.cliente.ruta;
  }

  /** El cliente puede comprar a crédito: tiene límite y días de crédito. */
  get clienteConCredito(): boolean {
    return !!this.cliente && Number(this.cliente.limiteCredito) > 0 && Number(this.cliente.diasCredito) > 0;
  }

  readonly maxObservacionLinea = 255;
  readonly maxObservacionGeneral = 500;
  readonly vigenciaDiasMayorista = 15;
  /** Porcentaje sobre el que el servidor pide autorización (solo para avisar; el servidor decide). */
  readonly topeDescuento = 15;

  readonly modalidades: Array<{ valor: 'RUTA' | 'TIENDA' | 'TRANSPORTE'; texto: string }> = [
    { valor: 'RUTA', texto: ETIQUETAS_MODALIDAD.RUTA },
    { valor: 'TIENDA', texto: ETIQUETAS_MODALIDAD.TIENDA },
    { valor: 'TRANSPORTE', texto: ETIQUETAS_MODALIDAD.TRANSPORTE }
  ];

  /** El pedido ya se entregó (completo o en parte): el servidor rechaza cualquier cambio a la proforma. */
  get pedidoEntregado(): boolean {
    const etapa = this.proforma.estadoPedido;
    return this.esProformaMayorista && (etapa === 'ENTREGADA' || etapa === 'ENTREGADA_PARCIAL');
  }

  /** El pedido ya está empacado o en ruta: el servidor rechaza cualquier cambio hasta que bodega lo regrese a una etapa anterior. */
  get pedidoEmpacado(): boolean {
    const etapa = this.proforma.estadoPedido;
    return this.esProformaMayorista && (etapa === 'EMPACADA' || etapa === 'EN_RUTA');
  }

  /** Editar un pedido que bodega ya empezó a preparar lo devuelve a «Confirmado»: hay que imprimir de nuevo el picking. */
  get pedidoEnPreparacion(): boolean {
    const etapa = this.proforma.estadoPedido;
    return this.esProformaMayorista && (etapa === 'EN_PREPARACION' || etapa === 'LISTO_PARA_EMPAQUE');
  }

  /** Una línea mayorista con más del tope, que no sea precio mayorista fijo, deja la proforma pendiente de autorización. */
  get requiereAutorizacion(): boolean {
    return this.esProformaMayorista && this.proforma.itemsProforma.some(item =>
      item.tipoDescuento !== 'PRECIO_MAYORISTA' && Number(item.descuento) > this.topeDescuento);
  }

  /** Hoy en formato yyyy-MM-dd (zona del navegador), como mínimo de la entrega estimada. */
  get hoy(): string {
    const fecha = new Date();
    const dos = (n: number) => String(n).padStart(2, '0');
    return `${fecha.getFullYear()}-${dos(fecha.getMonth() + 1)}-${dos(fecha.getDate())}`;
  }

  get opcionActual(): OpcionDescuento {
    return this.opciones ? this.opciones.opciones.find(opcion => opcion.tipo === this.tipoDescuento) || null : null;
  }

  /** Niveles entre los que elegir cuando la categoría del cliente tiene varios (Volumen). */
  get nivelesDisponibles(): number[] {
    const opcion = this.opcionActual;
    return opcion && opcion.tipo === 'CATEGORIA' && opcion.niveles ? opcion.niveles : [];
  }

  /** El porcentaje solo se escribe a mano en el descuento manual; en los demás lo fija la regla elegida. */
  get descuentoEditable(): boolean {
    return !this.esClienteMayorista || !this.opciones || this.tipoDescuento === 'MANUAL';
  }

  /** Aviso (no bloqueo) cuando la cantidad no llega al mínimo del descuento elegido. */
  get avisoMinimo(): string {
    const opcion = this.opcionActual;
    if (opcion && opcion.cantidadMinima && !opcion.alcanzaMinimo) {
      return `Este descuento aplica desde ${opcion.cantidadMinima} unidades y llevas ${Number(this.cantidadProducto) || 0}. `
        + 'Puedes agregarlo de todos modos.';
    }
    return '';
  }

  /**
   * Cuando la cantidad pasa de los fardos cerrados, lo que sobra no lleva el descuento de fardo: se propone cobrarlo con el
   * descuento por ciento del producto. Solo se propone; el vendedor decide si divide la línea.
   */
  get propuestaTramos(): { fardos: number; resto: number; porcentajeFardo: number; porcentajeResto: number } | null {
    if (!this.opciones || this.tipoDescuento !== 'FARDO') {
      return null;
    }
    const fardo = this.opciones.opciones.find(o => o.tipo === 'FARDO');
    const ciento = this.opciones.opciones.find(o => o.tipo === 'CIENTO');
    const tamano = fardo && Number(fardo.cantidadMinima);
    const cantidad = Number(this.cantidadProducto);
    if (!fardo || !ciento || !tamano || fardo.porcentaje === null || ciento.porcentaje === null
      || !Number.isInteger(cantidad) || cantidad <= tamano || cantidad % tamano === 0) {
      return null;
    }
    const resto = cantidad % tamano;
    return { fardos: cantidad - resto, resto, porcentajeFardo: fardo.porcentaje, porcentajeResto: ciento.porcentaje };
  }

  /** Agrega dos líneas del mismo producto: los fardos cerrados con su descuento y el resto con el de por ciento. */
  agregarPorTramos(): void {
    const propuesta = this.propuestaTramos;
    const producto = this.producto;
    const opciones = this.opciones;
    if (!propuesta || !producto) {
      return;
    }
    this.advertirSinExistencias(producto, this.cantidadEnLineas(producto.idProducto) + propuesta.fardos + propuesta.resto);
    this.cantidadProducto = propuesta.fardos;
    this.agregarLinea();
    this.producto = producto;
    this.opciones = opciones;
    this.tipoDescuento = 'CIENTO';
    this.descuentoProducto = propuesta.porcentajeResto;
    this.cantidadProducto = propuesta.resto;
    this.agregarLinea();
  }

  notaAbierta(item: DetalleProforma): boolean {
    return this.notasAbiertas.has(item);
  }

  abrirNota(item: DetalleProforma, indice: number): void {
    this.notasAbiertas.add(item);
    setTimeout(() => {
      const campo = document.getElementById('nota-' + indice) as HTMLInputElement;
      if (campo) {
        campo.focus();
      }
    });
  }

  cerrarNota(item: DetalleProforma): void {
    item.observacion = (item.observacion || '').trim() || null;
    this.notasAbiertas.delete(item);
  }

  alternarSelectorDescuento(evento?: Event): void {
    if (evento) {
      evento.stopPropagation();
    }
    this.selectorDescuentoAbierto = !this.selectorDescuentoAbierto;
  }

  cerrarSelectorDescuento(): void {
    this.selectorDescuentoAbierto = false;
  }

  @HostListener('document:click')
  alHacerClicFuera(): void {
    this.selectorDescuentoAbierto = false;
  }

  @HostListener('document:keydown.escape')
  alPresionarEscape(): void {
    this.selectorDescuentoAbierto = false;
  }

  /** Elige el tipo; si ya queda definido (sin nivel ni porcentaje que escribir) el panel se cierra solo. */
  elegirOpcionDescuento(opcion: OpcionDescuento): void {
    this.cambiarTipoDescuento(opcion.tipo);
    if (opcion.tipo !== 'MANUAL' && this.nivelesDisponibles.length === 0) {
      this.selectorDescuentoAbierto = false;
    }
  }

  elegirNivelDescuento(nivel: number): void {
    this.elegirNivel(nivel);
    this.selectorDescuentoAbierto = false;
  }

  iconoTipo(tipo: TipoDescuento): string {
    switch (tipo) {
      case 'CATEGORIA': return 'fa-tags';
      case 'CIENTO': return 'fa-boxes';
      case 'FARDO': return 'fa-box';
      case 'PRECIO_MAYORISTA': return 'fa-dollar-sign';
      default: return 'fa-pen';
    }
  }

  /** Texto de apoyo de cada opción: nivel por elegir, cantidad mínima, precio fijo o escritura libre. */
  detalleOpcion(opcion: OpcionDescuento): string {
    if (opcion.tipo === 'MANUAL') {
      return 'Escribe el porcentaje a mano';
    }
    if (opcion.tipo === 'CATEGORIA' && opcion.niveles && opcion.niveles.length > 0) {
      return 'Elige un nivel según el volumen';
    }
    if (opcion.tipo === 'PRECIO_MAYORISTA') {
      return opcion.precio !== null ? `Precio fijo de Q${Number(opcion.precio).toFixed(2)}` : 'Precio fijo';
    }
    if (opcion.cantidadMinima) {
      return opcion.alcanzaMinimo
        ? `Aplica desde ${opcion.cantidadMinima} unidades`
        : `Desde ${opcion.cantidadMinima} unidades · aún no se alcanza`;
    }
    return 'Según la categoría del cliente';
  }

  /** Lo que se muestra del descuento elegido: el precio fijo (Q486.19) si es precio mayorista, o el porcentaje. */
  get textoDescuentoElegido(): string {
    if (this.tipoDescuento === 'PRECIO_MAYORISTA' && this.opciones) {
      const fijo = this.opciones.opciones.find(o => o.tipo === 'PRECIO_MAYORISTA');
      if (fijo && fijo.precio !== null && fijo.precio !== undefined) {
        return `Q${Number(fijo.precio).toFixed(2)}`;
      }
    }
    return `${this.descuentoProducto || 0} %`;
  }

  /** Precio unitario ya con el porcentaje aplicado, sin redondear a centavos (Q0.50 con 33 % es Q0.335). */
  precioConPorcentaje(porcentaje: number | null | undefined): number | null {
    const base = this.opciones ? Number(this.opciones.precioVenta) : NaN;
    if (porcentaje === null || porcentaje === undefined || isNaN(base) || isNaN(Number(porcentaje))) {
      return null;
    }
    return Math.round(base * (1 - Number(porcentaje) / 100) * 10000) / 10000;
  }

  /** Precio de una opción de descuento: el fijo para el precio mayorista, o el calculado con su porcentaje. */
  precioDeOpcion(opcion: { tipo: TipoDescuento; porcentaje: number | null; precio?: number | null }): number | null {
    if (opcion.tipo === 'PRECIO_MAYORISTA') {
      return opcion.precio !== null && opcion.precio !== undefined ? Number(opcion.precio) : null;
    }
    return this.precioConPorcentaje(opcion.porcentaje);
  }

  /** «Q0.335 c/u»: dos decimales como mínimo y hasta cuatro cuando el precio los necesita. */
  textoPrecioUnidad(precio: number | null): string {
    if (precio === null || precio === undefined || isNaN(precio)) {
      return '';
    }
    let texto = Number(precio).toFixed(4).replace(/0+$/, '');
    const decimales = texto.length - texto.indexOf('.') - 1;
    if (decimales < 2) {
      texto = Number(precio).toFixed(2);
    }
    return `Q${texto} c/u`;
  }

  /** Precio con el descuento que está elegido ahora, para la línea que se va a agregar. */
  get precioUnitarioElegido(): string {
    if (!this.opciones) {
      return '';
    }
    if (this.tipoDescuento === 'PRECIO_MAYORISTA') {
      const fijo = this.opciones.opciones.find(o => o.tipo === 'PRECIO_MAYORISTA');
      return fijo ? this.textoPrecioUnidad(this.precioDeOpcion(fijo)) : '';
    }
    return this.textoPrecioUnidad(this.precioConPorcentaje(this.descuentoProducto || 0));
  }

  /** El valor de una opción en la lista: el precio fijo para el precio mayorista (no su porcentaje equivalente) o el porcentaje. */
  textoValorOpcion(opcion: { tipo: TipoDescuento; porcentaje: number | null; precio?: number | null }): string {
    if (opcion.tipo === 'PRECIO_MAYORISTA' && opcion.precio !== null && opcion.precio !== undefined) {
      return `Q${Number(opcion.precio).toFixed(2)}`;
    }
    return `${opcion.porcentaje} %`;
  }

  etiquetaTipo(tipo: TipoDescuento): string {
    return ETIQUETAS_TIPO_DESCUENTO[tipo] || '';
  }

  alCambiarCantidad(): void {
    if (this.esClienteMayorista && this.producto && this.producto.idProducto) {
      this.cantidadCambio$.next();
    }
  }

  cambiarTipoDescuento(tipo: TipoDescuento): void {
    this.tipoElegidoPorUsuario = true;
    this.tipoDescuento = tipo;
    this.nivelSeleccionado = null;
    const opcion = this.opcionActual;
    if (tipo !== 'MANUAL') {
      this.descuentoProducto = opcion && opcion.porcentaje !== null ? opcion.porcentaje : 0;
    }
  }

  elegirNivel(nivel: number): void {
    this.nivelSeleccionado = nivel;
    this.descuentoProducto = nivel;
  }

  /** Pide al servidor las opciones del producto elegido para este cliente y cantidad. */
  cargarOpciones(): void {
    if (!this.esClienteMayorista || !this.producto || !this.producto.idProducto) {
      this.opciones = null;
      this.tipoDescuento = 'MANUAL';
      return;
    }
    const cantidad = Math.max(Number(this.cantidadProducto) || 1, 1);
    this.descuentoService.getOpciones(this.producto.idProducto, this.cliente.idCliente, cantidad).subscribe(
      opciones => {
        this.opciones = opciones;
        if (!this.tipoElegidoPorUsuario) {
          this.aplicarSugerida();
        }
      },
      () => {
        this.opciones = null;
        this.tipoDescuento = 'MANUAL';
      }
    );
  }

  private aplicarSugerida(): void {
    const sugerida = this.opciones ? this.opciones.sugerida : null;
    this.nivelSeleccionado = null;
    if (sugerida) {
      this.tipoDescuento = sugerida.tipo;
      this.descuentoProducto = sugerida.porcentaje !== null ? sugerida.porcentaje : 0;
    } else {
      this.tipoDescuento = 'MANUAL';
      this.descuentoProducto = 0;
    }
  }

  private restablecerDescuento(): void {
    this.opciones = null;
    this.tipoDescuento = 'MANUAL';
    this.nivelSeleccionado = null;
    this.descuentoProducto = 0;
    this.tipoElegidoPorUsuario = false;
  }

  /**
   * Al cambiar de cliente las líneas ya agregadas pueden quedar con un descuento que ya no le corresponde
   * (otra categoría, o un cliente que no es mayorista): se conservan los porcentajes, pero como descuento manual.
   */
  private alCambiarCliente(): void {
    const cambio = this.idClienteDescuentos !== null && this.idClienteDescuentos !== this.cliente.idCliente;
    this.idClienteDescuentos = this.cliente.idCliente;
    if (cambio) {
      const conTipo = this.proforma.itemsProforma.filter(item => item.tipoDescuento && item.tipoDescuento !== 'MANUAL');
      if (conTipo.length > 0) {
        conTipo.forEach(item => item.tipoDescuento = 'MANUAL');
        swal.fire('Descuentos revisados', 'Cambió el cliente: los descuentos de las líneas ya agregadas se conservan '
          + 'como descuentos manuales.', 'info');
      }
    }
    this.cargarOpciones();
  }

  loadUsuario(): void {
    this.usuarioService.getUsuario(this.authService.usuario.idUsuario).subscribe(
      usuario => {
        this.usuario = usuario;
      }, error => {
        swal.fire('Error al Cargar Usuario', `${error.error.message}`, 'error');
      }
    );
  }

  abrirModalProducto(): void {
    this.modalProductoVisible = true;
  }

  cerrarModalProducto(): void {
    this.modalProductoVisible = false;
  }

  abrirModalCliente(): void {
    this.modalClienteVisible = true;
  }

  cerrarModalCliente(): void {
    this.modalClienteVisible = false;
  }

  loadProducto(producto: Producto): void {
    this.producto.codProducto = producto.codProducto;
    this.cerrarModalProducto();
    this.buscarProducto();
  }

  loadCliente(cliente: Cliente): void {
    this.cerrarModalCliente();
    // El directorio entrega una fila del listado; se pide el cliente completo por su id. Buscar de nuevo por NIT
    // fallaría con un cliente sin NIT, que es válido hasta que se factura.
    this.clienteService.getCliente(cliente.idCliente).subscribe(
      completo => this.seleccionarCliente(completo)
    );
  }

  cargarCliente(cliente: Cliente): void {
    this.cliente = cliente;
    this.nitBusqueda = cliente.nit;
    this.nitIngresado = null;
    this.alCambiarCliente();
  }

  buscarProducto(): void {
    const codigo = this.producto.codProducto;
    if (!codigo) {
      swal.fire('Código Inválido', 'Ingrese un código de producto válido para realizar la búsqueda.', 'warning');
      return;
    }

    this.productoService.getProductoByCode(codigo).subscribe(
      producto => {
        this.producto = producto;
        this.tipoElegidoPorUsuario = false;
        this.cargarOpciones();
        this.enfocarCantidad();
      },
      error => {
        const status = error.status;
        const message = status === 400
          ? 'Petición no se puede llevar a cabo.'
        : error.error?.message || 'Error desconocido';
        swal.fire(`Error: ${error.error?.status || status}`, message, 'error');
      }
    );
  }

  private enfocarCantidad(): void {
    setTimeout(() => (document.getElementById('cantidad') as HTMLInputElement)?.focus(), 350);
  }

  buscarCliente(): void {
    const valor = (this.nitBusqueda || '').trim();

    if (valor) {
      this.clienteService.getClienteByNit(valor).subscribe(
        cliente => this.seleccionarCliente(cliente),
        error => {
          if (error.status === 400) {
            swal.fire(`Error: ${error.error.status}`, 'Petición Equivocada', 'error');
          }
          if (error.status === 404) {
            this.buscarClientePorCodigo(valor);
          }
        }
      );
    } else {
      swal.fire('NIT Vacío', 'Ingrese un valor valido para realizar la búsqueda.', 'warning');
    }
  }

  /** Si el valor no es un NIT registrado se prueba como código de cliente; si tampoco existe, se ofrece registrarlo. */
  private buscarClientePorCodigo(valor: string): void {
    this.clienteService.getClienteByCodigo(valor).subscribe(
      cliente => this.seleccionarCliente(cliente),
      error => {
        if (error.status === 404) {
          this.nitIngresado = valor;
          this.clienteCreateService.abrirModal();
        }
      }
    );
  }

  private seleccionarCliente(cliente: Cliente): void {
    this.cliente = cliente;
    this.nitBusqueda = cliente.nit || cliente.codigoCliente || '';
    this.alCambiarCliente();
    (document.getElementById('codigo') as HTMLInputElement)?.focus();
  }

  agregarLinea(): void {
    if (!this.cliente) { // Comprueba que el cliente exista
      swal.fire('Ha ocurrido un Problema', 'Por favor, elija un cliente antes de llevar a cabo la venta.', 'error');
    } else {
      if (this.producto) { // comprueba que el producto exista
        const itemProforma = new DetalleProforma();

        itemProforma.cantidad = Number(this.cantidadProducto);
        itemProforma.descuento = Number(this.descuentoProducto || 0);
        itemProforma.tipoDescuento = this.esClienteMayorista && this.opciones ? this.tipoDescuento : 'MANUAL';

        if (!Number.isInteger(itemProforma.cantidad) || itemProforma.cantidad <= 0) {
          swal.fire('Cantidad Inválida', 'La cantidad debe ser un número entero mayor a 0.', 'warning');
          return;
        }

        if (!Number.isFinite(itemProforma.descuento)
          || itemProforma.descuento < 0 || itemProforma.descuento > 100) {
          swal.fire('Descuento Inválido', 'El descuento debe estar entre 0% y 100%.', 'warning');
          return;
        }

        if (itemProforma.tipoDescuento === 'CATEGORIA' && this.nivelesDisponibles.length > 0 && this.nivelSeleccionado === null) {
          swal.fire('Elija el nivel', 'La categoría del cliente tiene varios niveles de descuento; elija cuál aplicar.', 'warning');
          return;
        }

        // La proforma no descuenta inventario: se puede cotizar aunque no haya existencias, con una advertencia.
        // El stock se reparte entre todas las líneas del mismo producto (pueden ir con descuentos distintos).
        {
          this.advertirSinExistencias(this.producto, this.cantidadEnLineas(this.producto.idProducto) + itemProforma.cantidad);
          if (itemProforma.cantidad && itemProforma.cantidad !== 0) {
            if (this.existeLineaIgual(this.producto.idProducto, itemProforma.descuento, itemProforma.tipoDescuento)) {
              this.incrementaCantidad(this.producto.idProducto, itemProforma.cantidad, itemProforma.descuento,
                itemProforma.tipoDescuento);
              this.producto = new Producto();
              this.cantidadProducto = null;
              this.restablecerDescuento();
            } else {
                itemProforma.producto = this.producto;
                itemProforma.subTotalDescuento = itemProforma.calcularImporteDescuento();
                itemProforma.subTotal = itemProforma.calcularImporte();
                itemProforma.nuevoPrecioVenta = itemProforma.calcularNuevoPrecioVenta();

                this.proforma.itemsProforma = [...this.proforma.itemsProforma, itemProforma];
                this.recalcularTotal();
                this.producto = new Producto();
                this.cantidadProducto = null;
                this.restablecerDescuento();
            }

          } else if (itemProforma.cantidad === 0) {
            swal.fire('Cantidad Erronéa', 'La cantidad a agregar debe ser mayor a 0.', 'warning');
          } else if (!itemProforma.cantidad) {
            swal.fire('Valor Inválido', 'La cantidad no puede estar vacía.  Ingrese un valor válido.', 'warning');
          }
        }
      }
    }
  }

  existeItem(id: number): boolean {
    let existe = false;
    this.proforma.itemsProforma.forEach((item: DetalleProforma) => {
      if (id === item.producto.idProducto) {
        existe = true;
      }
    });
    return existe;
  }

  /** Cantidad del producto sumando todas sus líneas, opcionalmente sin contar una (la que se está editando). */
  cantidadEnLineas(idProducto: number, sinIndice: number = -1): number {
    return this.proforma.itemsProforma.reduce((total, item, indice) =>
      indice !== sinIndice && item.producto.idProducto === idProducto ? total + Number(item.cantidad) : total, 0);
  }

  /** Ya hay una línea del producto con ese mismo descuento: solo en ese caso se suma la cantidad; si no, va en una línea aparte. */
  existeLineaIgual(id: number, descuento: number, tipoDescuento: TipoDescuento): boolean {
    return this.proforma.itemsProforma.some(item => item.producto.idProducto === id
      && Number(item.descuento) === Number(descuento) && item.tipoDescuento === tipoDescuento);
  }

  eliminarItem(index: number): void {
    const item = this.proforma.itemsProforma[index];
    if (!item) {
      return;
    }

    swal.fire({
      title: '¿Eliminar producto?',
      text: `Se eliminará ${item.producto.nombre} del detalle de la proforma.`,
      icon: 'warning',
      showCancelButton: true,
      confirmButtonText: 'Sí, eliminar',
      cancelButtonText: 'Cancelar',
      reverseButtons: true,
      focusCancel: true
    }).then(result => {
      if (!result.isConfirmed) {
        return;
      }

      this.proforma.itemsProforma = this.proforma.itemsProforma.filter((detalle, itemIndex) => itemIndex !== index);
      this.recalcularTotal();
    });
  }

  abrirEdicionDetalle(index: number, campo: CampoDetalleEditable, origen: EventTarget): void {
    const item = this.proforma.itemsProforma[index];
    if (!item) {
      return;
    }

    this.indiceDetalleEdicion = index;
    this.campoDetalleEdicion = campo;
    this.valorDetalleAnterior = campo === 'cantidad' ? Number(item.cantidad) : Number(item.descuento || 0);
    this.valorDetalleNuevo = null;
    this.errorEdicionDetalle = '';
    this.elementoOrigenEdicion = origen as HTMLElement;
    this.edicionDetalleAbierta = true;

    setTimeout(() => (document.getElementById('nuevo-valor-detalle') as HTMLInputElement)?.focus());
  }

  confirmarEdicionDetalle(): void {
    const item = this.proforma.itemsProforma[this.indiceDetalleEdicion];
    const valorVacio = this.valorDetalleNuevo === null || this.valorDetalleNuevo === undefined
      || String(this.valorDetalleNuevo).trim() === '';

    if (!item || valorVacio) {
      this.errorEdicionDetalle = 'Ingresa un valor nuevo.';
      return;
    }

    const nuevoValor = Number(this.valorDetalleNuevo);
    if (!Number.isFinite(nuevoValor)) {
      this.errorEdicionDetalle = 'Ingresa un valor numérico válido.';
      return;
    }

    if (this.campoDetalleEdicion === 'cantidad') {
      if (!Number.isInteger(nuevoValor) || nuevoValor <= 0) {
        this.errorEdicionDetalle = 'La cantidad debe ser un número entero mayor a 0.';
        return;
      }
      item.cantidad = nuevoValor;
    } else {
      if (nuevoValor < 0 || nuevoValor > 100) {
        this.errorEdicionDetalle = 'El descuento debe estar entre 0% y 100%.';
        return;
      }
      item.descuento = nuevoValor;
      item.tipoDescuento = 'MANUAL';
    }

    item.subTotal = item.calcularImporte();
    item.subTotalDescuento = item.calcularImporteDescuento();
    item.nuevoPrecioVenta = item.calcularNuevoPrecioVenta();
    this.proforma.itemsProforma = [...this.proforma.itemsProforma];
    this.recalcularTotal();
    this.cerrarEdicionDetalle();
  }

  cancelarEdicionDetalle(): void {
    this.cerrarEdicionDetalle();
  }

  evitarCambioConRueda(event: WheelEvent): void {
    (event.target as HTMLInputElement).blur();
  }

  get tituloEdicionDetalle(): string {
    return this.campoDetalleEdicion === 'cantidad' ? 'Editar cantidad' : 'Editar descuento';
  }

  /** La línea (sumando las demás del mismo producto) pide más de lo que hay hoy en la sucursal. */
  sinExistencias(item: DetalleProforma): boolean {
    return this.cantidadEnLineas(item.producto.idProducto) > Number(item.producto.stock);
  }

  /** Cotizar sin existencias es válido; solo se advierte para que se confirmen antes de facturar o despachar. */
  private advertirSinExistencias(producto: Producto, cantidadTotal: number): void {
    if (cantidadTotal <= Number(producto.stock)) {
      return;
    }
    swal.fire({
      title: Number(producto.stock) > 0 ? 'Existencias insuficientes' : 'Producto sin existencias',
      html: `<strong>${producto.codProducto} · ${producto.nombre}</strong><br>` +
        `Pedido: ${cantidadTotal} · Disponibles hoy: ${Number(producto.stock) || 0}.<br><br>` +
        'Se agregó a la proforma, pero para despacharlo o facturarlo deberá asegurarse de contar con las existencias necesarias.',
      icon: 'warning',
      confirmButtonText: 'Entendido'
    });
  }

  private cerrarEdicionDetalle(): void {
    const elementoOrigen = this.elementoOrigenEdicion;
    this.edicionDetalleAbierta = false;
    this.campoDetalleEdicion = null;
    this.indiceDetalleEdicion = -1;
    this.valorDetalleAnterior = null;
    this.valorDetalleNuevo = null;
    this.errorEdicionDetalle = '';
    this.elementoOrigenEdicion = null;
    setTimeout(() => elementoOrigen?.focus());
  }

  incrementaCantidad(idProducto: number, cantidad: number, descuento: number, tipoDescuento: TipoDescuento = 'MANUAL'): void {
    this.proforma.itemsProforma = this.proforma.itemsProforma.map((item: DetalleProforma) => {
      if (idProducto === item.producto.idProducto && Number(item.descuento) === Number(descuento) && item.tipoDescuento === tipoDescuento) {
        item.cantidad = item.cantidad + cantidad;
        item.descuento = descuento;
        item.tipoDescuento = tipoDescuento;
        item.subTotal = item.calcularImporte();
        item.subTotalDescuento = item.calcularImporteDescuento();
        item.nuevoPrecioVenta = item.calcularNuevoPrecioVenta();
      }

      return item;
    });
    this.recalcularTotal();
  }

  cantidadesValidas(): boolean {
    return this.proforma.itemsProforma.every((item: DetalleProforma) =>
      Number.isInteger(Number(item.cantidad)) && Number(item.cantidad) > 0
    );
  }

  recalcularTotal(): void {
    this.proforma.total = this.proforma.calcularTotal();
  }

  createProforma(): void {
    if (!this.cantidadesValidas()) {
      swal.fire('Cantidad Inválida', 'Todos los productos deben tener una cantidad entera mayor a 0.', 'warning');
      return;
    }

    this.isSaving = true;

    if (this.isSaving) {
      this.proforma.noProforma = this.noProforma;
      this.proforma.cliente = this.cliente;
      this.proforma.usuario = this.usuario;
      this.proforma.total = this.proforma.calcularTotal();
      this.prepararMayorista();

      this.proformaService.create(this.proforma).subscribe(response => {
        if (response) {
          const generar = () => this.generarProformaPdf(response.idProforma, this.esProformaMayorista);
          const avisos: string[] = [];
          if (response.esCotizacion) {
            avisos.push(`La cotización ${response.noProforma} es solo de precios: no genera un pedido ni pasa por bodega. `
              + 'Cuando el cliente confirme, conviértela en pedido desde la lista de proformas.');
          }
          if (response.estadoAutorizacion === 'PENDIENTE') {
            avisos.push(`La proforma ${response.noProforma} tiene un descuento mayor a ${this.topeDescuento} %. `
              + 'No se podrá facturar hasta que un administrador la apruebe.');
          }
          if (response.creditoAutorizacion === 'PENDIENTE') {
            avisos.push(`El pedido pasa del límite de crédito del cliente por Q${response.excesoCredito}. `
              + 'No se podrá preparar, entregar ni facturar hasta que un administrador lo autorice.');
          }
          if (avisos.length > 0) {
            swal.fire('Pendiente de autorización', avisos.join(' '), 'info').then(generar);
          } else {
            generar();
          }
        }
      }, error => {
        this.isSaving = false;
        swal.fire(`Error: ${error.error.status}`, `${error.error.message}`, 'error');
      });
    }
  }

  /** Deja el tipo y las notas coherentes con el cliente: lo que no aplica a una minorista no se envía. */
  private prepararMayorista(): void {
    if (this.esProformaMayorista) {
      this.proforma.tipoProforma = 'MAYORISTA';
      this.proforma.observaciones = (this.proforma.observaciones || '').trim() || null;
      this.proforma.fechaEntregaEstimada = this.proforma.fechaEntregaEstimada || null;
      this.proforma.modalidadEntrega = this.proforma.modalidadEntrega || 'RUTA';
      this.proforma.transporte = this.proforma.modalidadEntrega === 'TRANSPORTE' ? (this.proforma.transporte || '').trim() || null : null;
      // Sin crédito en el cliente el pedido es de contado, aunque antes se hubiera elegido crédito.
      this.proforma.condicionPago = this.clienteConCredito && this.proforma.condicionPago === 'CREDITO' ? 'CREDITO' : 'CONTADO';
    } else {
      this.proforma.tipoProforma = 'MINORISTA';
      this.proforma.esCotizacion = false;
      this.proforma.modalidadEntrega = 'RUTA';
      this.proforma.transporte = null;
      this.proforma.condicionPago = 'CONTADO';
      this.proforma.observaciones = null;
      this.proforma.fechaEntregaEstimada = null;
      this.proforma.itemsProforma.forEach(item => item.observacion = null);
    }
  }

  cargarProforma(): void {
    this.activatedRoute.params.subscribe(params => {
      const id = params.proformaId;

      if (id) {
        this.buscarProformaPorId(id);
      }
    });
  }

  buscarProformaPorId(id: number): void {
    this.proformaService.getProforma(id).subscribe(
      response => {
        if (!response.mensaje) {
          this.proformaCargada = response;

          this.cliente = response.cliente;
          this.idClienteDescuentos = this.cliente.idCliente;
          this.nitBusqueda = this.cliente.nit || '';

          this.proforma.idProforma = response.idProforma;
          this.proforma.noProforma = response.noProforma;
          this.proforma.cliente = this.cliente;
          this.proforma.fechaEmision = response.fechaEmision;
          this.proforma.estado = response.estado;
          this.proforma.usuario = response.usuario;
          this.proforma.total = response.total;
          this.proforma.tipoProforma = response.tipoProforma;
          this.proforma.estadoAutorizacion = response.estadoAutorizacion;
          this.proforma.creditoAutorizacion = response.creditoAutorizacion;
          this.proforma.excesoCredito = response.excesoCredito;
          this.proforma.estadoPedido = response.estadoPedido;
          this.proforma.esCotizacion = !!response.esCotizacion;
          this.proforma.modalidadEntrega = response.modalidadEntrega || 'RUTA';
          this.proforma.transporte = response.transporte || null;
          this.proforma.observaciones = response.observaciones;
          this.proforma.fechaEntregaEstimada = response.fechaEntregaEstimada;
          this.proforma.condicionPago = response.condicionPago || 'CONTADO';
          this.proforma.diasCredito = response.diasCredito;
          this.proforma.fechaVencimiento = response.fechaVencimiento;


          this.proforma.itemsProforma = response.itemsProforma.map((itemProforma: DetalleProforma) => {
            const item = new DetalleProforma();

            item.cantidad = itemProforma.cantidad;
            item.subTotal = itemProforma.subTotal;
            item.subTotalDescuento = itemProforma.subTotalDescuento;
            item.producto = itemProforma.producto;
            item.descuento = itemProforma.descuento;
            item.nuevoPrecioVenta = itemProforma.nuevoPrecioVenta;
            item.precioUnitario = itemProforma.precioUnitario;
            item.tipoDescuento = itemProforma.tipoDescuento;
            item.porcentajeSugerido = itemProforma.porcentajeSugerido;
            item.observacion = itemProforma.observacion;

            return item;
          });
          this.recalcularTotal();
          this.actualizarStockDeLineas();
        }
      }, error => {
        swal.fire(`Error: ${error.error.status}`, `${error.error.message}`, 'error');
      }
    );
  }

  /**
   * Los productos de una proforma guardada traen la columna legada `productos.stock`, que ya no se mantiene.
   * Se vuelve a consultar cada producto (con la sucursal activa) para que la edición de cantidad
   * valide contra las existencias reales y no contra ese valor desactualizado.
   */
  actualizarStockDeLineas(): void {
    const items = this.proforma.itemsProforma || [];
    if (items.length === 0) {
      return;
    }

    forkJoin(items.map(item => this.productoService.getProductoByCode(item.producto.codProducto))).subscribe(
      productos => productos.forEach((producto, index) => items[index].producto.stock = producto.stock)
    );
  }

  /** La mayorista abre las dos copias (cliente y tienda); la minorista, el único formato. */
  generarProformaPdf(id: number, ambasCopias = false): void {
    const copias: Array<'CLIENTE' | 'TIENDA'> = ambasCopias ? ['CLIENTE', 'TIENDA'] : ['CLIENTE'];
    forkJoin(copias.map(copia => this.proformaService.getProformaPdf(id, copia))).subscribe(respuestas => {
      respuestas.forEach(response => {
        const url = window.URL.createObjectURL(response.data);
        const a = document.createElement('a');
        document.body.appendChild(a);
        a.setAttribute('style', 'display: none');
        a.setAttribute('target', 'blank');
        a.href = url;
        /*
          opcion para pedir descarga de la respuesta obtenida
          a.download = response.filename;
        */
        window.open(a.toString(), '_blank');
        window.URL.revokeObjectURL(url);
        a.remove();
      });
      location.reload();
    },
      error => {
        this.mostrarErrorGeneracionPdf(error);
      });
  }

  private mostrarErrorGeneracionPdf(error: any): void {
    const mostrar = (detalle: any): void => {
      const estado = detalle && (detalle.status || detalle.code) || error.status || 500;
      const mensaje = detalle && detalle.message
        ? detalle.message
        : 'No fue posible generar el PDF de la proforma.';
      swal.fire(`Error ${estado}`, mensaje, 'error');
    };

    if (error && error.error instanceof Blob) {
      const reader = new FileReader();
      reader.onload = () => {
        try {
          mostrar(JSON.parse(reader.result as string));
        } catch (_) {
          mostrar({ message: reader.result as string });
        }
      };
      reader.onerror = () => mostrar(null);
      reader.readAsText(error.error);
      return;
    }

    mostrar(error && error.error);
  }

  update(): void {
    if (!this.cantidadesValidas()) {
      swal.fire('Cantidad Inválida', 'Todos los productos deben tener una cantidad entera mayor a 0.', 'warning');
      return;
    }

    if (!this.esProformaMayorista || this.proforma.esCotizacion) {
      this.guardarCambios();
      return;
    }

    // Editar una proforma mayorista deja constancia: se pide el motivo y queda en su historial.
    swal.fire({
      title: 'Motivo del cambio',
      input: 'textarea',
      inputLabel: 'Queda en el historial de la proforma',
      inputAttributes: { maxlength: '500' },
      showCancelButton: true,
      confirmButtonText: 'Guardar cambios',
      cancelButtonText: 'Cancelar',
      inputValidator: valor => !valor || !valor.trim() ? 'Indica el motivo del cambio.' : null
    }).then(resultado => {
      if (resultado.isConfirmed) {
        this.guardarCambios(String(resultado.value).trim());
      }
    });
  }

  private guardarCambios(motivo?: string): void {
    this.isSaving = true;
    this.prepararMayorista();
    this.proformaService.update(this.proforma, motivo).subscribe(response => {
      this.generarProformaPdf(response.idProforma, this.esProformaMayorista);
      this.router.navigate(['/proformas/index']);
      swal.fire(response.mensaje, `Proforma ${response.noProforma} ha sido actualizada`, 'info');
    }, error => {
      this.isSaving = false;
      swal.fire('Error', `${error.error.message}`, 'error');
    });
  }
}
