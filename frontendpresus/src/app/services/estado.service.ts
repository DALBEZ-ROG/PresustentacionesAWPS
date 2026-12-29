import { leerSesion } from './sesion';
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, timer, switchMap, distinctUntilChanged, shareReplay, EMPTY } from 'rxjs';
import { EstadoResumen, EstadoSolicitudDetalle } from '../models/solicitud.model';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class EstadoService {
  private api = `${environment.apiUrl}/estado`;

  constructor(private http: HttpClient) {}

  /** RF-03: Estado completo de una solicitud (para polling) */
  estadoSolicitud(id: number): Observable<EstadoSolicitudDetalle> {
    return this.http.get<EstadoSolicitudDetalle>(`${this.api}/solicitud/${id}`);
  }

  /**
   * RF-03: Observable que hace polling cada `intervalMs` ms.
   * Se detiene automáticamente si no hay token (sesión cerrada).
   */
  pollingEstado(id: number, intervalMs = 15000): Observable<EstadoSolicitudDetalle> {
    return timer(0, intervalMs).pipe(
      switchMap(() => {
        const token = leerSesion('token');
        if (!token) return EMPTY;
        return this.estadoSolicitud(id);
      }),
      distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
      shareReplay(1)
    );
  }

  estadoBatch(ids: number[]): Observable<Record<number, EstadoResumen>> {
    return this.http.post<Record<number, EstadoResumen>>(`${this.api}/solicitudes/batch`, ids);
  }
}
