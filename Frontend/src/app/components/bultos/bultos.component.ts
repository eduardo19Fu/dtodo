import { Component, OnInit } from '@angular/core';

import { BultoDto, ClienteEmpacadoDto } from '../../dtos/bulto-dto';
import { BultoService } from '../../services/bulto.service';

import Swal from 'sweetalert2';

/**
 * Bultos de los pedidos empacados: se repasa lo que lleva cada caja y se reimprime su etiqueta de 80 mm. Los bultos se arman durante el
 * empaque, en la pantalla «Empacar pedido».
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
  bultos: BultoDto[] = null;
  cargando = false;
  errorCarga = false;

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
    this.bultos = null;
    if (this.idCliente) {
      this.bultoService.delCliente(this.idCliente).subscribe(
        bultos => this.bultos = bultos,
        error => this.fallar('No se pudo cargar el cliente', error));
    }
  }

  imprimirEtiqueta(bulto: BultoDto): void {
    this.bultoService.etiqueta(bulto.idBulto).subscribe(respuesta => {
      const url = window.URL.createObjectURL(respuesta.body);
      window.open(url, '_blank');
      window.setTimeout(() => window.URL.revokeObjectURL(url), 60000);
    }, error => this.fallar('No se pudo generar la etiqueta', error));
  }

  pedidosDe(bulto: BultoDto): string {
    const pedidos = bulto.lineas.map(linea => linea.noProforma);
    return pedidos.filter((pedido, indice) => pedidos.indexOf(pedido) === indice).join(', ');
  }

  unidadesDe(bulto: BultoDto): number {
    return bulto.lineas.reduce((suma, linea) => suma + linea.cantidad, 0);
  }

  private fallar(titulo: string, error: any): void {
    Swal.fire(titulo, error?.error?.message || error?.error?.mensaje || 'Ha ocurrido un error inesperado', 'error');
  }
}
