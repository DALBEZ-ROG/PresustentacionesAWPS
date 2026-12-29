package ec.edu.uteq.presustentaciones.controllers;

import ec.edu.uteq.presustentaciones.reports.ReportePdfGenerator;
import ec.edu.uteq.presustentaciones.services.ReporteService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    private final ReporteService reporteService;
    private final ReportePdfGenerator pdfGenerator;

    public ReporteController(ReporteService reporteService, ReportePdfGenerator pdfGenerator) {
        this.reporteService = reporteService;
        this.pdfGenerator = pdfGenerator;
    }

    /** RF-11: PDF del cronograma de pre-sustentaciones. */
    @GetMapping("/cronograma/pdf")
    public ResponseEntity<byte[]> reporteCronograma() throws Exception {
        byte[] pdf = pdfGenerator.generarCronograma(reporteService.obtenerCronogramasActivos());
        return pdfResponse(pdf, "cronograma_presustentaciones.pdf");
    }

    /** RF-11: PDF de estadísticas de evaluaciones. */
    @GetMapping("/estadisticas/pdf")
    public ResponseEntity<byte[]> reporteEstadisticas() throws Exception {
        byte[] pdf = pdfGenerator.generarEstadisticas(reporteService.obtenerResumenEstadisticas());
        return pdfResponse(pdf, "estadisticas_evaluaciones.pdf");
    }

    /** RF-11: JSON de estadísticas para gráficas. */
    @GetMapping("/estadisticas/json")
    public ResponseEntity<Map<String, Object>> estadisticasJson() {
        return ResponseEntity.ok(reporteService.obtenerEstadisticasJson());
    }

    private ResponseEntity<byte[]> pdfResponse(byte[] pdf, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .body(pdf);
    }
}
