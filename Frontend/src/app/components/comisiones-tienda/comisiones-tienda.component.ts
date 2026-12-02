import { Component, OnInit } from '@angular/core';
import { HttpResponse } from '@angular/common/http';

import {
  ColaboradorTiendaDto, ComisionTiendaDto, ConfigComisionTiendaDto, FilaTiendaDto
} from '../../dtos/comision-tienda-dto';
import { ComisionTiendaService } from '../../services/comision-tienda.service';

import Swal from 'sweetalert2';

/**
 * Comisión por venta en tienda (solo administrador): quién la cobra, el porcentaje, lo que suma cada colaborador y cada
 * vendedor de ruta en el trimestre y la liquidación trimestral. Se calcula sobre lo facturado; las notas de crédito restan.
 */
@Component({
  selector: 'app-comisiones-tienda',
  templateUrl: './comisiones-tienda.component.html',
  styleUrls: ['./comisiones-tienda.component.css', '../shared/management-page.css']
})
export class ComisionesTiendaComponent implements OnInit {

  title = 'Comisión por venta en tienda';
  anio = new Date().getFullYear();
  trimestre = Math.floor(new Date().getMonth() / 3) + 1;
  avance: ComisionTiendaDto = null;
  config: ConfigComisionTiendaDto = null;
  /** Porcentaje que se está editando; se compara con el vigente para saber si hay cambios. */
  porcentajeEditado: number = null;
  colaboradores: ColaboradorTiendaDto[] = [];
  cargando = false;
  errorCarga = false;
  trabajando = false;
  historialAbierto = false;
  detalleAbierto = false;
  generandoReporte: 'PDF' | 'XLSX' | null = null;

  constructor(private comisionTiendaService: ComisionTiendaService) { }

  ngOnInit(): void {
    this.cargar();
    this.cargarConfiguracion();
    this.cargarColaboradores();
  }

  get liquidado(): boolean {
    return !!this.avance && this.avance.liquidado;
  }

  get etiquetaTrimestre(): string {
    return `Trimestre ${this.trimestre} · ${['enero a marzo', 'abril a junio', 'julio a septiembre', 'octubre a diciembre'][this.trimestre - 1]}`;
  }

  get porcentajeModificado(): boolean {
    return !!this.config && this.porcentajeEditado !== null && Number(this.porcentajeEditado) !== Number(this.config.porcentaje);
  }

  get puedeLiquidar(): boolean {
    return !!this.avance && !this.avance.liquidado && this.avance.trimestreTerminado && this.avance.filas.length > 0 && !this.trabajando;
  }

  get motivoSinLiquidar(): string {
    if (!this.avance || this.avance.liquidado) {
      return '';
    }
    if (!this.avance.trimestreTerminado) {
      return 'El trimestre todavía no termina: la liquidación se habilita el día siguiente a su último día.';
    }
    return this.avance.filas.length === 0 ? 'No hay comisiones que liquidar en este trimestre.' : '';
  }

  cambiarTrimestre(delta: number): void {
    let trimestre = this.trimestre + delta;
    let anio = this.anio;
    if (trimestre < 1) {
      trimestre = 4;
      anio--;
    } else if (trimestre > 4) {
      trimestre = 1;
      anio++;
    }
    this.trimestre = trimestre;
    this.anio = anio;
    this.cargar();
  }

  cargar(): void {
    this.cargando = true;
    this.errorCarga = false;
    this.comisionTiendaService.avance(this.anio, this.trimestre).subscribe(avance => {
      this.avance = avance;
      this.cargando = false;
    }, () => {
      this.cargando = false;
      this.errorCarga = true;
    });
  }

  private cargarConfiguracion(): void {
    this.comisionTiendaService.configuracion().subscribe(config => this.mostrarConfiguracion(config), () => this.config = null);
  }

  private mostrarConfiguracion(config: ConfigComisionTiendaDto): void {
    this.config = config;
    this.porcentajeEditado = config.porcentaje;
  }

  private cargarColaboradores(): void {
    this.comisionTiendaService.colaboradores().subscribe(lista => this.colaboradores = lista, () => this.colaboradores = []);
  }

  // ---- colaboradores

  alternarColaborador(colaborador: ColaboradorTiendaDto): void {
    const activo = !colaborador.activo;
    this.comisionTiendaService.marcarColaborador(colaborador.idUsuario, activo).subscribe(actualizado => {
      colaborador.activo = actualizado.activo;
      this.aviso(actualizado.activo ? 'Comisión activada' : 'Comisión desactivada');
    }, error => this.fallar('No se pudo cambiar', error));
  }

