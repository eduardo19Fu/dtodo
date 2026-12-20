import { Component, OnInit } from '@angular/core';
import { HttpResponse } from '@angular/common/http';

import { ETIQUETAS_MOTIVO_FALTANTE, MotivoFaltante, NoDespachadoDto } from '../../dtos/empaque-dto';
import { EmpaqueService } from '../../services/empaque.service';

import Swal from 'sweetalert2';

/** Productos que no se despacharon al cerrar los empaques, por fechas, con el reporte en PDF y Excel. */
@Component({
  selector: 'app-no-despachados',
  templateUrl: './no-despachados.component.html',
  styleUrls: ['./no-despachados.component.css', '../shared/management-page.css']
})
export class NoDespachadosComponent implements OnInit {

  title = 'Productos no despachados';
  desde = '';
  hasta = '';
  filas: NoDespachadoDto[] = [];
  cargando = false;
  errorCarga = false;
  generandoReporte: 'PDF' | 'XLSX' | null = null;

  constructor(private empaqueService: EmpaqueService) { }

  ngOnInit(): void {
    const hoy = new Date();
    this.hasta = this.formatoFecha(hoy);
    this.desde = this.formatoFecha(new Date(hoy.getFullYear(), hoy.getMonth(), 1));
    this.cargar();
  }

  private formatoFecha(fecha: Date): string {
    const mes = `${fecha.getMonth() + 1}`.padStart(2, '0');
    const dia = `${fecha.getDate()}`.padStart(2, '0');
    return `${fecha.getFullYear()}-${mes}-${dia}`;
  }

  get fechasValidas(): boolean {
    return !this.desde || !this.hasta || this.desde <= this.hasta;
  }

  get totalFaltante(): number {
    return this.filas.reduce((suma, fila) => suma + fila.faltante, 0);
  }

  etiquetaMotivo(motivo: MotivoFaltante): string {
    return ETIQUETAS_MOTIVO_FALTANTE[motivo] || '';
  }

  cargar(): void {
    if (!this.fechasValidas) {
      return;
    }
    this.cargando = true;
    this.errorCarga = false;
    this.empaqueService.noDespachados({ desde: this.desde, hasta: this.hasta }).subscribe(filas => {
      this.filas = filas;
      this.cargando = false;
    }, () => {
      this.cargando = false;
      this.errorCarga = true;
    });
  }

  /** Vuelve al mes en curso. */
  restablecer(): void {
    const hoy = new Date();
    this.hasta = this.formatoFecha(hoy);
    this.desde = this.formatoFecha(new Date(hoy.getFullYear(), hoy.getMonth(), 1));
    this.cargar();
  }

  descargar(formato: 'PDF' | 'XLSX'): void {
    this.generandoReporte = formato;
    this.empaqueService.reporteNoDespachados({ desde: this.desde, hasta: this.hasta }, formato).subscribe(respuesta => {
      this.generandoReporte = null;
      this.entregarArchivo(respuesta, formato);
    }, error => {
      this.generandoReporte = null;
      Swal.fire('No se pudo generar el reporte', error?.error?.message || 'Ha ocurrido un error inesperado', 'error');
    });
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
    enlace.download = 'no_despachados.xlsx';
    document.body.appendChild(enlace);
    enlace.click();
    enlace.remove();
    window.URL.revokeObjectURL(url);
  }

  trackFila(indice: number): number {
    return indice;
  }
}
