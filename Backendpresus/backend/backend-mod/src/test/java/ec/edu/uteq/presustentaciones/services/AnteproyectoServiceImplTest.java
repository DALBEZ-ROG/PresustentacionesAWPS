package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.entities.Anteproyecto;
import ec.edu.uteq.presustentaciones.entities.Estudiante;
import ec.edu.uteq.presustentaciones.entities.Solicitud;
import ec.edu.uteq.presustentaciones.entities.Usuario;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import ec.edu.uteq.presustentaciones.repositories.AnteproyectoRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import ec.edu.uteq.presustentaciones.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de AnteproyectoServiceImpl — RF-02:
 * carga del PDF (máx. 20 MB), validación de formato y verificación de
 * integridad mediante hash SHA-256.
 *
 * El repositorio está sustituido por dobles de prueba; el almacenamiento de
 * archivos usa un directorio temporal aislado por prueba.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AnteproyectoServiceImpl — RF-02")
class AnteproyectoServiceImplTest {

    @Mock private AnteproyectoRepository anteproyectoRepository;
    @Mock private SolicitudRepository solicitudRepository;
    @Mock private NotificacionService notificacionService;
    @Mock private UsuarioRepository usuarioRepository;

    @TempDir Path tempDir;

    private AnteproyectoServiceImpl service;

    private static final Long SOLICITUD_ID = 42L;

    /** Contenido PDF mínimo válido: empieza por la firma "%PDF". */
    private static final byte[] PDF_VALIDO =
            "%PDF-1.7\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF".getBytes(StandardCharsets.UTF_8);

    private Solicitud solicitud;

