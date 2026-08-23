import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class DocenteService {
  private api = `${environment.apiUrl}/docentes`;

  constructor(private http: HttpClient) {}

  listar(): Observable<any[]> {
    return this.http.get<any[]>(this.api);
  }

  disponibles(): Observable<any[]> {
    return this.http.get<any[]>(this.api + '/disponibles');
  }

  obtenerPorUsuario(usuarioId: number): Observable<any> {
    return this.http.get<any>(`${this.api}/usuario/${usuarioId}`);
  }
}
