import { Injectable } from '@angular/core';
import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';

import { CuentaEmpaqueDto, EmpaqueDto, NoDespachadoDto } from '../dtos/empaque-dto';
import { global } from './global';

/**
 * Empaque digital de los pedidos mayoristas. No muestra alertas: las reglas de negocio llegan como 422 con el mensaje en
 * {@code error.error.message} y las muestra la pantalla.
 */
@Injectable({
  providedIn: 'root'
})
export class EmpaqueService {

  private url: string;

  constructor(private http: HttpClient) {
    this.url = `${global.url}/empaques`;
  }

  /** Abre el empaque del pedido, o devuelve el que ya tiene. */
  abrir(idProforma: number): Observable<EmpaqueDto> {
    return this.http.post<EmpaqueDto>(`${this.url}/pedido/${idProforma}/abrir`, null);
  }

  /** Fija cuántas cajas se estima que tendrá el pedido (el N de «Bulto n de N»). */
  fijarCajas(idEmpaque: number, cajas: number): Observable<EmpaqueDto> {
    return this.http.put<EmpaqueDto>(`${this.url}/${idEmpaque}/cajas`, { cajas });
  }

  /** Pone unidades de una línea en el bulto abierto (lo crea si no hay uno). */
  agregarAlBulto(idEmpaque: number, idEmpaqueDetalle: number, cantidad: number): Observable<EmpaqueDto> {
    return this.http.post<EmpaqueDto>(`${this.url}/${idEmpaque}/bulto/agregar`, { idEmpaqueDetalle, cantidad });
  }

  /** Corrige cuántas unidades de una línea lleva un bulto (cero la quita). */
  fijarEnBulto(idEmpaque: number, idBulto: number, idEmpaqueDetalle: number, cantidad: number): Observable<EmpaqueDto> {
    return this.http.put<EmpaqueDto>(`${this.url}/${idEmpaque}/bulto/${idBulto}/linea`, { idEmpaqueDetalle, cantidad });
  }

  /** Cierra el bulto abierto; la respuesta trae en {@code bultoCerrado} el bulto cuya etiqueta se imprime. */
  cerrarBulto(idEmpaque: number): Observable<EmpaqueDto> {
    return this.http.post<EmpaqueDto>(`${this.url}/${idEmpaque}/bulto/cerrar`, null);
  }

  /** Deshace el último bulto del empaque. */
  eliminarBulto(idEmpaque: number, idBulto: number): Observable<EmpaqueDto> {
    return this.http.delete<EmpaqueDto>(`${this.url}/${idEmpaque}/bulto/${idBulto}`);
  }

  guardar(idEmpaque: number, cuenta: CuentaEmpaqueDto): Observable<EmpaqueDto> {
    return this.http.put<EmpaqueDto>(`${this.url}/${idEmpaque}`, cuenta);
  }

  cerrar(idEmpaque: number, cuenta: CuentaEmpaqueDto): Observable<EmpaqueDto> {
    return this.http.post<EmpaqueDto>(`${this.url}/${idEmpaque}/cerrar`, cuenta);
  }

  reabrir(idEmpaque: number, motivo: string): Observable<EmpaqueDto> {
    return this.http.post<EmpaqueDto>(`${this.url}/${idEmpaque}/reabrir`, { motivo });
  }

  /** Lo que no se despachó al cerrar los empaques; todos los filtros son opcionales. */
  noDespachados(filtros: { desde?: string; hasta?: string; idCliente?: number; idSucursal?: number } = {}): Observable<NoDespachadoDto[]> {
    let params = new HttpParams();
    Object.keys(filtros).forEach(clave => {
      if (filtros[clave] !== undefined && filtros[clave] !== null && filtros[clave] !== '') {
        params = params.set(clave, String(filtros[clave]));
      }
    });
    return this.http.get<NoDespachadoDto[]>(`${this.url}/no-despachados`, { params });
  }

  reporteNoDespachados(filtros: { desde?: string; hasta?: string; idCliente?: number; idSucursal?: number },
                       formato: 'PDF' | 'XLSX'): Observable<HttpResponse<Blob>> {
    let params = new HttpParams().set('formato', formato);
    Object.keys(filtros).forEach(clave => {
      if (filtros[clave] !== undefined && filtros[clave] !== null && filtros[clave] !== '') {
        params = params.set(clave, String(filtros[clave]));
      }
    });
    return this.http.get(`${this.url}/no-despachados/reporte`, { params, observe: 'response', responseType: 'blob' });
  }
}