    @BeforeEach
    void setUp() {
        Usuario usuario = new Usuario();
        usuario.setId(3L);
        usuario.setNombre("Ana");
        usuario.setApellido("Perez");

        Estudiante estudiante = new Estudiante();
        estudiante.setId(7L);
        estudiante.setUsuario(usuario);

        solicitud = new Solicitud();
        solicitud.setId(SOLICITUD_ID);
        solicitud.setTituloTema("Sistema web de gestion de pre-sustentaciones");
        solicitud.setEstudiante(estudiante);
        solicitud.setEstado(EstadoSolicitud.CREADA);

        service = new AnteproyectoServiceImpl(anteproyectoRepository, solicitudRepository,
                notificacionService, usuarioRepository);
        ReflectionTestUtils.setField(service, "uploadDir", tempDir.toString());

        when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(solicitud));
        when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());
        when(anteproyectoRepository.save(any(Anteproyecto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.findByRol("ADMIN")).thenReturn(List.of());
    }

    private MockMultipartFile pdf(byte[] contenido) {
        return new MockMultipartFile("archivo", "anteproyecto.pdf", "application/pdf", contenido);
    }

    /** Hash SHA-256 calculado de forma independiente al código bajo prueba. */
    private static String sha256(byte[] datos) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // RF-02 · Hash SHA-256
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("RF-02 · Integridad SHA-256")
    class Integridad {

        @Test
        @DisplayName("Calcula y almacena el hash SHA-256 correcto del archivo cargado")
        void calculaHashCorrecto() throws Exception {
            Anteproyecto guardado = service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO));

            assertAll(
                    () -> assertEquals(sha256(PDF_VALIDO), guardado.getSha256Hash(),
                            "El hash almacenado debe ser el SHA-256 real del contenido"),
                    () -> assertEquals(64, guardado.getSha256Hash().length(),
                            "SHA-256 en hexadecimal tiene 64 caracteres"),
                    () -> assertEquals((long) PDF_VALIDO.length, guardado.getTamanoBytes()),
                    () -> assertEquals("ENVIADO", guardado.getEstado()),
                    () -> assertEquals(LocalDate.now(), guardado.getFechaEnvio()),
                    () -> assertSame(solicitud, guardado.getSolicitud())
            );
        }

        @Test
        @DisplayName("El archivo se escribe en disco con el contenido íntegro")
        void escribeArchivoEnDisco() throws IOException {
            Anteproyecto guardado = service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO));

            Path enDisco = tempDir.resolve(guardado.getArchivoPdf());
            assertTrue(Files.exists(enDisco));
            assertArrayEquals(PDF_VALIDO, Files.readAllBytes(enDisco));
        }

        @Test
        @DisplayName("verificarIntegridad devuelve true cuando el archivo no fue alterado")
        void verificaArchivoIntacto() {
            Anteproyecto guardado = service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO));
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(guardado));

            assertTrue(service.verificarIntegridad(SOLICITUD_ID));
        }

        @Test
        @DisplayName("verificarIntegridad detecta un archivo alterado en disco")
        void detectaArchivoAlterado() throws IOException {
            Anteproyecto guardado = service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO));
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(guardado));

            // Alteración de un solo byte del archivo almacenado
            Path enDisco = tempDir.resolve(guardado.getArchivoPdf());
            byte[] alterado = Files.readAllBytes(enDisco);
            alterado[alterado.length - 1] ^= 0x01;
            Files.write(enDisco, alterado);

            assertFalse(service.verificarIntegridad(SOLICITUD_ID),
                    "RF-02 exige detectar que el archivo fue modificado");
        }

        @Test
        @DisplayName("verificarIntegridad devuelve false si el archivo desapareció del disco")
        void detectaArchivoInexistente() throws IOException {
            Anteproyecto guardado = service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO));
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(guardado));
            Files.delete(tempDir.resolve(guardado.getArchivoPdf()));

            assertFalse(service.verificarIntegridad(SOLICITUD_ID));
        }

        @Test
        @DisplayName("verificarIntegridad devuelve false si no hay hash registrado")
        void sinHashRegistrado() {
            Anteproyecto sinHash = new Anteproyecto();
            sinHash.setArchivoPdf("cualquiera.pdf");
            sinHash.setSha256Hash(null);
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(sinHash));

            assertFalse(service.verificarIntegridad(SOLICITUD_ID));
        }

        @Test
        @DisplayName("verificarIntegridad falla si no existe el anteproyecto")
        void anteproyectoInexistente() {
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.verificarIntegridad(SOLICITUD_ID));
            assertTrue(ex.getMessage().contains("Anteproyecto no encontrado"));
        }

        @Test
        @DisplayName("Dos contenidos distintos producen hashes distintos")
        void hashesDistintosParaContenidosDistintos() {
            Anteproyecto primero = service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO));

            byte[] otro = "%PDF-1.7\nOtro contenido totalmente distinto\n%%EOF".getBytes(StandardCharsets.UTF_8);
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());
            Anteproyecto segundo = service.enviarAnteproyecto(SOLICITUD_ID, pdf(otro));

            assertNotEquals(primero.getSha256Hash(), segundo.getSha256Hash());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // RF-02 · Validación de tamaño y formato
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("RF-02 · Validación de tamaño y formato")
    class Validaciones {

        @Test
        @DisplayName("Rechaza un archivo que supera los 20 MB")
        void rechazaArchivoMayorA20MB() throws IOException {
            // Se simula el tamaño sin materializar 20 MB en memoria
            MultipartFile grande = mock(MultipartFile.class);
            when(grande.isEmpty()).thenReturn(false);
            when(grande.getSize()).thenReturn(AnteproyectoServiceImpl.TAMANO_MAXIMO_BYTES + 1);
            when(grande.getContentType()).thenReturn("application/pdf");
            when(grande.getOriginalFilename()).thenReturn("grande.pdf");
            when(grande.getInputStream()).thenReturn(new ByteArrayInputStream(PDF_VALIDO));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.enviarAnteproyecto(SOLICITUD_ID, grande));

            assertTrue(ex.getMessage().contains("20 MB"), "Mensaje real: " + ex.getMessage());
            verify(anteproyectoRepository, never()).save(any());
        }

        @Test
        @DisplayName("Acepta un archivo exactamente en el límite de 20 MB")
        void aceptaArchivoEnElLimite() throws IOException {
            MultipartFile enLimite = mock(MultipartFile.class);
            when(enLimite.isEmpty()).thenReturn(false);
            when(enLimite.getSize()).thenReturn(AnteproyectoServiceImpl.TAMANO_MAXIMO_BYTES);
            when(enLimite.getContentType()).thenReturn("application/pdf");
            when(enLimite.getOriginalFilename()).thenReturn("limite.pdf");
            when(enLimite.getInputStream())
                    .thenReturn(new ByteArrayInputStream(PDF_VALIDO))
                    .thenReturn(new ByteArrayInputStream(PDF_VALIDO));

            Anteproyecto guardado = service.enviarAnteproyecto(SOLICITUD_ID, enLimite);

            assertNotNull(guardado.getSha256Hash());
        }

        @Test
        @DisplayName("Rechaza un archivo que no es PDF por su tipo MIME")
        void rechazaArchivoNoPdfPorMime() {
            MockMultipartFile texto = new MockMultipartFile(
                    "archivo", "documento.txt", "text/plain",
                    "esto no es un pdf".getBytes(StandardCharsets.UTF_8));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.enviarAnteproyecto(SOLICITUD_ID, texto));

            assertTrue(ex.getMessage().contains("solo se admiten archivos PDF"),
                    "Mensaje real: " + ex.getMessage());
            verify(anteproyectoRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza un archivo con extensión distinta de .pdf")
        void rechazaExtensionIncorrecta() {
            MockMultipartFile disfrazado = new MockMultipartFile(
                    "archivo", "anteproyecto.docx", "application/pdf", PDF_VALIDO);

            assertThrows(RuntimeException.class,
                    () -> service.enviarAnteproyecto(SOLICITUD_ID, disfrazado));
            verify(anteproyectoRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza un archivo corrupto que solo aparenta ser PDF")
        void rechazaPdfCorrupto() {
            MockMultipartFile corrupto = new MockMultipartFile(
                    "archivo", "anteproyecto.pdf", "application/pdf",
                    "contenido binario que no empieza por la firma PDF".getBytes(StandardCharsets.UTF_8));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.enviarAnteproyecto(SOLICITUD_ID, corrupto));

            assertTrue(ex.getMessage().contains("corrupto") || ex.getMessage().contains("no es un PDF válido"),
                    "Mensaje real: " + ex.getMessage());
            verify(anteproyectoRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza un archivo vacío")
        void rechazaArchivoVacio() {
            MockMultipartFile vacio = new MockMultipartFile(
                    "archivo", "anteproyecto.pdf", "application/pdf", new byte[0]);

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.enviarAnteproyecto(SOLICITUD_ID, vacio));

            assertTrue(ex.getMessage().contains("adjuntar"), "Mensaje real: " + ex.getMessage());
        }

        @Test
        @DisplayName("Un archivo rechazado no deja residuos en el directorio de uploads")
        void archivoRechazadoNoDejaResiduos() throws IOException {
            MockMultipartFile texto = new MockMultipartFile(
                    "archivo", "documento.txt", "text/plain", "no pdf".getBytes(StandardCharsets.UTF_8));

            assertThrows(RuntimeException.class, () -> service.enviarAnteproyecto(SOLICITUD_ID, texto));

            try (var stream = Files.list(tempDir)) {
                assertEquals(0, stream.count(), "No debe escribirse nada en disco si el archivo se rechaza");
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Reglas de negocio de la carga
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Reglas de carga y revisión")
    class ReglasCarga {

        @Test
        @DisplayName("Falla si la solicitud no existe")
        void fallaSiSolicitudNoExiste() {
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.empty());

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO)));
            assertTrue(ex.getMessage().contains("Solicitud no encontrada"));
        }

        @Test
        @DisplayName("Bloquea la carga si la solicitud está SUSPENDIDA")
        void bloqueaCargaEnSolicitudSuspendida() {
            solicitud.setEstado(EstadoSolicitud.SUSPENDIDA);
            solicitud.setMotivoSuspension("Plagio detectado");

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO)));

            assertTrue(ex.getMessage().contains("suspendido"), "Mensaje real: " + ex.getMessage());
            verify(anteproyectoRepository, never()).save(any());
        }

        @Test
        @DisplayName("No permite reemplazar un PDF ya enviado y aún no rechazado")
        void noPermiteReemplazarPdfEnRevision() {
            Anteproyecto existente = new Anteproyecto();
            existente.setArchivoPdf("previo.pdf");
            existente.setEstado("ENVIADO");
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(existente));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO)));

            assertTrue(ex.getMessage().contains("No puedes reemplazar el PDF"));
        }

        @Test
        @DisplayName("Permite recargar el PDF si el anteproyecto fue RECHAZADO")
        void permiteRecargaTrasRechazo() {
            Anteproyecto existente = new Anteproyecto();
            existente.setId(9L);
            existente.setArchivoPdf("previo.pdf");
            existente.setEstado("RECHAZADO");
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(existente));

            Anteproyecto recargado = service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO));

            assertAll(
                    () -> assertEquals("ENVIADO", recargado.getEstado()),
                    () -> assertNotEquals("previo.pdf", recargado.getArchivoPdf()),
                    () -> assertNotNull(recargado.getSha256Hash())
            );
        }

        @Test
        @DisplayName("Aprobar el anteproyecto lo deja en APROBADO con observaciones")
        void apruebaAnteproyecto() {
            Anteproyecto ap = new Anteproyecto();
            ap.setId(9L);
            ap.setSolicitud(solicitud);
            when(anteproyectoRepository.findById(9L)).thenReturn(Optional.of(ap));

            Anteproyecto aprobado = service.aprobarAnteproyecto(9L, "Cumple la estructura");

            assertEquals("APROBADO", aprobado.getEstado());
            assertEquals("Cumple la estructura", aprobado.getObservaciones());
            verify(notificacionService).crearNotificacion(eq(3L), contains("APROBADO"));
        }

        @Test
        @DisplayName("Rechazar el anteproyecto lo deja en RECHAZADO con observaciones")
        void rechazaAnteproyecto() {
            Anteproyecto ap = new Anteproyecto();
            ap.setId(9L);
            ap.setSolicitud(solicitud);
            when(anteproyectoRepository.findById(9L)).thenReturn(Optional.of(ap));

            Anteproyecto rechazado = service.rechazarAnteproyecto(9L, "Falta marco teorico");

            assertEquals("RECHAZADO", rechazado.getEstado());
            assertEquals("Falta marco teorico", rechazado.getObservaciones());
            verify(notificacionService).crearNotificacion(eq(3L), contains("RECHAZADO"));
        }

        @Test
        @DisplayName("Aprobar o rechazar un anteproyecto inexistente falla")
        void fallaSobreAnteproyectoInexistente() {
            when(anteproyectoRepository.findById(9L)).thenReturn(Optional.empty());

            assertAll(
                    () -> assertThrows(RuntimeException.class, () -> service.aprobarAnteproyecto(9L, "x")),
                    () -> assertThrows(RuntimeException.class, () -> service.rechazarAnteproyecto(9L, "x"))
            );
        }

        @Test
        @DisplayName("buscarPorSolicitud delega en el repositorio")
        void buscaPorSolicitud() {
            Anteproyecto ap = new Anteproyecto();
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));

            assertSame(ap, service.buscarPorSolicitud(SOLICITUD_ID).orElseThrow());
        }

        @Test
        @DisplayName("Notifica a los coordinadores cuando se carga un anteproyecto")
        void notificaAdminsAlCargar() {
            Usuario admin = new Usuario();
            admin.setId(100L);
            when(usuarioRepository.findByRol("ADMIN")).thenReturn(List.of(admin));

            service.enviarAnteproyecto(SOLICITUD_ID, pdf(PDF_VALIDO));

            verify(notificacionService).crearNotificacion(eq(100L), contains("anteproyecto"));
        }
    }
}
