package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.dto.TutoriaFaseDTO;
import ec.edu.uteq.presustentaciones.entities.Anteproyecto;
import ec.edu.uteq.presustentaciones.entities.Docente;
import ec.edu.uteq.presustentaciones.entities.Estudiante;
import ec.edu.uteq.presustentaciones.entities.Solicitud;
import ec.edu.uteq.presustentaciones.entities.Tutor;
import ec.edu.uteq.presustentaciones.entities.TutoriaFase;
import ec.edu.uteq.presustentaciones.entities.Usuario;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import ec.edu.uteq.presustentaciones.repositories.AnteproyectoRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import ec.edu.uteq.presustentaciones.repositories.TutorRepository;
import ec.edu.uteq.presustentaciones.repositories.TutoriaFaseRepository;
import ec.edu.uteq.presustentaciones.repositories.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * RE-04 · Pruebas de caracterización del guardado de archivos.
 *
 * Fijan lo que hoy hacen AnteproyectoServiceImpl y TutoriaServiceImpl con el
 * disco: rutas, nombres, hash SHA-256 y mensajes de error.
 */
@DisplayName("RE-04 · Caracterización del guardado de archivos")
class AlmacenamientoCaracterizacionTest {

    private static final Long SOLICITUD_ID = 42L;
    private static final Long TUTOR_ID = 5L;
    private static final Long FASE_ID = 70L;
    private static final Long ESTUDIANTE_USUARIO_ID = 3L;
    private static final Long DOCENTE_USUARIO_ID = 8L;

    private static final byte[] PDF =
            "%PDF-1.7\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF".getBytes(StandardCharsets.UTF_8);

    @TempDir Path raiz;

    private Path dirAnteproyectos;
    private Path dirTutorias;
    private ContextoServiciosArchivos contexto;
    private AnteproyectoService anteproyectoService;
    private TutoriaService tutoriaService;
    private AnteproyectoRepository anteproyectoRepository;
    private TutoriaFaseRepository tutoriaFaseRepository;

    private Solicitud solicitud;
    private Tutor tutor;
    private TutoriaFase fase;

    @BeforeEach
    void preparar() {
        dirAnteproyectos = raiz.resolve("datos/anteproyectos");
        dirTutorias = raiz.resolve("datos/tutorias");
        contexto = new ContextoServiciosArchivos(dirAnteproyectos, dirTutorias);
        anteproyectoService = contexto.obtener(AnteproyectoService.class);
        tutoriaService = contexto.obtener(TutoriaService.class);
        anteproyectoRepository = contexto.obtener(AnteproyectoRepository.class);
        tutoriaFaseRepository = contexto.obtener(TutoriaFaseRepository.class);

        Usuario estudiante = Usuario.builder().id(ESTUDIANTE_USUARIO_ID).nombre("Ana").apellido("Perez").build();
        Usuario docente = Usuario.builder().id(DOCENTE_USUARIO_ID).nombre("Luis").apellido("Vera").build();
        solicitud = Solicitud.builder().id(SOLICITUD_ID).tituloTema("Tema de prueba")
                .estado(EstadoSolicitud.CREADA)
                .estudiante(Estudiante.builder().id(7L).usuario(estudiante).build()).build();
        tutor = Tutor.builder().id(TUTOR_ID).solicitud(solicitud)
                .docente(Docente.builder().id(9L).usuario(docente).build()).build();
        fase = TutoriaFase.builder().id(FASE_ID).tutor(tutor).numeroFase(2).estado("PENDIENTE_ESTUDIANTE").build();

        when(contexto.obtener(SolicitudRepository.class).findById(SOLICITUD_ID)).thenReturn(Optional.of(solicitud));
        when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());
        when(anteproyectoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(tutoriaFaseRepository.findById(FASE_ID)).thenReturn(Optional.of(fase));
        when(tutoriaFaseRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(contexto.obtener(TutorRepository.class).save(any())).thenAnswer(i -> i.getArgument(0));
        UsuarioRepository usuarios = contexto.obtener(UsuarioRepository.class);
        when(usuarios.findById(ESTUDIANTE_USUARIO_ID)).thenReturn(Optional.of(estudiante));
        when(usuarios.findById(DOCENTE_USUARIO_ID)).thenReturn(Optional.of(docente));
    }

    @AfterEach
    void cerrar() {
        contexto.close();
    }

    private static MockMultipartFile pdf(byte[] contenido) {
        return new MockMultipartFile("archivo", "documento.pdf", "application/pdf", contenido);
    }

    /** PDF que pasa la validación (primera lectura) y falla al guardarse (última lectura). */
    private static MockMultipartFile pdfQueFallaAlLeer(int lecturasCorrectas) {
        return new MockMultipartFile("archivo", "documento.pdf", "application/pdf", PDF) {
            private int lecturas = 0;

            @Override
            public InputStream getInputStream() throws IOException {
                if (lecturas++ < lecturasCorrectas) return super.getInputStream();
                throw new IOException("lectura interrumpida");
            }
        };
    }

    private static String sha256(byte[] datos) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
    }

