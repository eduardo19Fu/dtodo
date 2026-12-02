import { Component, ElementRef, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

import {
  CuentaEmpaqueDto, EmpaqueDto, ETIQUETAS_MOTIVO_FALTANTE, LineaEmpaqueDto, MotivoFaltante
} from '../../dtos/empaque-dto';
import { AuthService } from '../../services/auth.service';
import { EmpaqueService } from '../../services/empaque.service';

import Swal from 'sweetalert2';

/**
 * Empacar un pedido: bodega cuenta lo que empaca de cada producto (a mano, con el escáner como ayuda para ubicarlo), explica lo que falta
 * y cierra el empaque. Al cerrar se descuenta el inventario y la proforma queda con lo empacado.
 */
@Component({
  selector: 'app-empaque-pedido',
  templateUrl: './empaque-pedido.component.html',
  styleUrls: ['./empaque-pedido.component.css', '../shared/management-page.css']
})
export class EmpaquePedidoComponent implements OnInit {

  title = 'Empacar pedido';
  empaque: EmpaqueDto = null;
  cargando = false;
  errorCarga: string = null;
  trabajando = false;
  /** Lo que el escáner o el teclado escribió en el campo de búsqueda. */
  codigo = '';
  mensajeEscaneo: { texto: string; ok: boolean } = null;
  /** La línea que se acaba de tocar con el escáner, para resaltarla un momento. */
  lineaResaltada: number = null;
  readonly motivos = (Object.keys(ETIQUETAS_MOTIVO_FALTANTE) as MotivoFaltante[]).map(clave => ({ clave, texto: ETIQUETAS_MOTIVO_FALTANTE[clave] }));

  @ViewChild('campoEscaner') campoEscaner: ElementRef<HTMLInputElement>;

  constructor(private route: ActivatedRoute, private empaqueService: EmpaqueService, public auth: AuthService) { }

  ngOnInit(): void {
    this.cargar();
  }

  get abierto(): boolean {
    return !!this.empaque && this.empaque.estado === 'ABIERTO';
  }

  get esAdmin(): boolean {
    return this.auth.hasRole('ROLE_ADMIN');
  }

  /** Solo se reabre mientras el pedido sigue empacado (no ha salido a ruta). */
  get puedeReabrir(): boolean {
    return this.esAdmin && !!this.empaque && this.empaque.estado === 'CERRADO' && this.empaque.estadoPedido === 'EMPACADA';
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
    return this.abierto && !this.trabajando && this.totalEmpacadas > 0 && this.motivosCompletos;
  }

  /** Todo lo que falta tiene su motivo y, si es «Otro», su explicación. */
  get motivosCompletos(): boolean {
    return this.empaque.lineas.every(linea => this.falta(linea) <= 0 || (!!linea.motivoFaltante
      && (linea.motivoFaltante !== 'OTRO' || !!(linea.observacionFaltante && linea.observacionFaltante.trim()))));
  }

  get motivoSinCerrar(): string {
    if (!this.abierto) {
      return '';
    }
    if (this.totalEmpacadas === 0) {
      return 'Cuenta al menos un producto para poder cerrar el empaque.';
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
      this.empaque = empaque;
      this.cargando = false;
      this.enfocarEscaner();
    }, error => {
      this.cargando = false;
      this.errorCarga = this.mensajeDe(error);
    });
  }

  // ---- conteo

  /** Corrige lo empacado dentro de lo posible: entero, de 0 a lo pedido. */
  corregir(linea: LineaEmpaqueDto): void {
    let cantidad = Math.floor(Number(linea.cantidadEmpacada));
    if (isNaN(cantidad) || cantidad < 0) {
      cantidad = 0;
    }
    linea.cantidadEmpacada = Math.min(cantidad, linea.cantidadPedida);
    if (this.falta(linea) <= 0) {
      linea.motivoFaltante = null;
      linea.observacionFaltante = null;
    }
  }

  completarTodo(): void {
    this.empaque.lineas.forEach(linea => {
      linea.cantidadEmpacada = linea.cantidadPedida;
      linea.motivoFaltante = null;
      linea.observacionFaltante = null;
    });
  }

  /**
   * El escáner (o el teclado) identifica el producto: suma una unidad a la primera línea con ese código que todavía no está completa.
   * El conteo real sigue siendo a mano: algunos productos no tienen código de barras o lo comparten con otro.
   */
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
    linea.cantidadEmpacada = (Number(linea.cantidadEmpacada) || 0) + 1;
    if (this.falta(linea) <= 0) {
      linea.motivoFaltante = null;
      linea.observacionFaltante = null;
    }
    this.lineaResaltada = linea.idEmpaqueDetalle;
    this.mensajeEscaneo = { texto: `${linea.producto}: ${linea.cantidadEmpacada} de ${linea.cantidadPedida}`, ok: true };
    this.enfocarEscaner();
  }

  private enfocarEscaner(): void {
    window.setTimeout(() => this.campoEscaner && this.campoEscaner.nativeElement && this.campoEscaner.nativeElement.focus(), 0);
  }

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

  // ---- guardar, cerrar, reabrir

  guardar(): void {
    this.trabajando = true;
    this.empaqueService.guardar(this.empaque.idEmpaque, this.cuenta()).subscribe(empaque => {
      this.trabajando = false;
      this.empaque = empaque;
      this.aviso('Avance guardado');
    }, error => this.fallar('No se pudo guardar', error));
  }

  cerrar(): void {
    const faltantes = this.lineasConFaltante;
    const texto = faltantes === 0
      ? 'Se descuenta el inventario y el pedido pasa a «Empacado».'
      : `Hay ${faltantes} ${faltantes === 1 ? 'producto' : 'productos'} con faltante: la proforma se corrige a lo empacado y lo que falta queda registrado como no despachado.`;
    Swal.fire({
      title: `Cerrar el empaque del pedido ${this.empaque.noProforma}`,
      text: texto,
      icon: 'question',
      showCancelButton: true,
      confirmButtonText: 'Cerrar empaque',
      cancelButtonText: 'Seguir contando'
    }).then(resultado => {
      if (!resultado.isConfirmed) {
        return;
      }
      this.trabajando = true;
      this.empaqueService.cerrar(this.empaque.idEmpaque, this.cuenta()).subscribe(empaque => {
        this.trabajando = false;
        this.empaque = empaque;
        this.aviso('Empaque cerrado');
      }, error => this.fallar('No se pudo cerrar el empaque', error));
    });
  }

  reabrir(): void {
    Swal.fire({
      title: `Reabrir el empaque del pedido ${this.empaque.noProforma}`,
      text: 'Se devuelve el inventario, se restaura la proforma y el pedido regresa a «Listo para empaque».',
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
        this.empaque = empaque;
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
