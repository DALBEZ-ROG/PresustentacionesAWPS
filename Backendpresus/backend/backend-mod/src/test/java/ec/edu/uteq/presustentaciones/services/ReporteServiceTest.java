package ec.edu.uteq.presustentaciones.services;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import ec.edu.uteq.presustentaciones.dto.ReporteEstadisticasDTO;
import ec.edu.uteq.presustentaciones.entities.Estudiante;
import ec.edu.uteq.presustentaciones.entities.Evaluacion;
import ec.edu.uteq.presustentaciones.entities.Modalidad;
import ec.edu.uteq.presustentaciones.entities.Sala;
import ec.edu.uteq.presustentaciones.entities.Solicitud;
import ec.edu.uteq.presustentaciones.entities.Cronograma;
import ec.edu.uteq.presustentaciones.entities.Usuario;
import ec.edu.uteq.presustentaciones.reports.ReportePdfGenerator;
import ec.edu.uteq.presustentaciones.repositories.CronogramaRepository;
import ec.edu.uteq.presustentaciones.repositories.EvaluacionRepository;
import ec.edu.uteq.presustentaciones.repositories.ModalidadRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReporteServiceTest {

    private ModalidadRepository modalidades;
    private CronogramaRepository cronogramas;
    private EvaluacionRepository evaluaciones;
    private SolicitudRepository solicitudes;
    private ReporteService service;

    @BeforeEach
    void setUp() {
        modalidades = mock(ModalidadRepository.class);
        cronogramas = mock(CronogramaRepository.class);
        evaluaciones = mock(EvaluacionRepository.class);
        solicitudes = mock(SolicitudRepository.class);
        service = new ReporteService(
                cronogramas,
                evaluaciones,
                solicitudes,
                modalidades);
    }

    @Test
    void calculaNotaFinalConPesosDeLaModalidad() {
        when(modalidades.findById("MOD-A")).thenReturn(Optional.of(modalidad("60", "40", "7")));
        Evaluacion evaluacion = evaluacion("MOD-A", 8.0, 6.0);

        assertEquals(7.2, service.calcularNotaFinal(evaluacion));
        assertEquals("APROBADO", service.calcularResultado(evaluacion));
    }

    @Test
    void calculaReprobadoConLaNotaMinimaDeLaModalidad() {
        when(modalidades.findById("MOD-A")).thenReturn(Optional.of(modalidad("60", "40", "7")));
        Evaluacion evaluacion = evaluacion("MOD-A", 6.0, 6.0);

        assertEquals(6.0, service.calcularNotaFinal(evaluacion));
        assertEquals("REPROBADO", service.calcularResultado(evaluacion));
    }

    @Test
    void usaPesosYNotaMinimaPorDefectoCuandoNoHayModalidad() {
        Evaluacion evaluacion = evaluacion(null, 8.0, 6.0);

        assertEquals(7.2, service.calcularNotaFinal(evaluacion));
        assertEquals(7.0, service.getNotaMinima(evaluacion));
        assertEquals("APROBADO", service.calcularResultado(evaluacion));
    }

    @Test
    void dejaPendienteUnaEvaluacionSinAmbasNotas() {
        Evaluacion evaluacion = evaluacion("MOD-A", 8.0, null);

        assertEquals(null, service.calcularNotaFinal(evaluacion));
        assertEquals("PENDIENTE", service.calcularResultado(evaluacion));
    }

    @Test
    void construyeEstadisticasJsonCompletasConAprobadosReprobadosYPromedio() {
        when(modalidades.findById("MOD-A")).thenReturn(Optional.of(modalidad("60", "40", "7")));
        when(evaluaciones.findAll()).thenReturn(List.of(
                evaluacion("MOD-A", 8.0, 6.0), evaluacion("MOD-A", 6.0, 6.0)));
        when(solicitudes.countByEstado(EstadoSolicitud.APROBADA)).thenReturn(3L);

        assertEquals(java.util.Map.of(
                "totalEvaluados", 2L,
                "aprobados", 1L,
                "reprobados", 1L,
                "notaPromedio", 6.6,
                "tasaAprobacion", 50L,
                "solicitudesPendientes", 3L), service.obtenerEstadisticasJson());
        ReporteEstadisticasDTO resumen = service.obtenerResumenEstadisticas();
        assertEquals(2L, resumen.total());
        assertEquals(1L, resumen.aprobados());
        assertEquals(1L, resumen.reprobados());
        assertEquals(6.6, resumen.promedio());
    }

    @Test
    void cronogramasActivosSeFiltranYOrdenanPorFechaDeInicio() {
        Cronograma tarde = cronograma("ACTIVO", LocalDateTime.of(2026, 12, 20, 10, 0));
        Cronograma inactivo = cronograma("CANCELADO", LocalDateTime.of(2026, 12, 1, 10, 0));
        Cronograma temprano = cronograma("ACTIVO", LocalDateTime.of(2026, 12, 5, 10, 0));
        when(cronogramas.findAll()).thenReturn(List.of(tarde, inactivo, temprano));

        assertEquals(List.of(temprano, tarde), service.obtenerCronogramasActivos());
    }

    @Test
    void generaPdfCronogramaConFilaDeEstudianteTemaYSala() throws Exception {
        Solicitud solicitud = solicitudDePrueba(null, "Tema de prueba de cronograma");
        Cronograma cronograma = Cronograma.builder()
                .solicitud(solicitud)
                .sala(Sala.builder().nombre("Sala Norte").build())
                .fechaInicio(LocalDateTime.of(2026, 12, 20, 10, 0))
                .estado("ACTIVO")
                .build();
        ReportePdfGenerator generator = new ReportePdfGenerator();

        String texto = extraerTexto(generator.generarCronograma(List.of(cronograma)));

        assertTrue(texto.contains("Camila Solis"));
        assertTrue(texto.contains("Tema de prueba de cronograma"));
        assertTrue(texto.contains("Sala Norte"));
    }

    @Test
    void generaPdfEstadisticasConFilaYResultado() throws Exception {
        Evaluacion evaluacion = Evaluacion.builder()
                .notaInstructor(8.0)
                .notaJurado(6.0)
                .solicitud(solicitudDePrueba(null, "Tema de prueba de estadisticas"))
                .build();
        when(evaluaciones.findAll()).thenReturn(List.of(evaluacion));
        ReporteEstadisticasDTO resumen = service.obtenerResumenEstadisticas();
        ReportePdfGenerator generator = new ReportePdfGenerator();

        String texto = extraerTexto(generator.generarEstadisticas(resumen));

        assertTrue(texto.contains("Camila Solis"));
        assertTrue(texto.contains("Tema de prueba de estadisticas"));
        assertTrue(texto.contains("APROBADO"));
    }

    private Solicitud solicitudDePrueba(String modalidad, String tema) {
        Usuario usuario = Usuario.builder().nombre("Camila").apellido("Solis").build();
        Estudiante estudiante = Estudiante.builder().usuario(usuario).build();
        return Solicitud.builder().estudiante(estudiante).tituloTema(tema).modalidad(modalidad).build();
    }

    private String extraerTexto(byte[] pdfBytes) throws Exception {
        try (PdfDocument pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(pdfBytes)))) {
            return PdfTextExtractor.getTextFromPage(pdf.getPage(1));
        }
    }

    private Evaluacion evaluacion(String codigoModalidad, Double notaInstructor, Double notaJurado) {
        Solicitud solicitud = new Solicitud();
        solicitud.setModalidad(codigoModalidad);
        return Evaluacion.builder()
                .notaInstructor(notaInstructor)
                .notaJurado(notaJurado)
                .solicitud(solicitud)
                .build();
    }

    private Modalidad modalidad(String pesoInstructor, String pesoJurado, String notaMinima) {
        return Modalidad.builder()
                .pesoInstructor(new BigDecimal(pesoInstructor))
                .pesoJurado(new BigDecimal(pesoJurado))
                .notaMinimaAprobacion(new BigDecimal(notaMinima))
                .build();
    }

    private Cronograma cronograma(String estado, LocalDateTime inicio) {
        Cronograma cronograma = new Cronograma();
        cronograma.setEstado(estado);
        cronograma.setFechaInicio(inicio);
        return cronograma;
    }
}
