package ec.edu.uteq.presustentaciones.controllers;

import ec.edu.uteq.presustentaciones.services.EstadoConsultaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * RF-03: Endpoint de polling para estado en tiempo real.
 * El frontend consulta cada N segundos para reflejar cambios sin WebSocket.
 *
 * El controlador no accede a repositorios: delega en {@link EstadoConsultaService},
 * respetando la cadena Controller → Service → Repository de los diagramas DS-01..DS-03.
 */
@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/estado")
@RequiredArgsConstructor
public class EstadoTiempoRealController {

    private final EstadoConsultaService estadoConsultaService;

    /**
     * Devuelve el estado completo de una solicitud en un solo request.
     * Incluye: estado solicitud, anteproyecto, cronograma, evaluación, acta.
     * Pensado para polling cada 15s en el frontend.
     */
    @GetMapping("/solicitud/{id}")
    public ResponseEntity<Map<String, Object>> estadoSolicitud(@PathVariable Long id) {
        Map<String, Object> estado = estadoConsultaService.obtenerEstadoSolicitud(id);
        if (!estado.containsKey("solicitudId")) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(estado);
    }

    /**
     * Estado resumido para la lista de mis-asignaciones del docente.
     * Devuelve el estado de múltiples solicitudes en un solo request.
     */
    @PostMapping("/solicitudes/batch")
    public ResponseEntity<Map<Long, Map<String, Object>>> estadoBatch(
            @RequestBody List<Long> solicitudIds) {
        return ResponseEntity.ok(estadoConsultaService.obtenerEstadoBatch(solicitudIds));
    }
}
