package ec.edu.uteq.presustentaciones.controllers;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import ec.edu.uteq.presustentaciones.dto.ReporteEstadisticasDTO;
import ec.edu.uteq.presustentaciones.reports.ReportePdfGenerator;
import ec.edu.uteq.presustentaciones.services.ReporteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReporteControllerCharacterizationTest {

    private ReporteService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ReporteService.class);
        // Ajuste mínimo posterior al refactor: el controlador recibe los colaboradores extraídos.
        mvc = MockMvcBuilders.standaloneSetup(new ReporteController(
                service, new ReportePdfGenerator())).build();
    }

    @Test
    void estadisticasJsonVacioConservaElContratoCompleto() throws Exception {
        when(service.obtenerEstadisticasJson()).thenReturn(Map.of(
                "totalEvaluados", 0L, "aprobados", 0L, "reprobados", 0L,
                "notaPromedio", 0.0, "tasaAprobacion", 0, "solicitudesPendientes", 0L));

        mvc.perform(get("/api/reportes/estadisticas/json"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"totalEvaluados":0,"aprobados":0,"reprobados":0,
                         "notaPromedio":0.0,"tasaAprobacion":0,"solicitudesPendientes":0}
                        """, true));
    }

    @Test
    void pdfCronogramaConservaTipoNombreYContenido() throws Exception {
        when(service.obtenerCronogramasActivos()).thenReturn(List.of());

        MvcResult result = mvc.perform(get("/api/reportes/cronograma/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"cronograma_presustentaciones.pdf\""))
                .andReturn();

        String text = extraerTexto(result.getResponse().getContentAsByteArray());
        assertTrue(text.contains("Cronograma de Pre-Sustentaciones"));
        assertTrue(text.contains("Total: 0 pre-sustentación(es) programadas."));
    }

    @Test
    void pdfEstadisticasConservaTipoNombreYContenido() throws Exception {
        when(service.obtenerResumenEstadisticas()).thenReturn(
                new ReporteEstadisticasDTO(0, 0, 0, 0, List.of()));

        MvcResult result = mvc.perform(get("/api/reportes/estadisticas/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"estadisticas_evaluaciones.pdf\""))
                .andReturn();

        String text = extraerTexto(result.getResponse().getContentAsByteArray());
        assertTrue(text.contains("Estadísticas de Evaluaciones"));
        assertTrue(text.contains("Total evaluados"));
    }

    private String extraerTexto(byte[] bytes) throws Exception {
        try (PdfDocument pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(bytes)))) {
            return PdfTextExtractor.getTextFromPage(pdf.getPage(1));
        }
    }
}
