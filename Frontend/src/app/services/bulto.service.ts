import { Injectable } from '@angular/core';
import { HttpClient, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';

import { BultoDto, ClienteEmpacadoDto, CrearBultoDto, PendienteBultoDto } from '../dtos/bulto-dto';
import { global } from './global';

/**
 * Bultos del empaque digital. No muestra alertas: las reglas de negocio llegan como 422 con el mensaje en
 * {@code error.error.message} y las muestra la pantalla.
 */
@Injectable({
  providedIn: 'root'
})
export class BultoService {

  private url: string;

  constructor(private http: HttpClient) {
    this.url = `${global.url}/bultos`;
  }

  clientes(): Observable<ClienteEmpacadoDto[]> {
    return this.http.get<ClienteEmpacadoDto[]>(`${this.url}/clientes`);
  }

  delCliente(idCliente: number): Observable<PendienteBultoDto> {
    return this.http.get<PendienteBultoDto>(`${this.url}/cliente/${idCliente}`);
  }

  crear(idCliente: number, solicitud: CrearBultoDto): Observable<BultoDto> {
    return this.http.post<BultoDto>(`${this.url}/cliente/${idCliente}`, solicitud);
  }

  eliminar(idBulto: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${idBulto}`);
  }

  delPedido(idProforma: number): Observable<BultoDto[]> {
    return this.http.get<BultoDto[]>(`${this.url}/pedido/${idProforma}`);
  }

  etiqueta(idBulto: number): Observable<HttpResponse<Blob>> {
    return this.http.get(`${this.url}/${idBulto}/etiqueta`, { observe: 'response', responseType: 'blob' });
  }
}
