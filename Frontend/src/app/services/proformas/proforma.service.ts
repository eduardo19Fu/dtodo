import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams, HttpResponse } from '@angular/common/http';

import { global } from '../global';
import Swal from 'sweetalert2';
import { Observable, throwError } from 'rxjs';
import { Proforma } from 'src/app/models/proforma';
import { catchError, map } from 'rxjs/operators';
import { UsuarioDto } from '../../dtos/usuario-dto';
import { DocumentoOrigenNotaDto } from '../../dtos/documento-origen-nota-dto';
import { DocumentoRecienteNotaDto } from '../../dtos/documento-reciente-nota-dto';
import { AuthService } from '../auth.service';
import { ProformaAuditoriaDto } from '../../dtos/autorizacion-dto';

@Injectable({
  providedIn: 'root'
})
export class ProformaService {

  url: string;

  constructor(
    private httpClient: HttpClient,
    private authService: AuthService
  ) {
    this.url = global.url;
  }

  /** Un usuario sin ROLE_ADMIN solo debe ver los documentos que él mismo generó. */
  private conUsuarioSiNoAdmin(params: HttpParams): HttpParams {
    if (this.authService.hasRole('ROLE_ADMIN')) {
      return params;
    }
    const idUsuario = this.authService.usuario?.idUsuario;
    return idUsuario ? params.set('idUsuario', idUsuario.toString()) : params;
  }

  getProformas(): Observable<Proforma[]> {
    return this.httpClient.get<Proforma[]>(`${this.url}/proformas`);
  }

  getProforma(id: number): Observable<any> {
    return this.httpClient.get<any>(`${this.url}/proformas/${id}`).pipe(
      catchError(e => {
        Swal.fire(e.error.mensaje, e.error.error, 'error');
        return throwError(e);
      })
    );
  }

  /**
   * Busca una proforma por su número único.
   * Usado por el flujo de creación de Notas de Crédito basadas en Proforma.
   *
   * @param noProforma número único de la proforma
   */
  getProformaByNoProforma(noProforma: string): Observable<Proforma> {
    return this.httpClient.get<Proforma>(`${this.url}/proformas/by-no-proforma/${encodeURIComponent(noProforma)}`).pipe(
      catchError(e => {
        if (e.status === 404) {
          Swal.fire('Proforma no encontrada',
            `No existe una proforma con el número "${noProforma}".`,
            'warning');
        } else {
          const mensaje = e.error?.message || e.error?.mensaje || 'Error al cargar proforma';
          Swal.fire(mensaje, e.error?.error || '', 'error');
        }
        return throwError(e);
      })
    );
  }

  getProformasSP(date1: Date, date2: Date): Observable<any> {
    return this.httpClient.get<any>(`${this.url}/proformas/get-listado-sp/get?date1=${date1.toString()}&date2=${date2.toString()}`).pipe(
      catchError(e => {
        Swal.fire(e.error.mensaje, e.error.error, 'error');
        return throwError(e);
      })
    );
  }

  getProformasDto(date1: Date, date2: Date): Observable<any> {
    return this.httpClient.get<any>(`${this.url}/proformas/get-listado-dto/get?date1=${date1.toString()}&date2=${date2.toString()}`).pipe(
      catchError(e => {
        Swal.fire(e.error.mensaje, e.error.error, 'error');
        return throwError(e);
      })
    );
  }

  getProformasDtoPaginadas(page: number, fechaIni: string, fechaFin: string, size: number = 5,
                           orden: string = 'fecha', direccion: string = 'desc'): Observable<any> {
    const params = this.conUsuarioSiNoAdmin(new HttpParams()
      .set('fechaIni', fechaIni)
      .set('fechaFin', fechaFin)
      .set('size', size.toString())
      .set('orden', orden)
      .set('direccion', direccion));
    return this.httpClient.get<any>(`${this.url}/proformas-dto/page/${page}`, { params }).pipe(
      catchError(e => throwError(e))
    );
  }

  buscarProformasDto(page: number, fechaIni: string, fechaFin: string,
                     filtro: string, size: number = 5,
                     orden: string = 'fecha', direccion: string = 'desc'): Observable<any> {
    const params = this.conUsuarioSiNoAdmin(new HttpParams()
      .set('fechaIni', fechaIni)
      .set('fechaFin', fechaFin)
      .set('filtro', filtro)
      .set('size', size.toString())
      .set('orden', orden)
      .set('direccion', direccion));
    return this.httpClient.get<any>(`${this.url}/proformas-dto/search/${page}`, { params }).pipe(
      catchError(e => throwError(e))
    );
  }

  getUltimasProformasDto(page: number, filtro: string = '', size: number = 5,
                         orden: string = 'fecha', direccion: string = 'desc'): Observable<any> {
    const params = this.conUsuarioSiNoAdmin(new HttpParams()
      .set('filtro', filtro)
      .set('size', size.toString())
      .set('orden', orden)
      .set('direccion', direccion));
    return this.httpClient.get<any>(`${this.url}/proformas-dto/ultimas/${page}`, { params }).pipe(
      catchError(e => throwError(e))
    );
  }

