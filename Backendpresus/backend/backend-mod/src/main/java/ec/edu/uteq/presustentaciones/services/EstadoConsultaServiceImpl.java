package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.repositories.ActaRepository;
import ec.edu.uteq.presustentaciones.repositories.AnteproyectoRepository;
import ec.edu.uteq.presustentaciones.repositories.CronogramaRepository;
import ec.edu.uteq.presustentaciones.repositories.EvaluacionRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Implementación de la consulta agregada de estado (RF-03).
 *
 * La lógica es la que residía en {@code EstadoTiempoRealController}; se traslada
 * sin alterar el contrato JSON para no romper el polling del frontend.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EstadoConsultaServiceImpl implements EstadoConsultaService {

    private final SolicitudRepository solicitudRepo;
    private final AnteproyectoRepository anteproyectoRepo;
    private final CronogramaRepository cronogramaRepo;
    private final ActaRepository actaRepo;
    private final EvaluacionRepository evaluacionRepo;

    @Override
    public Map<String, Object> obtenerEstadoSolicitud(Long solicitudId) {
        Map<String, Object> estado = new HashMap<>();

        solicitudRepo.findById(solicitudId).ifPresent(s -> {
            estado.put("solicitudEstado", s.getEstado());
            estado.put("solicitudId", s.getId());
        });

        anteproyectoRepo.findBySolicitudId(solicitudId).ifPresent(a -> {
            estado.put("anteproyectoEstado", a.getEstado());
            estado.put("anteproyectoSha256", a.getSha256Hash() != null ? a.getSha256Hash() : null);
            estado.put("anteproyectoIntegridadVerificada", a.getSha256Hash() != null);
        });

        cronogramaRepo.findBySolicitudId(solicitudId).ifPresent(c -> {
            estado.put("cronogramaFecha", c.getFechaInicio());
            estado.put("cronogramaSala", c.getSala() != null ? c.getSala().getNombre() : null);
            estado.put("cronogramaEstado", c.getEstado());
        });

        evaluacionRepo.findBySolicitudId(solicitudId).ifPresent(e -> {
            estado.put("evaluacionNotaInstructor", e.getNotaInstructor());
            estado.put("evaluacionNotaJurado", e.getNotaJurado());
        });

        actaRepo.findBySolicitudId(solicitudId).ifPresent(a -> {
            estado.put("actaGenerada", true);
            estado.put("actaFirmasCompletadas", a.getFirmasCompletadas());
            estado.put("actaFirmasRequeridas", a.getFirmasRequeridas());
            estado.put("actaCompleta", a.isFirmada());
        });

        if (!estado.containsKey("actaGenerada")) estado.put("actaGenerada", false);
        estado.put("timestamp", System.currentTimeMillis());

        return estado;
    }

    @Override
    public Map<Long, Map<String, Object>> obtenerEstadoBatch(List<Long> solicitudIds) {
        Map<Long, Map<String, Object>> resultado = new HashMap<>();
        if (solicitudIds == null) return resultado;

        for (Long id : solicitudIds) {
            Map<String, Object> est = new HashMap<>();
            solicitudRepo.findById(id).ifPresent(s -> est.put("estado", s.getEstado()));
            evaluacionRepo.findBySolicitudId(id).ifPresent(e -> est.put("evaluada", true));
            if (!est.containsKey("evaluada")) est.put("evaluada", false);
            resultado.put(id, est);
        }
        return resultado;
    }
}
