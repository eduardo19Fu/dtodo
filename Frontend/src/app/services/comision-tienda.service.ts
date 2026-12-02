import { Injectable } from '@angular/core';
import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';

import { ColaboradorTiendaDto, ComisionTiendaDto, ConfigComisionTiendaDto } from '../dtos/comision-tienda-dto';
import { global } from './global';

/**
 * Comisión por venta en tienda (solo administrador). No muestra alertas: las reglas de negocio llegan como 422 con el
 * mensaje en {@code error.error.message} y las muestra la pantalla.
 */
@Injectable({
  providedIn: 'root'
})
export class ComisionTiendaService {

  private url: string;

  constructor(private http: HttpClient) {
    this.url = `${global.url}/comisiones-tienda`;
  }

  private periodo(anio: number, trimestre: number): HttpParams {
    return new HttpParams().set('anio', String(anio)).set('trimestre', String(trimestre));
  }

  avance(anio: number, trimestre: number): Observable<ComisionTiendaDto> {
    return this.http.get<ComisionTiendaDto>(`${this.url}/avance`, { params: this.periodo(anio, trimestre) });
  }

  liquidar(anio: number, trimestre: number): Observable<ComisionTiendaDto> {
    return this.http.post<ComisionTiendaDto>(`${this.url}/liquidar`, null, { params: this.periodo(anio, trimestre) });
  }

  deshacer(anio: number, trimestre: number, motivo: string): Observable<ComisionTiendaDto> {
    return this.http.post<ComisionTiendaDto>(`${this.url}/deshacer`, { motivo }, { params: this.periodo(anio, trimestre) });
  }

  configuracion(): Observable<ConfigComisionTiendaDto> {
    return this.http.get<ConfigComisionTiendaDto>(`${this.url}/configuracion`);
  }

  guardarPorcentaje(porcentaje: number, motivo?: string): Observable<ConfigComisionTiendaDto> {
    return this.http.put<ConfigComisionTiendaDto>(`${this.url}/configuracion`, { porcentaje, motivo });
  }

  colaboradores(): Observable<ColaboradorTiendaDto[]> {
    return this.http.get<ColaboradorTiendaDto[]>(`${this.url}/colaboradores`);
  }

  marcarColaborador(idUsuario: number, activo: boolean): Observable<ColaboradorTiendaDto> {
    return this.http.put<ColaboradorTiendaDto>(`${this.url}/colaboradores/${idUsuario}`, null,
      { params: new HttpParams().set('activo', String(activo)) });
  }

  reporte(anio: number, trimestre: number, formato: 'PDF' | 'XLSX'): Observable<HttpResponse<Blob>> {
    const params = this.periodo(anio, trimestre).set('formato', formato);
    return this.http.get(`${this.url}/reporte`, { params, observe: 'response', responseType: 'blob' });
  }
}
