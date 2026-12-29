package ec.edu.uteq.presustentaciones.dto;

import ec.edu.uteq.presustentaciones.entities.Evaluacion;

import java.util.List;

public record ReporteEstadisticasDTO(
        long total,
        long aprobados,
        long reprobados,
        double promedio,
        List<FilaEvaluacion> detalle) {

    public record FilaEvaluacion(Evaluacion evaluacion, Double notaFinal, String resultado) {
    }
}
