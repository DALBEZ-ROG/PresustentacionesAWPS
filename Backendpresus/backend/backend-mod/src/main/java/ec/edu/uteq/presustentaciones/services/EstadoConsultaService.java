package ec.edu.uteq.presustentaciones.services;

import java.util.List;
import java.util.Map;

/**
 * RF-03: consulta agregada del estado de una solicitud.
 *
 * Encapsula el acceso a los repositorios que antes invocaba directamente
 * {@code EstadoTiempoRealController}, restableciendo la cadena
 * Controller → Service → Repository declarada en los diagramas de secuencia.
 *
 * Este servicio solo LEE de los repositorios de cronograma, evaluación y actas;
 * no altera su estado ni su código.
 */
public interface EstadoConsultaService {

    /**
     * Estado completo de una solicitud en un solo mapa.
     * Solo incluye las claves de las etapas que existen para esa solicitud.
     */
    Map<String, Object> obtenerEstadoSolicitud(Long solicitudId);

    /** Estado resumido de varias solicitudes, indexado por su id. */
    Map<Long, Map<String, Object>> obtenerEstadoBatch(List<Long> solicitudIds);
}
