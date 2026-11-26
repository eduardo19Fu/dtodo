import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { DashboardInventario, DashboardPersonal } from '../dtos/dashboard-dto';
import { global } from './global';

@Injectable({ providedIn: 'root' })
export class DashboardService {
  constructor(private http: HttpClient) { }

  personal(anio: number, mes: number): Observable<DashboardPersonal> {
    const params = new HttpParams().set('anio', String(anio)).set('mes', String(mes));
    return this.http.get<DashboardPersonal>(`${global.url}/dashboard/personal`, { params });
  }

  inventario(): Observable<DashboardInventario> {
    return this.http.get<DashboardInventario>(`${global.url}/dashboard/inventario`);
  }
}
