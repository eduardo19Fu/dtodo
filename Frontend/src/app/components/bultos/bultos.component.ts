import { Component, OnInit } from '@angular/core';

import { BultoDto, ClienteEmpacadoDto, LineaPendienteDto, PendienteBultoDto } from '../../dtos/bulto-dto';
import { BultoService } from '../../services/bulto.service';

import Swal from 'sweetalert2';

/**
 * Armar bultos: de un cliente con pedidos empacados se reparte lo empacado en cajas (un bulto puede mezclar pedidos del mismo cliente)
 * y se imprime la etiqueta de 80 mm de cada una.
 */
@Component({
  selector: 'app-bultos',
  templateUrl: './bultos.component.html',
  styleUrls: ['./bultos.component.css', '../shared/management-page.css']
})
export class BultosComponent implements OnInit {

  title = 'Bultos';
  clientes: ClienteEmpacadoDto[] = [];
  idCliente: number = null;
  pendiente: PendienteBultoDto = null;
  cargando = false;
  errorCarga = false;
  trabajando = false;

  constructor(private bultoService: BultoService) { }

  ngOnInit(): void {
    this.cargarClientes();
  }

  cargarClientes(): void {
    this.cargando = true;
    this.errorCarga = false;
    this.bultoService.clientes().subscribe(clientes => {
      this.clientes = clientes;
      this.cargando = false;
    }, () => {
      this.cargando = false;
      this.errorCarga = true;
    });
  }

  elegirCliente(): void {
    this.pendiente = null;
    if (this.idCliente) {
      this.cargarCliente();
    }
  }

  private cargarCliente(): void {
    this.bultoService.delCliente(this.idCliente).subscribe(
      pendiente => this.mostrar(pendiente),
      error => this.fallar('No se pudo cargar el cliente', error));
  }

  private mostrar(pendiente: PendienteBultoDto): void {
    pendiente.lineas.forEach(linea => linea.enEsteBulto = 0);
    this.pendiente = pendiente;
  }

  /** Lo que se pone en el bulto: entero entre cero y lo pendiente de la línea. */
  corregir(linea: LineaPendienteDto): void {
    let cantidad = Math.floor(Number(linea.enEsteBulto));
    if (isNaN(cantidad) || cantidad < 0) {
      cantidad = 0;
    }
    linea.enEsteBulto = Math.min(cantidad, linea.pendiente);
  }

  ponerTodo(): void {
    this.pendiente.lineas.forEach(linea => linea.enEsteBulto = linea.pendiente);
  }

  get unidadesEnEsteBulto(): number {
    return this.pendiente ? this.pendiente.lineas.reduce((suma, linea) => suma + (Number(linea.enEsteBulto) || 0), 0) : 0;
  }

  get unidadesPendientes(): number {
    return this.pendiente ? this.pendiente.lineas.reduce((suma, linea) => suma + linea.pendiente, 0) : 0;
  }

  get pedidosDelBulto(): string {
    if (!this.pendiente) {
      return '';
    }
    const pedidos = this.pendiente.lineas.filter(linea => Number(linea.enEsteBulto) > 0).map(linea => linea.noProforma);
    return pedidos.filter((pedido, indice) => pedidos.indexOf(pedido) === indice).join(', ');
  }

  armarBulto(): void {
    const lineas = this.pendiente.lineas.filter(linea => Number(linea.enEsteBulto) > 0)
      .map(linea => ({ idEmpaqueDetalle: linea.idEmpaqueDetalle, cantidad: Number(linea.enEsteBulto) }));
    this.trabajando = true;
    this.bultoService.crear(this.idCliente, { lineas }).subscribe(bulto => {
      this.trabajando = false;
      this.aviso(`Bulto ${bulto.numero} armado`);
      this.cargarCliente();
      this.cargarClientes();
      this.imprimirEtiqueta(bulto);
    }, error => this.fallar('No se pudo armar el bulto', error));
  }

  imprimirEtiqueta(bulto: BultoDto): void {
    this.bultoService.etiqueta(bulto.idBulto).subscribe(respuesta => {
      const url = window.URL.createObjectURL(respuesta.body);
      window.open(url, '_blank');
      window.setTimeout(() => window.URL.revokeObjectURL(url), 60000);
    }, error => this.fallar('No se pudo generar la etiqueta', error));
  }

  deshacer(bulto: BultoDto): void {
    Swal.fire({
      title: `Deshacer el bulto ${bulto.numero}`,
      text: 'Lo que llevaba vuelve a quedar pendiente de poner en bultos.',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonText: 'Deshacer',
      cancelButtonText: 'Cancelar'
    }).then(resultado => {
      if (!resultado.isConfirmed) {
        return;
      }
      this.trabajando = true;
      this.bultoService.eliminar(bulto.idBulto).subscribe(() => {
        this.trabajando = false;
        this.aviso('Bulto deshecho');
        this.cargarCliente();
      }, error => this.fallar('No se pudo deshacer el bulto', error));
    });
  }

  pedidosDe(bulto: BultoDto): string {
    const pedidos = bulto.lineas.map(linea => linea.noProforma);
    return pedidos.filter((pedido, indice) => pedidos.indexOf(pedido) === indice).join(', ');
  }

  unidadesDe(bulto: BultoDto): number {
    return bulto.lineas.reduce((suma, linea) => suma + linea.cantidad, 0);
  }

  trackLinea(_: number, linea: LineaPendienteDto): number {
    return linea.idEmpaqueDetalle;
  }

  private aviso(titulo: string): void {
    Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: titulo, showConfirmButton: false, timer: 2500 });
  }

  private fallar(titulo: string, error: any): void {
    this.trabajando = false;
    Swal.fire(titulo, error?.error?.message || error?.error?.mensaje || 'Ha ocurrido un error inesperado', 'error');
  }
}
