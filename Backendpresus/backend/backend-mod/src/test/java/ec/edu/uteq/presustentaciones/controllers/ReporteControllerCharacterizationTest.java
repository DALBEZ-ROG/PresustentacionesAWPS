package ec.edu.uteq.presustentaciones.controllers;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import ec.edu.uteq.presustentaciones.entities.Cronograma;
import ec.edu.uteq.presustentaciones.entities.Evaluacion;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import ec.edu.uteq.presustentaciones.repositories.CronogramaRepository;
import ec.edu.uteq.presustentaciones.repositories.EvaluacionRepository;
import ec.edu.uteq.presustentaciones.repositories.ModalidadRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReporteControllerCharacterizationTest {

    private CronogramaRepository cronogramas;
    private EvaluacionRepository evaluaciones;
    private SolicitudRepository solicitudes;
    private ModalidadRepository modalidades;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        cronogramas = mock(CronogramaRepository.class);
        evaluaciones = mock(EvaluacionRepository.class);
        solicitudes = mock(SolicitudRepository.class);
        modalidades = mock(ModalidadRepository.class);
        mvc = MockMvcBuilders.standaloneSetup(new ReporteController(
                cronogramas, evaluaciones, solicitudes, modalidades)).build();
    }

    @Test
    void estadisticasJsonVacioConservaElContratoCompleto() throws Exception {
        when(evaluaciones.findAll()).thenReturn(List.<Evaluacion>of());
        when(solicitudes.countByEstado(EstadoSolicitud.APROBADA)).thenReturn(0L);

        mvc.perform(get("/api/reportes/estadisticas/json"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"totalEvaluados":0,"aprobados":0,"reprobados":0,
                         "notaPromedio":0.0,"tasaAprobacion":0,"solicitudesPendientes":0}
                        """, true));
    }

    @Test
    void pdfCronogramaConservaTipoNombreYContenido() throws Exception {
        when(cronogramas.findAll()).thenReturn(List.<Cronograma>of());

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
        when(evaluaciones.findAll()).thenReturn(List.<Evaluacion>of());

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
