const claves = {
  token: 'presus_token',
  id: 'user_id',
  rol: 'user_role',
  nombre: 'user_name',
  correo: 'email_noti_configurado',
} as const;

type Campo = keyof typeof claves;

export function leerSesion(campo: Campo): string | null {
  return localStorage.getItem(claves[campo]);
}

export function guardarSesion(campo: Campo, valor: string): void {
  localStorage.setItem(claves[campo], valor);
}

export function limpiarSesion(motivo: 'salida' | 'caducidad'): void {
  for (const clave of Object.values(claves)) {
    // Por compatibilidad, el 401 conserva la preferencia de notificaciones.
    if (motivo === 'caducidad' && clave === claves.correo) continue;
    localStorage.removeItem(clave);
  }
}