  get cantidadActivos(): number {
    return this.colaboradores.filter(c => c.activo).length;
  }

  // ---- porcentaje

  guardarPorcentaje(): void {
    if (!this.porcentajeModificado) {
      return;
    }
    Swal.fire({
      title: `Cambiar el porcentaje a ${this.porcentajeEditado} %`,
      text: 'No cambia los trimestres ya liquidados.',
      input: 'textarea',
      inputLabel: 'Motivo (opcional, queda registrado)',
      inputAttributes: { maxlength: '500' },
      showCancelButton: true,
      confirmButtonText: 'Guardar',
      cancelButtonText: 'Cancelar'
    }).then(resultado => {
      if (!resultado.isConfirmed) {
        return;
      }
      this.trabajando = true;
      this.comisionTiendaService.guardarPorcentaje(Number(this.porcentajeEditado), String(resultado.value || '').trim() || undefined)
        .subscribe(config => {
          this.trabajando = false;
          this.mostrarConfiguracion(config);
          this.cargar();
          this.aviso('Porcentaje guardado');
        }, error => this.fallar('No se pudo guardar el porcentaje', error));
    });
  }

  descartarPorcentaje(): void {
    this.porcentajeEditado = this.config ? this.config.porcentaje : null;
  }

  // ---- liquidación

  liquidar(): void {
    Swal.fire({
      title: `Liquidar el trimestre ${this.trimestre} de ${this.anio}`,
      text: `Se guardan las comisiones al ${this.avance.porcentaje} % y el trimestre ya no se recalcula.`,
      icon: 'question',
      showCancelButton: true,
      confirmButtonText: 'Liquidar',
      cancelButtonText: 'Cancelar'
    }).then(resultado => {
      if (!resultado.isConfirmed) {
        return;
      }
      this.trabajando = true;
      this.comisionTiendaService.liquidar(this.anio, this.trimestre).subscribe(avance => {
        this.trabajando = false;
        this.avance = avance;
        this.aviso('Trimestre liquidado');
      }, error => this.fallar('No se pudo liquidar', error));
    });
  }

  deshacer(): void {
    Swal.fire({
      title: `Reabrir el trimestre ${this.trimestre} de ${this.anio}`,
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
      this.comisionTiendaService.deshacer(this.anio, this.trimestre, String(resultado.value).trim()).subscribe(avance => {
        this.trabajando = false;
        this.avance = avance;
        this.aviso('Trimestre reabierto');
      }, error => this.fallar('No se pudo reabrir', error));
    });
  }

  // ---- reporte

  descargar(formato: 'PDF' | 'XLSX'): void {
    this.trabajando = true;
    this.generandoReporte = formato;
    this.comisionTiendaService.reporte(this.anio, this.trimestre, formato).subscribe(respuesta => {
      this.trabajando = false;
      this.generandoReporte = null;
      this.entregarArchivo(respuesta, formato);
    }, error => this.fallar('No se pudo generar el reporte', error));
  }

  private entregarArchivo(respuesta: HttpResponse<Blob>, formato: 'PDF' | 'XLSX'): void {
    const url = window.URL.createObjectURL(respuesta.body);
    if (formato === 'PDF') {
      window.open(url, '_blank');
      window.setTimeout(() => window.URL.revokeObjectURL(url), 60000);
      return;
    }
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = `comision_tienda_${this.anio}_T${this.trimestre}.xlsx`;
    document.body.appendChild(enlace);
    enlace.click();
    enlace.remove();
    window.URL.revokeObjectURL(url);
  }

  etiquetaRol(rol: string): string {
    return rol === 'VENDEDOR_RUTA' ? 'Vendedor de ruta' : 'Colaborador';
  }

  trackFila(_: number, fila: FilaTiendaDto): string {
    return `${fila.idUsuario}/${fila.rol}`;
  }

  private aviso(titulo: string): void {
    Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: titulo, showConfirmButton: false, timer: 2500 });
  }

  private fallar(titulo: string, error: any): void {
    this.trabajando = false;
    this.generandoReporte = null;
    Swal.fire(titulo, error?.error?.message || error?.error?.mensaje || 'Ha ocurrido un error inesperado', 'error');
  }
}
