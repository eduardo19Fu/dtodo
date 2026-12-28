import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';

import { AbrirConteo, Conteo, EstadoConteo, LineaConteo, ResumenConteo } from '../models/conteo';

import { global } from './global';
import swal from 'sweetalert2';

@Injectable({
  providedIn: 'root'
})
export class ConteoService {

  private url = `${global.url}/conteos`;

  constructor(private http: HttpClient) { }

  getListado(page: number, size: number, estado?: EstadoConteo): Observable<any> {
    let params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    if (estado) {
      params = params.set('estado', estado);
    }
    return this.http.get(this.url, { params }).pipe(catchError(e => this.mostrarError('Error al cargar los conteos', e)));
  }

  getConteo(id: number): Observable<Conteo> {
    return this.http.get<Conteo>(`${this.url}/${id}`).pipe(catchError(e => this.mostrarError('Error al consultar el conteo', e)));
  }

  getLineas(id: number, vista: string, filtro: string, page: number, size: number): Observable<any> {
    return this.http.get(`${this.url}/${id}/lineas`, { params: this.filtros(vista, filtro, page, size) })
      .pipe(catchError(e => this.mostrarError('Error al cargar los productos', e)));
  }

  getDiferencias(id: number, vista: string, filtro: string, page: number, size: number): Observable<any> {
    return this.http.get(`${this.url}/${id}/diferencias`, { params: this.filtros(vista, filtro, page, size) })
      .pipe(catchError(e => this.mostrarError('Error al cargar las diferencias', e)));
  }

  getResumen(id: number): Observable<ResumenConteo> {
    return this.http.get<ResumenConteo>(`${this.url}/${id}/resumen`)
      .pipe(catchError(e => this.mostrarError('Error al resumir el conteo', e)));
  }

  abrir(request: AbrirConteo): Observable<Conteo> {
    return this.http.post<Conteo>(this.url, request).pipe(catchError(e => this.mostrarError('No se pudo abrir el conteo', e)));
  }

  capturar(id: number, captura: { idProducto?: number; codigo?: string; cantidad: number }): Observable<LineaConteo> {
    return this.http.put<LineaConteo>(`${this.url}/${id}/lineas`, captura)
      .pipe(catchError(e => this.mostrarError('No se pudo guardar el conteo', e)));
  }

  cambiarEstado(id: number, accion: 'revision' | 'reabrir' | 'anular' | 'aprobar'): Observable<Conteo> {
    return this.http.post<Conteo>(`${this.url}/${id}/${accion}`, {})
      .pipe(catchError(e => this.mostrarError('No se pudo completar la acción', e)));
  }

  private filtros(vista: string, filtro: string, page: number, size: number): HttpParams {
    return new HttpParams().set('vista', vista).set('filtro', filtro || '')
      .set('page', page.toString()).set('size', size.toString());
  }

  private mostrarError(titulo: string, e: any): Observable<never> {
    const mensaje = (e && e.error && (e.error.message || e.error.detail)) || 'Ha ocurrido un error inesperado';
    swal.fire(titulo, mensaje, 'error');
    return throwError(e);
  }
}
