import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class SalaService {
  private api = `${environment.apiUrl}/salas`;
  constructor(private http: HttpClient) {}
  listar(): Observable<any[]> { return this.http.get<any[]>(this.api); }
  crear(sala: any): Observable<any> { return this.http.post(this.api, sala); }
  eliminar(id: number): Observable<any> { return this.http.delete(`${this.api}/${id}`); }
}
