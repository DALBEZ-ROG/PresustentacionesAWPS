/**
 * Contrato de datos del Módulo de Solicitudes y Anteproyectos.
 *
 * Las interfaces reproducen la estructura real que devuelven los endpoints del
 * módulo (verificada contra las respuestas de /api/solicitudes,
 * /api/anteproyectos y /api/estado), no un modelo idealizado.
 */

/**
 * Estados de la solicitud. Corresponden uno a uno con el enum
 * `EstadoSolicitud` del backend y con el catálogo `estado_solicitud` de la BD.
 */
export type EstadoSolicitud =
  | 'CREADA'
  | 'ENVIADA'
  | 'APROBADA'
  | 'RECHAZADA'
  | 'SUSPENDIDA'
  | 'TUTORIA'
  | 'EVALUACION'
  | 'CALIFICADA'
  | 'COMPLETADA';

/** Estados del anteproyecto. Catálogo `estado_anteproyecto`. */
export type EstadoAnteproyecto = 'ENVIADO' | 'APROBADO' | 'RECHAZADO';

export type RolUsuario = 'ESTUDIANTE' | 'DOCENTE' | 'ADMIN';

/**
 * Usuario tal como llega anidado en las respuestas del módulo.
 * `password` no se declara: el backend lo excluye de la serialización.
 */
export interface Usuario {
  id: number;
  nombre: string;
  apellido: string;
  email: string;
  rol: RolUsuario;
  activo: boolean;
  telefono: string | null;
  emailNotificaciones: string | null;
}

/** Fila del catálogo de carreras. */
export interface Carrera {
  id: number;
  nombre: string;
}

/** Expediente del estudiante al que se vincula la solicitud (RF-01). */
export interface Estudiante {
  id: number;
  usuario: Usuario;
  /** Referencia al catálogo de carreras. */
  carreraRef: Carrera;
  /** Nombre de la carrera, derivado de `carreraRef`; la vista lo sigue usando tal cual. */
  carrera: string;
  semestre: string | null;
  expedienteCodigo: string | null;
  creadoEn: string;
}

/** Solicitud de pre-sustentación (RF-01). */
export interface Solicitud {
  id: number;
  estudiante: Estudiante;
  tituloTema: string;
  modalidad: string | null;
  fechaRegistro: string;
  observaciones: string | null;
  actualizadoEn: string;
  estado: EstadoSolicitud;
  motivoSuspension: string | null;
  suspendidoEn: string | null;
  /** Período académico al que pertenece la solicitud (RF-01, unicidad por período). */
  periodoAcademico?: PeriodoAcademico | null;
}

/** Período académico (RF-01: una solicitud por estudiante y período). */
export interface PeriodoAcademico {
  id: number;
  nombre: string;
  tipo: string;
  fechaInicio: string;
  fechaFin: string;
  activo: boolean;
}

/** Anteproyecto cargado en PDF, con su hash de integridad (RF-02). */
export interface Anteproyecto {
  id: number;
  archivoPdf: string;
  fechaEnvio: string;
  estado: EstadoAnteproyecto;
  observaciones: string | null;
  /** Hash SHA-256 en hexadecimal (64 caracteres). */
  sha256Hash: string | null;
  tamanoBytes: number | null;
  solicitud?: Solicitud;
}

/** Respuesta de GET /api/anteproyectos/verificar/{solicitudId} (RF-02). */
export interface VerificacionIntegridad {
  solicitudId: number;
  integridadOk: boolean;
  sha256Registrado: string;
  mensaje: string;
}

/**
 * Respuesta de GET /api/estado/solicitud/{id} (RF-03).
 * Todos los campos salvo `solicitudId` y `timestamp` son opcionales: el backend
 * solo incluye las claves de las etapas que ya existen para esa solicitud.
 */
export interface EstadoSolicitudDetalle {
  solicitudId: number;
  timestamp: number;
  solicitudEstado?: EstadoSolicitud;
  anteproyectoEstado?: EstadoAnteproyecto;
  anteproyectoSha256?: string | null;
  anteproyectoIntegridadVerificada?: boolean;
  cronogramaFecha?: string;
  cronogramaSala?: string | null;
  cronogramaEstado?: string;
  evaluacionNotaInstructor?: number;
  evaluacionNotaJurado?: number;
  actaGenerada: boolean;
  actaFirmasCompletadas?: number;
  actaFirmasRequeridas?: number;
  actaCompleta?: boolean;
}

/** Respuesta de POST /api/estado/solicitudes/batch (RF-03). */
export interface EstadoResumen {
  estado?: EstadoSolicitud;
  evaluada: boolean;
}

/** Cuerpo aceptado por POST /api/solicitudes/crear-por-usuario/{usuarioId} (RF-01). */
export interface NuevaSolicitud {
  tituloTema: string;
  modalidad?: string | null;
}
