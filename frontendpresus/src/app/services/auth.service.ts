import { guardarSesion, leerSesion, limpiarSesion } from './sesion';
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { environment } from '../../environments/environment';

@Injectable({
    providedIn: 'root'
})
export class AuthService {
    private apiUrl = `${environment.apiUrl}/auth`;

    constructor(private http: HttpClient, private router: Router) {}

    login(credentials: { email: string; password: string }): Observable<any> {
        return this.http.post(`${this.apiUrl}/login`, credentials).pipe(
            tap((res: any) => {
                if (res.token) {
                    guardarSesion('token', res.token);
                    guardarSesion('id', String(res.id));
                    guardarSesion('rol', res.rol);
                    guardarSesion('nombre', res.nombre);
                    // Guardar si ya tiene correo de notificaciones configurado
                    guardarSesion('correo', res.emailNotificaciones ? 'true' : 'false');
                }
            })
        );
    }

    logout(): void {
        limpiarSesion('salida');
        this.router.navigate(['/login']);
    }

    getToken(): string | null {
        return leerSesion('token');
    }

    /**
     * Momento de expiración del token (ms desde epoch), leído del claim `exp`.
     * Devuelve null si no hay token o si no se puede decodificar.
     */
    getTokenExpiration(): number | null {
        const token = this.getToken();
        if (!token) return null;
        try {
            const payload = JSON.parse(atob(token.split('.')[1]));
            return typeof payload.exp === 'number' ? payload.exp * 1000 : null;
        } catch {
            return null;
        }
    }

    tokenExpirado(): boolean {
        const exp = this.getTokenExpiration();
        return exp === null ? true : exp <= Date.now();
    }

    /**
     * RNF Seguridad › Autenticidad: no basta con que exista un token, debe seguir
     * siendo válido. Sin esta comprobación el guard dejaba entrar con un token
     * vencido y todas las peticiones fallaban con 403 sin explicación.
     */
    isLoggedIn(): boolean {
        return !!this.getToken() && !this.tokenExpirado();
    }

    getRole(): string {
        return leerSesion('rol') || '';
    }

    getUserId(): number {
        return Number(leerSesion('id') || 0);
    }

    getUserName(): string {
        return leerSesion('nombre') || 'Usuario';
    }

    hasEmailNotiConfigurado(): boolean {
        return leerSesion('correo') === 'true';
    }

    marcarEmailNotiConfigurado(): void {
        guardarSesion('correo', 'true');
    }
}