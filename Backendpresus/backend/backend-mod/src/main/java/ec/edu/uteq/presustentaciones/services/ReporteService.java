package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.dto.ReporteEstadisticasDTO;
import ec.edu.uteq.presustentaciones.entities.Cronograma;
import ec.edu.uteq.presustentaciones.entities.Evaluacion;
import ec.edu.uteq.presustentaciones.entities.Modalidad;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import ec.edu.uteq.presustentaciones.repositories.CronogramaRepository;
import ec.edu.uteq.presustentaciones.repositories.EvaluacionRepository;
import ec.edu.uteq.presustentaciones.repositories.ModalidadRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ReporteService {

    private final CronogramaRepository cronogramaRepo;
    private final EvaluacionRepository evaluacionRepo;
    private final SolicitudRepository solicitudRepo;
    private final ModalidadRepository modalidadRepo;

    public ReporteService(CronogramaRepository cronogramaRepo,
                          EvaluacionRepository evaluacionRepo,
                          SolicitudRepository solicitudRepo,
                          ModalidadRepository modalidadRepo) {
        this.cronogramaRepo = cronogramaRepo;
        this.evaluacionRepo = evaluacionRepo;
        this.solicitudRepo = solicitudRepo;
        this.modalidadRepo = modalidadRepo;
    }

    public List<Cronograma> obtenerCronogramasActivos() {
        return cronogramaRepo.findAll().stream()
                .filter(c -> "ACTIVO".equals(c.getEstado()))
                .sorted((a, b) -> a.getFechaInicio().compareTo(b.getFechaInicio()))
                .toList();
    }

    public Map<String, Object> obtenerEstadisticasJson() {
        List<Evaluacion> evals = evaluacionRepo.findAll();
        CalculosEstadisticas calculos = calcularEstadisticas(evals);
        long pendientes = solicitudRepo.countByEstado(EstadoSolicitud.APROBADA);
        return Map.of(
                "totalEvaluados", calculos.total(),
                "aprobados", calculos.aprobados(),
                "reprobados", calculos.reprobados(),
                "notaPromedio", Math.round(calculos.promedio() * 100.0) / 100.0,
                "tasaAprobacion", calculos.total() > 0
                        ? Math.round((double) calculos.aprobados() / calculos.total() * 100) : 0,
                "solicitudesPendientes", pendientes
        );
    }

    public ReporteEstadisticasDTO obtenerResumenEstadisticas() {
        List<Evaluacion> evals = evaluacionRepo.findAll();
        CalculosEstadisticas calculos = calcularEstadisticas(evals);
        List<ReporteEstadisticasDTO.FilaEvaluacion> detalle = evals.stream()
                .map(e -> new ReporteEstadisticasDTO.FilaEvaluacion(
                        e, calcularNotaFinal(e), calcularResultado(e)))
                .toList();
        return new ReporteEstadisticasDTO(
                calculos.total(), calculos.aprobados(), calculos.reprobados(), calculos.promedio(), detalle);
    }

    private CalculosEstadisticas calcularEstadisticas(List<Evaluacion> evaluaciones) {
        long aprobados = 0;
        long reprobados = 0;
        double sumaNotas = 0;
        int conNota = 0;
        for (Evaluacion evaluacion : evaluaciones) {
            Double notaFinal = calcularNotaFinal(evaluacion);
            if (notaFinal != null) {
                sumaNotas += notaFinal;
                conNota++;
                if (notaFinal >= getNotaMinima(evaluacion)) aprobados++;
                else reprobados++;
            }
        }
        double promedio = conNota > 0 ? sumaNotas / conNota : 0;
        return new CalculosEstadisticas(evaluaciones.size(), aprobados, reprobados, promedio);
    }

    private record CalculosEstadisticas(long total, long aprobados, long reprobados, double promedio) {
    }

    public Double calcularNotaFinal(Evaluacion evaluacion) {
        if (evaluacion.getNotaInstructor() == null || evaluacion.getNotaJurado() == null) return null;
        Modalidad modalidad = getModalidad(evaluacion);
        double pesoInstructor = modalidad != null ? modalidad.getPesoInstructor().doubleValue() : 60.0;
        double pesoJurado = modalidad != null ? modalidad.getPesoJurado().doubleValue() : 40.0;
        double nota = (evaluacion.getNotaInstructor() * pesoInstructor / 100.0)
                + (evaluacion.getNotaJurado() * pesoJurado / 100.0);
        return Math.round(nota * 100.0) / 100.0;
    }

    public String calcularResultado(Evaluacion evaluacion) {
        Double notaFinal = calcularNotaFinal(evaluacion);
        if (notaFinal == null) return "PENDIENTE";
        return notaFinal >= getNotaMinima(evaluacion) ? "APROBADO" : "REPROBADO";
    }

    public double getNotaMinima(Evaluacion evaluacion) {
        Modalidad modalidad = getModalidad(evaluacion);
        return modalidad != null ? modalidad.getNotaMinimaAprobacion().doubleValue() : 7.0;
    }

    private Modalidad getModalidad(Evaluacion evaluacion) {
        if (evaluacion.getSolicitud() != null && evaluacion.getSolicitud().getModalidad() != null) {
            Optional<Modalidad> modalidad = modalidadRepo.findById(evaluacion.getSolicitud().getModalidad());
            return modalidad.orElse(null);
        }
        return null;
    }
}
