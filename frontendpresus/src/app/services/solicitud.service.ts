import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { NuevaSolicitud, Solicitud } from '../models/solicitud.model';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class SolicitudService {
    private apiUrl = `${environment.apiUrl}/solicitudes`;
    constructor(private http: HttpClient) {}

    registrarSolicitud(usuarioId: number, datos: NuevaSolicitud): Observable<Solicitud> {
        return this.http.post<Solicitud>(`${this.apiUrl}/crear-por-usuario/${usuarioId}`, datos);
    }
    listarSolicitudes(): Observable<Solicitud[]> {
        return this.http.get<Solicitud[]>(this.apiUrl);
    }
    listarMisSolicitudes(): Observable<Solicitud[]> {
        return this.http.get<Solicitud[]>(`${this.apiUrl}/mis-solicitudes`);
    }
    listarPorEstudiante(estudianteId: number): Observable<Solicitud[]> {
        return this.http.get<Solicitud[]>(`${this.apiUrl}/estudiante/${estudianteId}`);
    }
    listarPorUsuario(usuarioId: number): Observable<Solicitud[]> {
        return this.http.get<Solicitud[]>(`${this.apiUrl}/usuario/${usuarioId}`);
    }
    obtenerPorId(id: number): Observable<Solicitud> {
        return this.http.get<Solicitud>(`${this.apiUrl}/${id}`);
    }
    enviarSolicitud(id: number): Observable<Solicitud> {
        return this.http.post<Solicitud>(`${this.apiUrl}/enviar/${id}`, {});
    }
    aprobarSolicitud(id: number): Observable<Solicitud> {
        return this.http.post<Solicitud>(`${this.apiUrl}/aprobar/${id}`, {});
    }
    rechazarSolicitud(id: number): Observable<Solicitud> {
        return this.http.post<Solicitud>(`${this.apiUrl}/rechazar/${id}`, {});
    }
    rechazarConObservacion(id: number, observacion: string): Observable<Solicitud> {
        return this.http.post<Solicitud>(`${this.apiUrl}/rechazar-con-observacion/${id}`, { observacion });
    }
    suspenderSolicitud(id: number, motivo: string): Observable<Solicitud> {
        return this.http.post<Solicitud>(`${this.apiUrl}/suspender/${id}`, { motivo });
    }
}
