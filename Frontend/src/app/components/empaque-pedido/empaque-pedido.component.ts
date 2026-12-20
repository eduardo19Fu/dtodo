import { Component, ElementRef, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { EMPTY, Observable, Subject, Subscription } from 'rxjs';
import { catchError, concatMap, tap } from 'rxjs/operators';

import { BultoDto, LineaBultoDto } from '../../dtos/bulto-dto';
import {
  CuentaEmpaqueDto, EmpaqueDto, ETIQUETAS_MOTIVO_FALTANTE, LineaEmpaqueDto, MotivoFaltante
} from '../../dtos/empaque-dto';
import { AuthService } from '../../services/auth.service';
import { BultoService } from '../../services/bulto.service';
import { EmpaqueService } from '../../services/empaque.service';

import Swal from 'sweetalert2';
import { mostrarAlertaExistencias } from '../../utils/alerta-existencias';

interface Operacion {
  peticion: () => Observable<EmpaqueDto>;
  titulo: string;
  alExito?: (empaque: EmpaqueDto) => void;
}

/**
 * Empacar un pedido. Lo que se empaca va entrando al bulto (caja) abierto: cada producto que se escanea o se agrega suma a la caja que se está
 * llenando, siempre a la vista. Al cerrar la caja sale su etiqueta («Bulto n de N») y se abre la siguiente. Lo empacado de cada producto es la
 * suma de sus bultos. Al terminar se cierra el empaque: se descuenta el inventario y la proforma queda con lo empacado.
 */
@Component({
  selector: 'app-empaque-pedido',
  templateUrl: './empaque-pedido.component.html',
  styleUrls: ['./empaque-pedido.component.css', '../shared/management-page.css']
})
export class EmpaquePedidoComponent implements OnInit, OnDestroy {

  title = 'Empacar pedido';
  empaque: EmpaqueDto = null;
  cargando = false;
  errorCarga: string = null;
  /** Operaciones en curso o en cola: el escáner puede mandar varias seguidas y se atienden en orden. */
  pendientes = 0;
  trabajando = false;
  codigo = '';
  mensajeEscaneo: { texto: string; ok: boolean } = null;
  lineaResaltada: number = null;
  /** Las cajas estimadas que se están escribiendo. */
  cajas: number = null;
  /** Unidades que se escribieron para agregar al bulto, por línea; vacío es 1. */
  agregar: { [idEmpaqueDetalle: number]: number } = {};
  readonly motivos = (Object.keys(ETIQUETAS_MOTIVO_FALTANTE) as MotivoFaltante[]).map(clave => ({ clave, texto: ETIQUETAS_MOTIVO_FALTANTE[clave] }));

  @ViewChild('campoEscaner') campoEscaner: ElementRef<HTMLInputElement>;

  private operaciones$ = new Subject<Operacion>();
  private suscripcion = new Subscription();

  constructor(private route: ActivatedRoute, private empaqueService: EmpaqueService, private bultoService: BultoService,
              public auth: AuthService) { }

  ngOnInit(): void {
    this.suscripcion.add(this.operaciones$.pipe(concatMap(operacion => operacion.peticion().pipe(
      tap(empaque => {
        this.mostrar(empaque);
        if (operacion.alExito) {
          operacion.alExito(empaque);
        }
        this.pendientes--;
      }),
      catchError(error => {
        this.pendientes--;
        this.fallar(operacion.titulo, error);
        return EMPTY;
      })
    ))).subscribe());
    this.cargar();
  }

  ngOnDestroy(): void {
    this.suscripcion.unsubscribe();
  }

  private ejecutar(operacion: Operacion): void {
    this.pendientes++;
    this.operaciones$.next(operacion);
  }

  private mostrar(empaque: EmpaqueDto): void {
    this.empaque = empaque;
    if (empaque.cajasEstimadas !== null && empaque.cajasEstimadas !== undefined) {
      this.cajas = empaque.cajasEstimadas;
    }
  }

  /** La línea pide más de lo que hay hoy en la sucursal (solo mientras el empaque está abierto). */
  sinExistencias(linea: LineaEmpaqueDto): boolean {
    return this.abierto && !linea.lineaEliminada && linea.existenciaSucursal !== null && linea.existenciaSucursal !== undefined
      && linea.existenciaSucursal < linea.cantidadPedida;
  }

  /** Al abrir el empaque avisa qué productos no tienen existencias para lo pedido; se empaca menos y se registra el faltante. */
  private avisarSinExistencias(): void {
    if (!this.empaque) {
      return;
    }
    mostrarAlertaExistencias(this.empaque.lineas.filter(linea => this.sinExistencias(linea)).map(linea => ({
      codigo: linea.codigo,
      nombre: linea.producto,
      solicitadas: linea.cantidadPedida,
      disponibles: Number(linea.existenciaSucursal)
    })),
    'Este pedido tiene productos sin las existencias necesarias en esta sucursal.',
    'Las filas afectadas están en rojo. Empaque solo lo que haya y registre el faltante con su motivo.');
  }

  get ocupado(): boolean {
    return this.pendientes > 0 || this.trabajando;
  }

  get abierto(): boolean {
    return !!this.empaque && this.empaque.estado === 'ABIERTO';
  }

  get esAdmin(): boolean {
    return this.auth.hasRole('ROLE_ADMIN');
  }

  get puedeReabrir(): boolean {
    return this.esAdmin && !!this.empaque && this.empaque.estado === 'CERRADO' && this.empaque.estadoPedido === 'EMPACADA';
  }

  get bultoAbierto(): BultoDto {
    return this.empaque ? this.empaque.bultos.find(bulto => bulto.estado === 'ABIERTO') || null : null;
  }

  get bultosCerrados(): BultoDto[] {
    return this.empaque ? this.empaque.bultos.filter(bulto => bulto.estado === 'CERRADO') : [];
  }

  get unidadesBultoAbierto(): number {
    const bulto = this.bultoAbierto;
    return bulto ? bulto.lineas.reduce((suma, linea) => suma + linea.cantidad, 0) : 0;
  }

  /** El número que llevará el bulto en el que se está empacando. */
  get numeroBultoActual(): number {
    const bulto = this.bultoAbierto;
    if (bulto) {
      return bulto.numero;
    }
    return this.empaque ? this.empaque.bultos.length + 1 : 1;
  }

  get cajasValidas(): boolean {
    return Number(this.cajas) >= 1 && Math.floor(Number(this.cajas)) === Number(this.cajas);
  }

  get cajasModificadas(): boolean {
    return !!this.empaque && this.cajasValidas && Number(this.cajas) !== this.empaque.cajasEstimadas;
  }

  get puedeCerrarBulto(): boolean {
    return this.abierto && this.unidadesBultoAbierto > 0 && !!this.empaque.cajasEstimadas && !this.ocupado;
  }

  get motivoSinCerrarBulto(): string {
    if (!this.abierto || this.unidadesBultoAbierto === 0) {
      return '';
    }
    return this.empaque.cajasEstimadas ? '' : 'Indica cuántas cajas estimas para poder cerrar el primer bulto.';
  }

  get etiquetasDesactualizadas(): BultoDto[] {
    return this.bultosCerrados.filter(bulto => bulto.etiquetaDesactualizada);
  }

  get totalPedidas(): number {
    return this.empaque ? this.empaque.lineas.reduce((suma, linea) => suma + linea.cantidadPedida, 0) : 0;
  }

  get totalEmpacadas(): number {
    return this.empaque ? this.empaque.lineas.reduce((suma, linea) => suma + (Number(linea.cantidadEmpacada) || 0), 0) : 0;
  }

  get lineasConFaltante(): number {
    return this.empaque ? this.empaque.lineas.filter(linea => this.falta(linea) > 0).length : 0;
  }

  get puedeCerrar(): boolean {
    return this.abierto && !this.ocupado && this.totalEmpacadas > 0 && this.unidadesBultoAbierto === 0 && this.motivosCompletos;
  }

  get motivosCompletos(): boolean {
    return this.empaque.lineas.every(linea => this.falta(linea) <= 0 || (!!linea.motivoFaltante
      && (linea.motivoFaltante !== 'OTRO' || !!(linea.observacionFaltante && linea.observacionFaltante.trim()))));
  }

  get motivoSinCerrar(): string {
    if (!this.abierto) {
      return '';
    }
    if (this.totalEmpacadas === 0) {
      return 'Agrega al menos un producto a un bulto para poder cerrar el empaque.';
    }
    if (this.unidadesBultoAbierto > 0) {
      return `El bulto ${this.numeroBultoActual} sigue abierto: ciérralo (sale su etiqueta) antes de cerrar el empaque.`;
    }
    return this.motivosCompletos ? '' : 'Indica por qué faltó cada producto incompleto.';
  }

  falta(linea: LineaEmpaqueDto): number {
    return linea.cantidadPedida - (Number(linea.cantidadEmpacada) || 0);
  }

  etiquetaMotivo(motivo: MotivoFaltante | null): string {
    return motivo ? ETIQUETAS_MOTIVO_FALTANTE[motivo] : '';
  }

  cargar(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.cargando = true;
    this.errorCarga = null;
    this.empaqueService.abrir(id).subscribe(empaque => {
      this.mostrar(empaque);
      this.cargando = false;
      this.avisarSinExistencias();
      this.enfocarEscaner();
    }, error => {
      this.cargando = false;
      this.errorCarga = this.mensajeDe(error);
    });
  }

  // ---- cajas estimadas

  guardarCajas(): void {
    if (!this.cajasValidas) {
      return;
    }
    this.ejecutar({
      titulo: 'No se pudieron guardar las cajas',
      peticion: () => this.empaqueService.fijarCajas(this.empaque.idEmpaque, Number(this.cajas)),
      alExito: () => this.aviso('Cajas guardadas')
    });
  }

  // ---- empacar: cada producto entra al bulto abierto

  /** Unidades que se agregarían de una línea: lo escrito (1 si está vacío), nunca más de lo que falta. */
  cantidadAgregar(linea: LineaEmpaqueDto): number {
    const escrita = Math.floor(Number(this.agregar[linea.idEmpaqueDetalle]));
    return isNaN(escrita) || escrita < 1 ? 1 : escrita;
  }

  puedeAgregar(linea: LineaEmpaqueDto): boolean {
    return this.abierto && this.falta(linea) > 0 && this.cantidadAgregar(linea) <= this.falta(linea);
  }

  agregarAlBulto(linea: LineaEmpaqueDto, cantidad?: number): void {
    const unidades = cantidad || this.cantidadAgregar(linea);
    this.ejecutar({
      titulo: 'No se pudo agregar al bulto',
      peticion: () => this.empaqueService.agregarAlBulto(this.empaque.idEmpaque, linea.idEmpaqueDetalle, unidades),
      alExito: () => {
        this.lineaResaltada = linea.idEmpaqueDetalle;
        this.agregar[linea.idEmpaqueDetalle] = null;
      }
    });
  }

  agregarElResto(linea: LineaEmpaqueDto): void {
    if (this.falta(linea) > 0) {
      this.agregarAlBulto(linea, this.falta(linea));
    }
  }

  /** El escáner (o el teclado) identifica el producto y suma una unidad al bulto abierto. El conteo real puede hacerse a mano. */
  escanear(): void {
    const buscado = (this.codigo || '').trim().toLowerCase();
    this.codigo = '';
    if (!buscado || !this.abierto) {
      return;
    }
    const coincidentes = this.empaque.lineas.filter(linea => (linea.codigo || '').toLowerCase() === buscado);
    if (coincidentes.length === 0) {
      this.mensajeEscaneo = { texto: `El código ${buscado} no está en este pedido.`, ok: false };
      this.enfocarEscaner();
      return;
    }
    const linea = coincidentes.find(candidata => this.falta(candidata) > 0);
    if (!linea) {
      this.mensajeEscaneo = { texto: `${coincidentes[0].producto} ya está completo.`, ok: false };
      this.enfocarEscaner();
      return;
    }
    this.mensajeEscaneo = { texto: `${linea.producto}: +1 al bulto ${this.numeroBultoActual}`, ok: true };
    this.agregarAlBulto(linea, 1);
    this.enfocarEscaner();
  }

  private enfocarEscaner(): void {
    window.setTimeout(() => this.campoEscaner && this.campoEscaner.nativeElement && this.campoEscaner.nativeElement.focus(), 0);
  }

  // ---- corregir lo que lleva un bulto

  corregirEnBulto(bulto: BultoDto, linea: LineaBultoDto, nuevaCantidad: number): void {
    const cantidad = Math.max(0, Math.floor(Number(nuevaCantidad)) || 0);
    if (cantidad === linea.cantidad) {
      return;
    }
    this.ejecutar({
      titulo: 'No se pudo corregir el bulto',
      peticion: () => this.empaqueService.fijarEnBulto(this.empaque.idEmpaque, bulto.idBulto, linea.idEmpaqueDetalle, cantidad)
    });
  }

  quitarDelBulto(bulto: BultoDto, linea: LineaBultoDto): void {
    this.corregirEnBulto(bulto, linea, 0);
  }

  // ---- cerrar bulto, etiqueta y deshacer

  cerrarBulto(): void {
    const numero = this.numeroBultoActual;
    this.ejecutar({
      titulo: 'No se pudo cerrar el bulto',
      peticion: () => this.empaqueService.cerrarBulto(this.empaque.idEmpaque),
      alExito: empaque => {
        this.aviso(`Bulto ${numero} cerrado`);
        if (empaque.bultoCerrado) {
          this.imprimirEtiqueta(empaque.bultoCerrado);
        }
        this.enfocarEscaner();
      }
    });
  }

  imprimirEtiqueta(idBulto: number): void {
    this.bultoService.etiqueta(idBulto).subscribe(respuesta => {
      const url = window.URL.createObjectURL(respuesta.body);
      window.open(url, '_blank');
      window.setTimeout(() => window.URL.revokeObjectURL(url), 60000);
    }, error => this.fallar('No se pudo generar la etiqueta', error));
  }

  /** Solo se deshace el último bulto, para que los números de las etiquetas no cambien. */
  puedeDeshacer(bulto: BultoDto): boolean {
    return this.abierto && !this.ocupado && this.empaque.bultos[this.empaque.bultos.length - 1] === bulto;
  }

  deshacerBulto(bulto: BultoDto): void {
    Swal.fire({
      title: `Deshacer el bulto ${bulto.numero}`,
      text: 'Lo que llevaba vuelve a quedar sin empacar.',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonText: 'Deshacer',
      cancelButtonText: 'Cancelar'
    }).then(resultado => {
      if (resultado.isConfirmed) {
        this.ejecutar({
          titulo: 'No se pudo deshacer el bulto',
          peticion: () => this.empaqueService.eliminarBulto(this.empaque.idEmpaque, bulto.idBulto),
          alExito: () => this.aviso('Bulto deshecho')
        });
      }
    });
  }

  // ---- motivos, cerrar y reabrir el empaque

  private cuenta(): CuentaEmpaqueDto {
    return {
      lineas: this.empaque.lineas.map(linea => ({
        idEmpaqueDetalle: linea.idEmpaqueDetalle,
        cantidadEmpacada: Number(linea.cantidadEmpacada) || 0,
        motivoFaltante: this.falta(linea) > 0 ? linea.motivoFaltante : null,
        observacionFaltante: this.falta(linea) > 0 ? linea.observacionFaltante : null
      }))
    };
  }

  guardar(): void {
    this.trabajando = true;
    this.empaqueService.guardar(this.empaque.idEmpaque, this.cuenta()).subscribe(empaque => {
      this.trabajando = false;
      this.mostrar(empaque);
      this.aviso('Motivos guardados');
    }, error => this.fallar('No se pudo guardar', error));
  }

  cerrar(): void {
    const faltantes = this.lineasConFaltante;
    const cajas = this.bultosCerrados.length;
    const texto = (faltantes === 0
      ? 'Se descuenta el inventario y el pedido pasa a «Empacado».'
      : `Hay ${faltantes} ${faltantes === 1 ? 'producto' : 'productos'} con faltante: la proforma se corrige a lo empacado y lo que falta queda registrado como no despachado.`)
      + ` El pedido queda con ${cajas} ${cajas === 1 ? 'bulto' : 'bultos'}.`;
    Swal.fire({
      title: `Cerrar el empaque del pedido ${this.empaque.noProforma}`,
      text: texto,
      icon: 'question',
      showCancelButton: true,
      confirmButtonText: 'Cerrar empaque',
      cancelButtonText: 'Seguir empacando'
    }).then(resultado => {
      if (!resultado.isConfirmed) {
        return;
      }
      this.trabajando = true;
      this.empaqueService.cerrar(this.empaque.idEmpaque, this.cuenta()).subscribe(empaque => {
        this.trabajando = false;
        this.mostrar(empaque);
        this.aviso('Empaque cerrado');
        if (this.etiquetasDesactualizadas.length > 0) {
          Swal.fire('Hay etiquetas por reimprimir',
            `El pedido quedó con ${empaque.cajasEstimadas} bultos y ${this.etiquetasDesactualizadas.length === 1 ? 'una etiqueta dice' : this.etiquetasDesactualizadas.length + ' etiquetas dicen'} otro total. Reimprímelas desde la lista de bultos.`,
            'info');
        }
      }, error => this.fallar('No se pudo cerrar el empaque', error));
    });
  }

  reabrir(): void {
    Swal.fire({
      title: `Reabrir el empaque del pedido ${this.empaque.noProforma}`,
      text: 'Se devuelve el inventario, se restaura la proforma y el pedido regresa a «Listo para empaque». Los bultos se conservan.',
      input: 'textarea',
      inputLabel: 'Motivo (obligatorio, queda registrado)',
      inputAttributes: { maxlength: '500' },
      showCancelButton: true,
      confirmButtonText: 'Reabrir',
      cancelButtonText: 'Cancelar',
      inputValidator: valor => !valor || !valor.trim() ? 'Indica el motivo.' : null
    }).then(resultado => {
      if (!resultado.isConfirmed) {
        return;
      }
      this.trabajando = true;
      this.empaqueService.reabrir(this.empaque.idEmpaque, String(resultado.value).trim()).subscribe(empaque => {
        this.trabajando = false;
        this.mostrar(empaque);
        this.aviso('Empaque reabierto');
        this.enfocarEscaner();
      }, error => this.fallar('No se pudo reabrir', error));
    });
  }

  trackLinea(_: number, linea: LineaEmpaqueDto): number {
    return linea.idEmpaqueDetalle;
  }

  private mensajeDe(error: any): string {
    return error?.error?.message || error?.error?.mensaje || 'Ha ocurrido un error inesperado';
  }

  private aviso(titulo: string): void {
    Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: titulo, showConfirmButton: false, timer: 2500 });
  }

  private fallar(titulo: string, error: any): void {
    this.trabajando = false;
    Swal.fire(titulo, this.mensajeDe(error), 'error');
  }
}
