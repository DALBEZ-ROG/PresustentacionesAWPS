import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class TutorService {
  private api = `${environment.apiUrl}/tutores`;

  constructor(private http: HttpClient) {}

  asignar(solicitudId: number, docenteId: number): Observable<any> {
    const params = new HttpParams()
      .set('solicitudId', solicitudId)
      .set('docenteId', docenteId);
    return this.http.post(this.api + '/asignar', {}, { params });
  }

  porSolicitud(solicitudId: number): Observable<any> {
    return this.http.get<any>(`${this.api}/solicitud/${solicitudId}`);
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.api}/${id}`);
  }
}