    private Path dirFase(int numero) {
        return dirTutorias.resolve(TUTOR_ID.toString()).resolve("fase_" + numero);
    }

    // ── Anteproyecto ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Anteproyecto: crea la carpeta, guarda el PDF íntegro y registra su SHA-256")
    void anteproyectoGuardaPdfYHash() throws Exception {
        assertFalse(Files.exists(dirAnteproyectos));

        Anteproyecto ap = anteproyectoService.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF));

        assertTrue(ap.getArchivoPdf().matches("solicitud_42_[0-9a-f-]{36}\\.pdf"), ap.getArchivoPdf());
        assertArrayEquals(PDF, Files.readAllBytes(dirAnteproyectos.resolve(ap.getArchivoPdf())));
        assertEquals(sha256(PDF), ap.getSha256Hash());
        assertEquals(PDF.length, ap.getTamanoBytes());
    }

    @Test
    @DisplayName("Anteproyecto: verificarIntegridad es verdadero con el archivo intacto y falso si se altera")
    void anteproyectoVerificaIntegridad() throws Exception {
        Anteproyecto ap = anteproyectoService.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF));
        when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));
        assertTrue(anteproyectoService.verificarIntegridad(SOLICITUD_ID));

        Files.writeString(dirAnteproyectos.resolve(ap.getArchivoPdf()), "%PDF alterado");
        assertFalse(anteproyectoService.verificarIntegridad(SOLICITUD_ID));
    }

    @Test
    @DisplayName("Anteproyecto: verificarIntegridad es falso si el archivo no está y lanza error si no hay nombre de archivo")
    void anteproyectoVerificaSinArchivo() {
        Anteproyecto ap = Anteproyecto.builder().archivoPdf("no-existe.pdf").sha256Hash("abc").build();
        when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));
        assertFalse(anteproyectoService.verificarIntegridad(SOLICITUD_ID));

        ap.setArchivoPdf(null);
        assertThrows(NullPointerException.class, () -> anteproyectoService.verificarIntegridad(SOLICITUD_ID));
    }

    @Test
    @DisplayName("Anteproyecto: mensaje cuando no se puede crear la carpeta")
    void anteproyectoSinCarpeta() throws Exception {
        Files.createDirectories(dirAnteproyectos.getParent());
        Files.writeString(dirAnteproyectos, "un archivo ocupa el lugar de la carpeta");

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> anteproyectoService.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF)));

        assertEquals("No se pudo crear el directorio de uploads", ex.getMessage());
        assertInstanceOf(IOException.class, ex.getCause());
        verify(anteproyectoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Anteproyecto: mensaje cuando falla la lectura del archivo al guardarlo")
    void anteproyectoFallaAlGuardar() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> anteproyectoService.enviarAnteproyecto(SOLICITUD_ID, pdfQueFallaAlLeer(1)));

        assertEquals("Error al calcular SHA-256 del archivo", ex.getMessage());
        assertInstanceOf(IOException.class, ex.getCause());
        verify(anteproyectoRepository, never()).save(any());
    }

    // ── Fase de tutoría ──────────────────────────────────────────────────────

    @Test
    @DisplayName("Tutoría: guarda el PDF en <tutor>/fase_<n> y registra su SHA-256")
    void tutoriaGuardaPdfYHash() throws Exception {
        TutoriaFaseDTO dto = tutoriaService.subirPdfCorregido(FASE_ID, pdf(PDF), ESTUDIANTE_USUARIO_ID);

        assertTrue(dto.getArchivoPdfEstudiante().matches("tutor_5_fase2_[0-9a-f-]{36}\\.pdf"), dto.getArchivoPdfEstudiante());
        assertArrayEquals(PDF, Files.readAllBytes(dirFase(2).resolve(dto.getArchivoPdfEstudiante())));
        assertEquals(sha256(PDF), fase.getSha256Pdf());
        assertEquals(PDF.length, fase.getTamanoPdfBytes());
    }

    @Test
    @DisplayName("Tutoría: al volver a subir se elimina el PDF anterior de la fase")
    void tutoriaReemplazaPdfAnterior() throws Exception {
        Files.createDirectories(dirFase(2));
        Files.writeString(dirFase(2).resolve("anterior.pdf"), "%PDF anterior");
        fase.setArchivoPdfEstudiante("anterior.pdf");

        tutoriaService.subirPdfCorregido(FASE_ID, pdf(PDF), ESTUDIANTE_USUARIO_ID);

        assertFalse(Files.exists(dirFase(2).resolve("anterior.pdf")));
        try (var archivos = Files.list(dirFase(2))) {
            assertEquals(1, archivos.count());
        }
    }

    @Test
    @DisplayName("Tutoría: si no se puede eliminar el PDF anterior, la carga continúa")
    void tutoriaContinuaSiNoEliminaAnterior() throws Exception {
        // Una carpeta con contenido no se puede borrar con deleteIfExists
        Files.createDirectories(dirFase(2).resolve("anterior.pdf/contenido"));
        fase.setArchivoPdfEstudiante("anterior.pdf");

        TutoriaFaseDTO dto = tutoriaService.subirPdfCorregido(FASE_ID, pdf(PDF), ESTUDIANTE_USUARIO_ID);

        assertTrue(Files.exists(dirFase(2).resolve(dto.getArchivoPdfEstudiante())));
        assertTrue(Files.exists(dirFase(2).resolve("anterior.pdf")));
    }

    @Test
    @DisplayName("Tutoría: mensajes cuando no se puede crear la carpeta y cuando falla la lectura")
    void tutoriaErroresDeDisco() throws Exception {
        RuntimeException lectura = assertThrows(RuntimeException.class,
                () -> tutoriaService.subirPdfCorregido(FASE_ID, pdfQueFallaAlLeer(0), ESTUDIANTE_USUARIO_ID));
        assertEquals("Error al calcular SHA-256 del archivo", lectura.getMessage());

        fase.setNumeroFase(1);
        Files.writeString(dirFase(1), "un archivo ocupa el lugar de la carpeta");
        RuntimeException carpeta = assertThrows(RuntimeException.class,
                () -> tutoriaService.subirPdfCorregido(FASE_ID, pdf(PDF), ESTUDIANTE_USUARIO_ID));
        assertEquals("No se pudo crear el directorio de uploads", carpeta.getMessage());

        verify(tutoriaFaseRepository, never()).save(any());
    }

    @Test
    @DisplayName("Tutoría: obtenerPdfFase devuelve el archivo guardado y falla con mensaje si no está")
    void tutoriaObtienePdf() throws Exception {
        TutoriaFaseDTO dto = tutoriaService.subirPdfCorregido(FASE_ID, pdf(PDF), ESTUDIANTE_USUARIO_ID);

        Resource recurso = tutoriaService.obtenerPdfFase(FASE_ID);
        assertEquals(dto.getArchivoPdfEstudiante(), recurso.getFilename());
        assertArrayEquals(PDF, recurso.getContentAsByteArray());

        Files.delete(dirFase(2).resolve(dto.getArchivoPdfEstudiante()));
        RuntimeException ex = assertThrows(RuntimeException.class, () -> tutoriaService.obtenerPdfFase(FASE_ID));
        assertEquals("Error al acceder al archivo PDF: No se puede leer el archivo PDF", ex.getMessage());
    }

    @Test
    @DisplayName("Tutoría: al aprobar la tercera fase se copia el PDF a la carpeta de anteproyectos")
    void tutoriaCopiaPdfFinal() throws Exception {
        prepararTerceraFase();
        Files.createDirectories(dirFase(3));
        Files.write(dirFase(3).resolve("final.pdf"), PDF);

        tutoriaService.aprobarFase(FASE_ID, DOCENTE_USUARIO_ID, null);

        assertArrayEquals(PDF, Files.readAllBytes(dirAnteproyectos.resolve("final.pdf")));
        assertTrue(Files.exists(dirFase(3).resolve("final.pdf")), "El original se conserva");
    }

    @Test
    @DisplayName("Tutoría: mensaje cuando no se puede copiar el PDF de la tercera fase")
    void tutoriaFallaAlCopiar() {
        prepararTerceraFase();

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> tutoriaService.aprobarFase(FASE_ID, DOCENTE_USUARIO_ID, null));

        assertEquals("No se pudo copiar el PDF de la Fase 3 al directorio de anteproyectos", ex.getMessage());
        assertInstanceOf(IOException.class, ex.getCause());
    }

    private void prepararTerceraFase() {
        fase.setNumeroFase(3);
        fase.setEstado("PENDIENTE_TUTOR");
        fase.setArchivoPdfEstudiante("final.pdf");
        when(tutoriaFaseRepository.countByTutorId(TUTOR_ID)).thenReturn(3L);
        when(tutoriaFaseRepository.countByTutorIdAndEstado(TUTOR_ID, "APROBADA")).thenReturn(3L);
        when(tutoriaFaseRepository.findByTutorIdOrderByNumeroFaseAsc(TUTOR_ID)).thenReturn(List.of(fase));
    }
}
