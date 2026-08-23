import { inject } from '@angular/core';
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

/** Rutas de autenticación: un 401 aquí es "credenciales incorrectas", no "sesión caducada". */
const RUTAS_AUTH = ['/api/auth/login', '/api/auth/register'];

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const router = inject(Router);
  const token = localStorage.getItem('presus_token');

  const peticion = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(peticion).pipe(
    catchError((error: HttpErrorResponse) => {
      const esRutaAuth = RUTAS_AUTH.some(r => req.url.includes(r));

      // Sesión caducada o token inválido: limpiar y volver al login en lugar de
      // dejar al usuario en una pantalla vacía sin explicación.
      if (error.status === 401 && !esRutaAuth) {
        localStorage.removeItem('presus_token');
        localStorage.removeItem('user_id');
        localStorage.removeItem('user_role');
        localStorage.removeItem('user_name');
        router.navigate(['/login'], { queryParams: { sesion: 'caducada' } });
      }

      return throwError(() => error);
    })
  );
};