  getTotalProformas(idUsuario?: number): Observable<number> {
    const params = idUsuario ? new HttpParams().set('idUsuario', idUsuario.toString()) : new HttpParams();
    return this.httpClient.get<number>(`${this.url}/proformas/cantidad-proformas`, { params })
      .pipe(catchError(e => throwError(e)));
  }

  getDetalleProformaDto(idProforma: number, page: number, size: number = 5): Observable<any> {
    const params = new HttpParams().set('size', size.toString());
    return this.httpClient.get<any>(`${this.url}/proformas-dto/${idProforma}/detalle/${page}`, { params }).pipe(
      catchError(e => throwError(e))
    );
  }

  getOrigenNotaDto(noProforma: string): Observable<DocumentoOrigenNotaDto> {
    const numero = encodeURIComponent(noProforma);
    return this.httpClient.get<DocumentoOrigenNotaDto>(`${this.url}/proformas-dto/nota-credito/origen/${numero}`)
      .pipe(catchError(e => throwError(e)));
  }

  getRecientesNotaDto(idCliente: number, limite: number = 10): Observable<DocumentoRecienteNotaDto[]> {
    const params = new HttpParams().set('idCliente', idCliente.toString()).set('limite', limite.toString());
    return this.httpClient.get<DocumentoRecienteNotaDto[]>(`${this.url}/proformas-dto/nota-credito/recientes`, { params })
      .pipe(catchError(e => throwError(e)));
  }

  create(proforma: Proforma): Observable<any> {
    return this.httpClient.post<any>(`${this.url}/proformas`, proforma).pipe(
      catchError(e => {
        Swal.fire(e.error.mensaje, e.error.error, 'error');
        return throwError(e);
      })
    );
  }

  /** {@code motivo}: obligatorio en una proforma mayorista (el servidor responde 422 si falta). */
  update(profroma: Proforma, motivo?: string): Observable<any> {
    const params = motivo ? new HttpParams().set('motivo', motivo) : new HttpParams();
    return this.httpClient.put<any>(`${this.url}/proformas/${profroma.idProforma}`, profroma, { params }).pipe(
      catchError(e => {
        Swal.fire(e.error.mensaje, e.error.error, 'error');
        return throwError(e);
      })
    );
  }

  /** Convierte una cotización en pedido: el cliente confirmó. */
  convertirEnPedido(id: number): Observable<any> {
    return this.httpClient.post<any>(`${this.url}/proformas/${id}/convertir-pedido`, {});
  }

  /** {@code motivo}: obligatorio al anular una proforma mayorista. */
  delete(id: number, motivo?: string): Observable<any> {
    const params = motivo ? new HttpParams().set('motivo', motivo) : new HttpParams();
    return this.httpClient.delete<any>(`${this.url}/proformas/${id}`, { params }).pipe(
      catchError(e => {
        Swal.fire(e.error.mensaje, e.error.error, 'error');
        return throwError(e);
      })
    );
  }

  /** {@code copia}: CLIENTE (la que se entrega) o TIENDA (agrega la observación general); solo cambia la proforma mayorista. */
  getProformaPdf(id: number, copia: 'CLIENTE' | 'TIENDA' = 'CLIENTE'): Observable<any> {
    const headers = new HttpHeaders();
    headers.append('Accept', 'application/pdf');
    const requestOptions: any = { headers, responseType: 'blob', params: new HttpParams().set('copia', copia) };

    return this.httpClient.get<any>(`${this.url}/proformas/generate/${id}`, requestOptions).pipe(
      map((response: any) => {
        return {
          filename: 'factura.pdf',
          data: new Blob([response], { type: 'application/pdf' })
        };
      })
    );
  }

  /** Historial de la proforma, del más reciente al más antiguo. */
  getAuditoria(id: number): Observable<ProformaAuditoriaDto[]> {
    return this.httpClient.get<ProformaAuditoriaDto[]>(`${this.url}/proformas/${id}/auditoria`)
      .pipe(catchError(e => throwError(e)));
  }

  getUsuariosExportacion(): Observable<UsuarioDto[]> {
    return this.httpClient.get<UsuarioDto[]>(`${this.url}/proformas/usuarios-exportacion`)
      .pipe(catchError(e => throwError(e)));
  }

  exportarProformasExcel(idUsuario: number | null, fechaIni?: string, fechaFin?: string,
                         todas: boolean = false): Observable<HttpResponse<Blob>> {
    let params = new HttpParams().set('todas', todas.toString());
    if (idUsuario !== null && idUsuario !== undefined) {
      params = params.set('idUsuario', idUsuario.toString());
    }
    if (!todas) {
      params = params.set('fechaIni', fechaIni).set('fechaFin', fechaFin);
    }
    return this.httpClient.get(`${this.url}/proformas/excel`, {
      params,
      observe: 'response',
      responseType: 'blob'
    }).pipe(catchError(e => throwError(e)));
  }
}
