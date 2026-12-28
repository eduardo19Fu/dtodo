import { Component, ElementRef, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

import {
  CLASES_ESTADO_CONTEO, Conteo, DiferenciaConteo, ETIQUETAS_ESTADO_CONTEO, LineaConteo, ResumenConteo
} from 'src/app/models/conteo';
import { PaginacionTabla } from 'src/app/models/auxiliar/paginacion-tabla';
import { AuthService } from 'src/app/services/auth.service';
import { ConteoService } from 'src/app/services/conteo.service';

import Swal from 'sweetalert2';

type Accion = 'revision' | 'reabrir' | 'anular' | 'aprobar';

@Component({
  selector: 'app-detail-conteo',
  templateUrl: './detail-conteo.component.html',
  styleUrls: ['../../bodegas/bodegas.component.css', '../conteos.component.css']
})
export class DetailConteoComponent implements OnInit {

  @ViewChild('campoCodigo') campoCodigo: ElementRef<HTMLInputElement>;
  @ViewChild('campoCantidad') campoCantidad: ElementRef<HTMLInputElement>;

  readonly etiquetas = ETIQUETAS_ESTADO_CONTEO;
  readonly clases = CLASES_ESTADO_CONTEO;

  id: number;
  conteo: Conteo;
  resumen: ResumenConteo;
  lineas: LineaConteo[] = [];
  diferencias: DiferenciaConteo[] = [];
  paginacion = new PaginacionTabla(10);
  vista = 'PENDIENTES';
  filtro = '';
  codigo = '';
  cantidad: number = null;
  guardando = false;
  procesando = false;

  constructor(
    private conteoService: ConteoService,
    private route: ActivatedRoute,
    public auth: AuthService
  ) { }

  ngOnInit(): void {
    this.id = +this.route.snapshot.paramMap.get('id');
    this.cargarConteo();
  }

  get esAdmin(): boolean {
    return this.auth.hasRole('ROLE_ADMIN');
  }

  get capturando(): boolean {
    return !!this.conteo && this.conteo.estado === 'ABIERTO';
  }

  /** Las existencias y diferencias solo las ve el administrador, y solo fuera de la captura (conteo ciego). */
  get revisando(): boolean {
    return !!this.conteo && !this.capturando && this.esAdmin;
  }

  cargarConteo(): void {
    this.conteoService.getConteo(this.id).subscribe(conteo => {
      this.conteo = conteo;
      this.vista = this.capturando || !this.esAdmin ? 'PENDIENTES' : 'TODAS';
      this.cargar(0);
    }, () => { });
  }

  cargar(page: number): void {
    const size = this.paginacion.pageSize;
    if (this.revisando) {
      this.conteoService.getResumen(this.id).subscribe(resumen => this.resumen = resumen, () => { });
      this.conteoService.getDiferencias(this.id, this.vista, this.filtro, page, size).subscribe(respuesta => {
        this.diferencias = respuesta.content;
        this.paginacion.actualizar(respuesta);
      }, () => { });
      return;
    }
    this.conteoService.getLineas(this.id, this.vista, this.filtro, page, size).subscribe(respuesta => {
      this.lineas = respuesta.content;
      this.paginacion.actualizar(respuesta);
    }, () => { });
  }

  /** El lector de código termina en Enter: se pasa a la cantidad. */
  irACantidad(): void {
    if (this.codigo.trim()) {
      this.campoCantidad.nativeElement.focus();
    }
  }

  guardarPorCodigo(): void {
    if (!this.codigo.trim() || !this.cantidadValida(this.cantidad)) {
      return;
    }
    this.guardar({ codigo: this.codigo.trim(), cantidad: this.cantidad }, () => {
      this.codigo = '';
      this.cantidad = null;
      this.campoCodigo.nativeElement.focus();
    });
  }

  guardarLinea(linea: LineaConteo): void {
    if (!this.cantidadValida(linea.captura)) {
      return;
    }
    this.guardar({ idProducto: linea.idProducto, cantidad: linea.captura });
  }

  cantidadValida(valor: number): boolean {
    return valor !== null && valor !== undefined && Number.isInteger(valor) && valor >= 0;
  }

  cambiarEstado(accion: Accion): void {
    if (this.procesando) {
      return;
    }
    const textos: Record<Accion, { titulo: string; texto: string; boton: string }> = {
      revision: {
        titulo: '¿Enviar a revisión?',
        texto: `Se detiene la captura. Faltan ${this.conteo.totalLineas - this.conteo.lineasContadas} producto(s) por contar; ` +
          'los no contados no se ajustan.',
        boton: 'Sí, enviar'
      },
      reabrir: { titulo: '¿Reabrir el conteo?', texto: 'Se podrá volver a contar.', boton: 'Sí, reabrir' },
      anular: { titulo: '¿Anular el conteo?', texto: 'No cambia ninguna existencia y no se puede deshacer.', boton: 'Sí, anular' },
      aprobar: {
        titulo: '¿Aprobar y ajustar el inventario?',
        texto: 'Las diferencias se sumarán a las existencias actuales. No se puede deshacer.',
        boton: 'Sí, aprobar'
      }
    };
    Swal.fire({
      title: textos[accion].titulo,
      text: textos[accion].texto,
      icon: 'warning',
      showCancelButton: true,
      confirmButtonText: textos[accion].boton,
      cancelButtonText: 'Volver'
    }).then(resultado => {
      if (!resultado.isConfirmed) {
        return;
      }
      this.procesando = true;
      this.conteoService.cambiarEstado(this.id, accion).subscribe(
        () => {
          this.procesando = false;
          this.cargarConteo();
        },
        () => this.procesando = false
      );
    });
  }

  private guardar(captura: { idProducto?: number; codigo?: string; cantidad: number }, alTerminar?: () => void): void {
    if (this.guardando) {
      return;
    }
    this.guardando = true;
    this.conteoService.capturar(this.id, captura).subscribe(
      linea => {
        this.guardando = false;
        Swal.fire({
          toast: true, position: 'top-end', icon: 'success', timer: 1800, showConfirmButton: false,
          title: `${linea.nombre}: ${linea.cantidadContada}`
        });
        if (alTerminar) {
          alTerminar();
        }
        this.conteoService.getConteo(this.id).subscribe(conteo => this.conteo = conteo, () => { });
        this.cargar(this.paginacion.paginaActual);
      },
      () => this.guardando = false
    );
  }
}
