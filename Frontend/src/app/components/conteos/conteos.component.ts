import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';

import {
  AbrirConteo, CLASES_ESTADO_CONTEO, Conteo, ETIQUETAS_ESTADO_CONTEO, EstadoConteo
} from 'src/app/models/conteo';
import { PaginacionTabla } from 'src/app/models/auxiliar/paginacion-tabla';
import { AuthService } from 'src/app/services/auth.service';
import { BodegaService } from 'src/app/services/bodega.service';
import { ConteoService } from 'src/app/services/conteo.service';
import { MarcaProductoService } from 'src/app/services/marca-producto.service';
import { SucursalService } from 'src/app/services/sucursal.service';
import { TipoProductoService } from 'src/app/services/tipo-producto.service';

@Component({
  selector: 'app-conteos',
  templateUrl: './conteos.component.html',
  styleUrls: ['../bodegas/bodegas.component.css', './conteos.component.css']
})
export class ConteosComponent implements OnInit {

  readonly etiquetas = ETIQUETAS_ESTADO_CONTEO;
  readonly clases = CLASES_ESTADO_CONTEO;
  readonly estados = Object.keys(ETIQUETAS_ESTADO_CONTEO) as EstadoConteo[];

  conteos: Conteo[] = [];
  paginacion = new PaginacionTabla(10);
  estadoFiltro: EstadoConteo | '' = '';
  cargando = false;

  mostrarApertura = false;
  abriendo = false;
  nuevo: AbrirConteo = this.conteoVacio();
  codigos = '';
  ubicaciones: Array<{ id: number; nombre: string }> = [];
  referencias: Array<{ id: number; nombre: string }> = [];

  constructor(
    private conteoService: ConteoService,
    private sucursalService: SucursalService,
    private bodegaService: BodegaService,
    private tipoService: TipoProductoService,
    private marcaService: MarcaProductoService,
    private router: Router,
    public auth: AuthService
  ) { }

  ngOnInit(): void {
    this.cargar(0);
  }

  /** Solo un administrador abre, revisa y aprueba conteos. */
  get esAdmin(): boolean {
    return this.auth.hasRole('ROLE_ADMIN');
  }

  get formularioValido(): boolean {
    if (!this.nuevo.idUbicacion) {
      return false;
    }
    if (this.nuevo.alcance === 'PRODUCTOS') {
      return this.listaDeCodigos().length > 0;
    }
    return this.nuevo.alcance === 'TODO' || !!this.nuevo.idReferencia;
  }

  cargar(page: number): void {
    this.cargando = true;
    this.conteoService.getListado(page, this.paginacion.pageSize, this.estadoFiltro || undefined).subscribe(
      respuesta => {
        this.conteos = respuesta.content;
        this.paginacion.actualizar(respuesta);
        this.cargando = false;
      },
      () => this.cargando = false
    );
  }

  alternarApertura(): void {
    this.mostrarApertura = !this.mostrarApertura;
    if (this.mostrarApertura) {
      this.nuevo = this.conteoVacio();
      this.codigos = '';
      this.cargarUbicaciones();
    }
  }

  cargarUbicaciones(): void {
    this.nuevo.idUbicacion = null;
    this.ubicaciones = [];
    if (this.nuevo.tipoUbicacion === 'SUCURSAL') {
      this.sucursalService.getSucursales().subscribe(lista =>
        this.ubicaciones = lista.map(s => ({ id: s.idSucursal, nombre: s.nombre })));
    } else {
      this.bodegaService.getBodegas(true).subscribe(lista =>
        this.ubicaciones = lista.map(b => ({ id: b.idBodega, nombre: b.nombre })));
    }
  }

  cargarReferencias(): void {
    this.nuevo.idReferencia = null;
    this.referencias = [];
    if (this.nuevo.alcance === 'CATEGORIA') {
      this.tipoService.getTiposProducto().subscribe(lista =>
        this.referencias = lista.map(t => ({ id: t.idTipoProducto, nombre: t.tipoProducto })));
    } else if (this.nuevo.alcance === 'MARCA') {
      this.marcaService.getMarcas().subscribe(lista =>
        this.referencias = lista.map(m => ({ id: m.idMarcaProducto, nombre: m.marca })));
    }
  }

  abrir(): void {
    if (this.abriendo || !this.formularioValido) {
      return;
    }
    this.abriendo = true;
    const request: AbrirConteo = {
      ...this.nuevo,
      codigos: this.nuevo.alcance === 'PRODUCTOS' ? this.listaDeCodigos() : undefined
    };
    this.conteoService.abrir(request).subscribe(
      conteo => {
        this.abriendo = false;
        this.router.navigate(['/conteos', conteo.idConteo]);
      },
      () => this.abriendo = false
    );
  }

  private listaDeCodigos(): string[] {
    return this.codigos.split(/[\n,;]+/).map(c => c.trim()).filter(c => !!c);
  }

  private conteoVacio(): AbrirConteo {
    return { tipoUbicacion: 'SUCURSAL', idUbicacion: null, alcance: 'TODO', idReferencia: null, observaciones: '' };
  }
}
