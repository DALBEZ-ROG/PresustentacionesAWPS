package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.dto.TutoriaFaseDTO;
import ec.edu.uteq.presustentaciones.entities.Anteproyecto;
import ec.edu.uteq.presustentaciones.entities.Docente;
import ec.edu.uteq.presustentaciones.entities.Estudiante;
import ec.edu.uteq.presustentaciones.entities.Solicitud;
import ec.edu.uteq.presustentaciones.entities.Tutor;
import ec.edu.uteq.presustentaciones.entities.TutoriaFase;
import ec.edu.uteq.presustentaciones.entities.TutoriaMensaje;
import ec.edu.uteq.presustentaciones.entities.Usuario;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import ec.edu.uteq.presustentaciones.repositories.AnteproyectoRepository;
import ec.edu.uteq.presustentaciones.repositories.TutorRepository;
import ec.edu.uteq.presustentaciones.repositories.TutoriaFaseRepository;
import ec.edu.uteq.presustentaciones.repositories.TutoriaMensajeRepository;
import ec.edu.uteq.presustentaciones.repositories.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * RE-05 · Pruebas de caracterización de subirPdfCorregido y aprobarFase.
 *
 * Cubren cada rama de los dos métodos y fijan los textos exactos de errores,
 * mensajes y notificaciones, además del orden de las operaciones.
 */
@DisplayName("RE-05 · Caracterización de las fases de tutoría")
class TutoriaFasesCaracterizacionTest {

    private static final Long SOLICITUD_ID = 42L;
    private static final Long TUTOR_ID = 5L;
    private static final Long FASE_ID = 70L;
    private static final Long ESTUDIANTE_ID = 3L;
    private static final Long DOCENTE_ID = 8L;
    private static final byte[] PDF = "%PDF-1.7 contenido".getBytes(StandardCharsets.UTF_8);

    @TempDir Path raiz;

    private Path dirAnteproyectos;
    private Path dirTutorias;
    private ContextoServiciosArchivos contexto;
    private TutoriaService servicio;
    private TutorRepository tutores;
    private TutoriaFaseRepository fases;
    private TutoriaMensajeRepository mensajes;
    private UsuarioRepository usuarios;
    private AnteproyectoRepository anteproyectos;
    private NotificacionService notificaciones;

    private Solicitud solicitud;
    private Tutor tutor;
    private TutoriaFase fase;
    private Usuario estudiante;
    private Usuario docente;

