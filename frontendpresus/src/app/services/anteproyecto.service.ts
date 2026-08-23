import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Anteproyecto, VerificacionIntegridad } from '../models/solicitud.model';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class AnteproyectoService {
  private apiUrl = `${environment.apiUrl}/anteproyectos`;

  constructor(private http: HttpClient) {}

  enviarAnteproyecto(solicitudId: number, archivo: File): Observable<Anteproyecto> {
    const formData = new FormData();
    formData.append('archivo', archivo, archivo.name);
    return this.http.post<Anteproyecto>(`${this.apiUrl}/enviar/${solicitudId}`, formData);
  }

  /** Devuelve null si la solicitud aún no tiene anteproyecto cargado. */
  obtenerPorSolicitud(solicitudId: number): Observable<Anteproyecto | null> {
    return this.http.get<Anteproyecto | null>(`${this.apiUrl}/solicitud/${solicitudId}`);
  }

  getUrlVisualizacion(solicitudId: number): string {
    return `${this.apiUrl}/ver/${solicitudId}`;
  }

  /** RF-02: Verificar integridad SHA-256 del archivo */
  verificarIntegridad(solicitudId: number): Observable<VerificacionIntegridad> {
    return this.http.get<VerificacionIntegridad>(`${this.apiUrl}/verificar/${solicitudId}`);
  }

  aprobarAnteproyecto(id: number, observaciones: string): Observable<Anteproyecto> {
    return this.http.post<Anteproyecto>(`${this.apiUrl}/aprobar/${id}`, {}, { params: new HttpParams().set('observaciones', observaciones) });
  }

  rechazarAnteproyecto(id: number, observaciones: string): Observable<Anteproyecto> {
    return this.http.post<Anteproyecto>(`${this.apiUrl}/rechazar/${id}`, {}, { params: new HttpParams().set('observaciones', observaciones) });
  }
}
