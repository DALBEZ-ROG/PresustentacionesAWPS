import type { HttpErrorResponse } from '@angular/common/http';

/** Cada llamada conserva la clave y el texto alternativo del componente. */
export function mensajeDeError(
  err: Partial<Pick<HttpErrorResponse, 'error' | 'status'>>,
  porDefecto: string,
  clave: 'error' | 'mensaje' = 'error',
): string {
  return err.error?.[clave] || porDefecto;
}