    @BeforeEach
    void preparar() {
        dirAnteproyectos = raiz.resolve("anteproyectos");
        dirTutorias = raiz.resolve("tutorias");
        contexto = new ContextoServiciosArchivos(dirAnteproyectos, dirTutorias);
        servicio = contexto.obtener(TutoriaService.class);
        tutores = contexto.obtener(TutorRepository.class);
        fases = contexto.obtener(TutoriaFaseRepository.class);
        mensajes = contexto.obtener(TutoriaMensajeRepository.class);
        usuarios = contexto.obtener(UsuarioRepository.class);
        anteproyectos = contexto.obtener(AnteproyectoRepository.class);
        notificaciones = contexto.obtener(NotificacionService.class);

        estudiante = Usuario.builder().id(ESTUDIANTE_ID).nombre("Ana").apellido("Perez").build();
        docente = Usuario.builder().id(DOCENTE_ID).nombre("Luis").apellido("Vera").build();
        solicitud = Solicitud.builder().id(SOLICITUD_ID).tituloTema("Tema de prueba")
                .estado(EstadoSolicitud.CREADA)
                .estudiante(Estudiante.builder().id(7L).usuario(estudiante).build()).build();
        tutor = Tutor.builder().id(TUTOR_ID).solicitud(solicitud)
                .docente(Docente.builder().id(9L).usuario(docente).build()).build();
        fase = TutoriaFase.builder().id(FASE_ID).tutor(tutor).numeroFase(1).build();

        when(fases.findById(FASE_ID)).thenReturn(Optional.of(fase));
        when(fases.save(any())).thenAnswer(i -> i.getArgument(0));
        when(usuarios.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
        when(usuarios.findById(DOCENTE_ID)).thenReturn(Optional.of(docente));
    }

    @AfterEach
    void cerrar() {
        contexto.close();
    }

    private static void assertError(String mensaje, Executable accion) {
        assertEquals(mensaje, assertThrows(RuntimeException.class, accion).getMessage());
    }

    private void assertNadaGuardado() {
        verify(fases, never()).save(any());
        verifyNoInteractions(mensajes, notificaciones, anteproyectos, tutores);
    }

    private void assertNotificacion(Long destinatario, String texto) {
        ArgumentCaptor<Long> id = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> msg = ArgumentCaptor.forClass(String.class);
        verify(notificaciones).crearNotificacion(id.capture(), msg.capture());
        assertEquals(destinatario, id.getValue());
        assertEquals(texto, msg.getValue());
    }

    private void assertMensaje(Usuario remitente, String contenido, String tipo) {
        ArgumentCaptor<TutoriaMensaje> captor = ArgumentCaptor.forClass(TutoriaMensaje.class);
        verify(mensajes).save(captor.capture());
        TutoriaMensaje m = captor.getValue();
        assertSame(fase, m.getFase());
        assertSame(remitente, m.getRemitente());
        assertEquals(contenido, m.getContenido());
        assertEquals(tipo, m.getTipo());
        assertFalse(m.getLeido());
    }

    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("subirPdfCorregido")
    class SubirPdf {

        @BeforeEach
        void estado() {
            fase.setEstado("PENDIENTE_ESTUDIANTE");
        }

        private MultipartFile archivo(String tipo) {
            return new MockMultipartFile("archivo", "correcciones.pdf", tipo, PDF);
        }

        @Test
        @DisplayName("Carga correcta: estado, mensaje automático y notificación al tutor")
        void cargaCorrecta() {
            TutoriaFaseDTO dto = servicio.subirPdfCorregido(FASE_ID, archivo("application/pdf"), ESTUDIANTE_ID);

            assertEquals("PENDIENTE_TUTOR", dto.getEstado());
            assertEquals("PENDIENTE_TUTOR", fase.getEstado());
            assertEquals(PDF.length, dto.getTamanoPdfBytes());
            assertTrue(Files.exists(dirTutorias.resolve("5/fase_1").resolve(dto.getArchivoPdfEstudiante())));
            assertMensaje(estudiante, "He subido las correcciones solicitadas.", "RESPUESTA");
            assertNotificacion(DOCENTE_ID,
                    "📄 Ana Perez ha subido correcciones en la Fase 1 de la tutoría \"Tema de prueba\". Revisa el PDF.");
            InOrder orden = inOrder(fases, mensajes, notificaciones);
            orden.verify(fases).save(any());
            orden.verify(mensajes).save(any());
            orden.verify(notificaciones).crearNotificacion(anyLong(), anyString());
        }

        @Test
        @DisplayName("Rechaza fase inexistente, estudiante ajeno y estado incorrecto")
        void validacionesDeFase() {
            assertError("Fase no encontrada",
                    () -> servicio.subirPdfCorregido(999L, archivo("application/pdf"), ESTUDIANTE_ID));
            assertError("No autorizado",
                    () -> servicio.subirPdfCorregido(FASE_ID, archivo("application/pdf"), 999L));
            fase.setEstado("PENDIENTE_TUTOR");
            assertError("Solo puedes subir el PDF cuando el tutor ha enviado observaciones",
                    () -> servicio.subirPdfCorregido(FASE_ID, archivo("application/pdf"), ESTUDIANTE_ID));
            assertNadaGuardado();
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"text/plain", "APPLICATION/PDF"})
        @DisplayName("Rechaza un tipo de contenido distinto de application/pdf")
        void validaTipo(String tipo) {
            assertError("Solo se permiten archivos PDF",
                    () -> servicio.subirPdfCorregido(FASE_ID, archivo(tipo), ESTUDIANTE_ID));
            assertNadaGuardado();
        }

        @Test
        @DisplayName("Rechaza más de 10 MB y acepta exactamente 10 MB")
        void validaTamano() throws Exception {
            MultipartFile grande = mock(MultipartFile.class);
            when(grande.getContentType()).thenReturn("application/pdf");
            when(grande.getInputStream()).thenAnswer(i -> new java.io.ByteArrayInputStream(PDF));
            when(grande.getSize()).thenReturn(10L * 1024 * 1024 + 1);
            assertError("El archivo no puede superar los 10 MB",
                    () -> servicio.subirPdfCorregido(FASE_ID, grande, ESTUDIANTE_ID));
            assertNadaGuardado();

            when(grande.getSize()).thenReturn(10L * 1024 * 1024);
            assertEquals("PENDIENTE_TUTOR", servicio.subirPdfCorregido(FASE_ID, grande, ESTUDIANTE_ID).getEstado());
        }

        @Test
        @DisplayName("Comportamiento actual: una solicitud SUSPENDIDA no bloquea la carga")
        void solicitudSuspendida() {
            // El código compara un texto con un enum, así que la condición nunca se cumple.
            // Se deja constancia del comportamiento; corregirlo no es parte de la reingeniería.
            solicitud.setEstado(EstadoSolicitud.SUSPENDIDA);

            assertEquals("PENDIENTE_TUTOR",
                    servicio.subirPdfCorregido(FASE_ID, archivo("application/pdf"), ESTUDIANTE_ID).getEstado());
        }

        @Test
        @DisplayName("Falla si el usuario estudiante no existe, después de guardar la fase")
        void usuarioInexistente() {
            when(usuarios.findById(ESTUDIANTE_ID)).thenReturn(Optional.empty());
            assertError("Usuario estudiante no encontrado",
                    () -> servicio.subirPdfCorregido(FASE_ID, archivo("application/pdf"), ESTUDIANTE_ID));
            verify(fases).save(fase);
            verifyNoInteractions(mensajes, notificaciones);
        }

        @Test
        @DisplayName("Un fallo al notificar no interrumpe la carga")
        void fallaNotificacion() {
            when(notificaciones.crearNotificacion(any(), any())).thenThrow(new RuntimeException("sin servicio"));
            assertEquals("PENDIENTE_TUTOR",
                    servicio.subirPdfCorregido(FASE_ID, archivo("application/pdf"), ESTUDIANTE_ID).getEstado());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("aprobarFase")
    class Aprobar {

        @BeforeEach
        void estado() {
            fase.setEstado("PENDIENTE_TUTOR");
            fase.setArchivoPdfEstudiante("correcciones.pdf");
            when(fases.countByTutorId(TUTOR_ID)).thenReturn(1L);
            when(fases.countByTutorIdAndEstado(TUTOR_ID, "APROBADA")).thenReturn(1L);
        }

        private Anteproyecto prepararTerceraFase() throws Exception {
            fase.setNumeroFase(3);
            fase.setArchivoPdfEstudiante("final.pdf");
            fase.setSha256Pdf("hash-final");
            fase.setTamanoPdfBytes(18L);
            TutoriaFase fase1 = TutoriaFase.builder().id(68L).tutor(tutor).numeroFase(1).estado("APROBADA").build();
            TutoriaFase fase2 = TutoriaFase.builder().id(69L).tutor(tutor).numeroFase(2).estado("APROBADA").build();
            when(fases.countByTutorId(TUTOR_ID)).thenReturn(3L);
            when(fases.countByTutorIdAndEstado(TUTOR_ID, "APROBADA")).thenReturn(3L);
            when(fases.findByTutorIdOrderByNumeroFaseAsc(TUTOR_ID)).thenReturn(List.of(fase1, fase2, fase));
            Files.createDirectories(dirTutorias.resolve("5/fase_3"));
            Files.write(dirTutorias.resolve("5/fase_3/final.pdf"), PDF);
            Anteproyecto ap = Anteproyecto.builder().id(1L).archivoPdf("inicial.pdf").estado("ENVIADO").build();
            when(anteproyectos.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));
            return ap;
        }

        @Test
        @DisplayName("Aprobación normal: estado, fecha, mensaje y notificación al estudiante")
        void aprobacionNormal() {
            TutoriaFaseDTO dto = servicio.aprobarFase(FASE_ID, DOCENTE_ID, "Buen trabajo");

            assertEquals("APROBADA", dto.getEstado());
            assertNotNull(dto.getFechaAprobacion());
            assertEquals("ACTIVO", tutor.getEstado());
            assertMensaje(docente, "Buen trabajo", "APROBACION");
            assertNotificacion(ESTUDIANTE_ID,
                    "✅ Tu tutor Luis Vera ha aprobado la Fase 1 de la tutoría \"Tema de prueba\".");
            verifyNoInteractions(tutores, anteproyectos);
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "   "})
        @DisplayName("Sin comentario se registra el texto por defecto")
        void comentarioPorDefecto(String comentario) {
            servicio.aprobarFase(FASE_ID, DOCENTE_ID, comentario);
            assertMensaje(docente, "Fase aprobada.", "APROBACION");
        }

        @Test
        @DisplayName("Rechaza fase inexistente, tutor ajeno, estado incorrecto y fase sin PDF")
        void validaciones() {
            assertError("Fase no encontrada", () -> servicio.aprobarFase(999L, DOCENTE_ID, null));
            assertError("No autorizado", () -> servicio.aprobarFase(FASE_ID, 999L, null));
            fase.setArchivoPdfEstudiante(null);
            assertError("No existe un PDF del estudiante para aprobar",
                    () -> servicio.aprobarFase(FASE_ID, DOCENTE_ID, null));
            // Con las dos condiciones incumplidas manda el estado
            fase.setEstado("PENDIENTE_ESTUDIANTE");
            assertError("No puedes aprobar una fase sin correcciones del estudiante",
                    () -> servicio.aprobarFase(FASE_ID, DOCENTE_ID, null));
            assertNadaGuardado();
        }

        @Test
        @DisplayName("Falla si el usuario tutor no existe, después de guardar la fase")
        void usuarioInexistente() {
            when(usuarios.findById(DOCENTE_ID)).thenReturn(Optional.empty());
            assertError("Usuario tutor no encontrado", () -> servicio.aprobarFase(FASE_ID, DOCENTE_ID, null));
            verify(fases).save(fase);
            verifyNoInteractions(mensajes, notificaciones);
        }

        @Test
        @DisplayName("Tercera fase: completa la tutoría, copia el PDF y actualiza el anteproyecto")
        void terceraFase() throws Exception {
            Anteproyecto ap = prepararTerceraFase();

            servicio.aprobarFase(FASE_ID, DOCENTE_ID, null);

            assertEquals("COMPLETADA", tutor.getEstado());
            assertArrayEquals(PDF, Files.readAllBytes(dirAnteproyectos.resolve("final.pdf")));
            assertEquals("final.pdf", ap.getArchivoPdf());
            assertEquals("hash-final", ap.getSha256Hash());
            assertEquals(18L, ap.getTamanoBytes());
            assertEquals("APROBADO", ap.getEstado());
            assertEquals("PDF final aprobado tras completar las 3 fases de tutoría", ap.getObservaciones());
            assertNotificacion(ESTUDIANTE_ID,
                    "🎉 ¡Tutoría completada! Tu tutor Luis Vera ha aprobado la Fase 3 de \"Tema de prueba\". "
                            + "Las 3 fases están aprobadas. Puedes continuar con el proceso de sustentación.");
            InOrder orden = inOrder(fases, mensajes, tutores, anteproyectos, notificaciones);
            orden.verify(fases).save(fase);
            orden.verify(mensajes).save(any());
            orden.verify(tutores).save(tutor);
            orden.verify(anteproyectos).save(ap);
            orden.verify(notificaciones).crearNotificacion(anyLong(), anyString());
        }

        @Test
        @DisplayName("Tercera fase sin anteproyecto registrado: completa la tutoría sin crear uno")
        void terceraFaseSinAnteproyecto() throws Exception {
            prepararTerceraFase();
            when(anteproyectos.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());

            servicio.aprobarFase(FASE_ID, DOCENTE_ID, null);

            assertEquals("COMPLETADA", tutor.getEstado());
            verify(anteproyectos, never()).save(any());
        }

        @Test
        @DisplayName("Con tres fases y solo dos aprobadas la tutoría sigue activa")
        void tresFasesDosAprobadas() {
            when(fases.countByTutorId(TUTOR_ID)).thenReturn(3L);
            when(fases.countByTutorIdAndEstado(TUTOR_ID, "APROBADA")).thenReturn(2L);

            servicio.aprobarFase(FASE_ID, DOCENTE_ID, null);

            assertEquals("ACTIVO", tutor.getEstado());
            verifyNoInteractions(tutores, anteproyectos);
        }

        @Test
        @DisplayName("Falla si hay tres aprobadas pero ninguna es la número 3")
        void sinFaseTres() throws Exception {
            prepararTerceraFase();
            when(fases.findByTutorIdOrderByNumeroFaseAsc(TUTOR_ID)).thenReturn(List.of());
            assertError("Fase 3 no encontrada", () -> servicio.aprobarFase(FASE_ID, DOCENTE_ID, null));
        }

        @Test
        @DisplayName("Un fallo al notificar no interrumpe la aprobación")
        void fallaNotificacion() {
            when(notificaciones.crearNotificacion(any(), any())).thenThrow(new RuntimeException("sin servicio"));
            assertEquals("APROBADA", servicio.aprobarFase(FASE_ID, DOCENTE_ID, null).getEstado());
        }
    }
}
