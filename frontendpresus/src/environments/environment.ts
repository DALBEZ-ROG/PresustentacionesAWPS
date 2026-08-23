/**
 * Entorno de PRODUCCIÓN (configuración por defecto de `ng build`).
 *
 * En desarrollo este archivo se sustituye automáticamente por
 * `environment.development.ts` mediante el `fileReplacements` declarado en
 * angular.json, de modo que `ng serve` sigue apuntando a localhost.
 *
 * ─────────────────────────────────────────────────────────────────────────────
 * IMPORTANTE — ajustar antes de desplegar
 *
 * `apiUrl` está como ruta relativa (`/api`), lo que funciona cuando el frontend
 * y la API se sirven desde el mismo origen (mismo dominio y puerto), ya sea
 * porque un proxy inverso enruta `/api` hacia el backend o porque Spring Boot
 * sirve también los archivos estáticos de Angular.
 *
 * Si la API vive en otro host o puerto —por ejemplo con el perfil `prod` del
 * backend, que escucha HTTPS en el 8443— hay que poner aquí la URL absoluta:
 *
 *     apiUrl: 'https://presustentaciones.uteq.edu.ec:8443/api'
 *
 * Véase docs/Procedimiento_Instalacion_Certificado_TLS.md
 * ─────────────────────────────────────────────────────────────────────────────
 */
export const environment = {
  production: true,
  apiUrl: '/api',
};
