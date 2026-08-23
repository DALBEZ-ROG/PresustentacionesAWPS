package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.entities.Acta;
import ec.edu.uteq.presustentaciones.entities.ActaFirma;
import ec.edu.uteq.presustentaciones.entities.Anteproyecto;
import ec.edu.uteq.presustentaciones.entities.Cronograma;
import ec.edu.uteq.presustentaciones.entities.Evaluacion;
import ec.edu.uteq.presustentaciones.entities.Sala;
import ec.edu.uteq.presustentaciones.entities.Solicitud;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import ec.edu.uteq.presustentaciones.repositories.ActaRepository;
import ec.edu.uteq.presustentaciones.repositories.AnteproyectoRepository;
import ec.edu.uteq.presustentaciones.repositories.CronogramaRepository;
import ec.edu.uteq.presustentaciones.repositories.EvaluacionRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de EstadoConsultaServiceImpl — RF-03.
 *
 * Verifican el contrato JSON de la consulta agregada de estado tras trasladar la
 * lógica desde EstadoTiempoRealController (discrepancia D5, separación de capas).
 * Todos los repositorios —incluidos los de cronograma, evaluación y actas— están
 * sustituidos por dobles de prueba, por lo que ninguna prueba toca la base de datos.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("EstadoConsultaServiceImpl — RF-03 consulta agregada de estado")
class EstadoConsultaServiceImplTest {

    @Mock private SolicitudRepository solicitudRepo;
    @Mock private AnteproyectoRepository anteproyectoRepo;
    @Mock private CronogramaRepository cronogramaRepo;
    @Mock private ActaRepository actaRepo;
    @Mock private EvaluacionRepository evaluacionRepo;

    @InjectMocks private EstadoConsultaServiceImpl service;

    private static final Long SOLICITUD_ID = 42L;

    private Solicitud solicitud;

    @BeforeEach
    void setUp() {
        solicitud = new Solicitud();
        solicitud.setId(SOLICITUD_ID);
        solicitud.setEstado(EstadoSolicitud.ENVIADA);

        // Por defecto: ninguna etapa posterior existe todavía
        when(solicitudRepo.findById(SOLICITUD_ID)).thenReturn(Optional.of(solicitud));
        when(anteproyectoRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());
        when(cronogramaRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());
        when(evaluacionRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());
        when(actaRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());
    }

    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Estado individual")
    class EstadoIndividual {

        @Test
        @DisplayName("Incluye el estado de la solicitud y su identificador")
        void incluyeEstadoDeSolicitud() {
            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertAll(
                    () -> assertEquals(EstadoSolicitud.ENVIADA, estado.get("solicitudEstado")),
                    () -> assertEquals(SOLICITUD_ID, estado.get("solicitudId"))
            );
        }

        @Test
        @DisplayName("Siempre incluye actaGenerada=false y un timestamp cuando no hay acta")
        void incluyeActaGeneradaYTimestamp() {
            long antes = System.currentTimeMillis();
            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);
            long despues = System.currentTimeMillis();

            assertEquals(false, estado.get("actaGenerada"));
            long ts = (Long) estado.get("timestamp");
            assertTrue(ts >= antes && ts <= despues, "El timestamp debe ser el del momento de la consulta");
        }

        @Test
        @DisplayName("Omite las claves de las etapas que aún no existen")
        void omiteEtapasInexistentes() {
            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertAll(
                    () -> assertFalse(estado.containsKey("anteproyectoEstado")),
                    () -> assertFalse(estado.containsKey("cronogramaFecha")),
                    () -> assertFalse(estado.containsKey("evaluacionNotaInstructor")),
                    () -> assertFalse(estado.containsKey("actaFirmasCompletadas"))
            );
        }

        @Test
        @DisplayName("Expone el hash SHA-256 del anteproyecto y marca la integridad verificada")
        void incluyeAnteproyectoConHash() {
            Anteproyecto ap = new Anteproyecto();
            ap.setEstado("ENVIADO");
            ap.setSha256Hash("a".repeat(64));
            when(anteproyectoRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));

            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertAll(
                    () -> assertEquals("ENVIADO", estado.get("anteproyectoEstado")),
                    () -> assertEquals("a".repeat(64), estado.get("anteproyectoSha256")),
                    () -> assertEquals(true, estado.get("anteproyectoIntegridadVerificada"))
            );
        }

        @Test
        @DisplayName("Marca la integridad como no verificada si el anteproyecto no tiene hash")
        void anteproyectoSinHash() {
            Anteproyecto ap = new Anteproyecto();
            ap.setEstado("ENVIADO");
            ap.setSha256Hash(null);
            when(anteproyectoRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));

            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertAll(
                    () -> assertNull(estado.get("anteproyectoSha256")),
                    () -> assertEquals(false, estado.get("anteproyectoIntegridadVerificada"))
            );
        }

        @Test
        @DisplayName("Incluye fecha, sala y estado del cronograma cuando existe")
        void incluyeCronograma() {
            Sala sala = new Sala();
            sala.setNombre("Aula 204");
            Cronograma c = new Cronograma();
            c.setFechaInicio(LocalDateTime.of(2026, 9, 10, 9, 0));
            c.setSala(sala);
            c.setEstado("ACTIVO");
            when(cronogramaRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(c));

            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertAll(
                    () -> assertEquals(LocalDateTime.of(2026, 9, 10, 9, 0), estado.get("cronogramaFecha")),
                    () -> assertEquals("Aula 204", estado.get("cronogramaSala")),
                    () -> assertEquals("ACTIVO", estado.get("cronogramaEstado"))
            );
        }

        @Test
        @DisplayName("Tolera un cronograma sin sala asignada")
        void cronogramaSinSala() {
            Cronograma c = new Cronograma();
            c.setFechaInicio(LocalDateTime.of(2026, 9, 10, 9, 0));
            c.setSala(null);
            when(cronogramaRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(c));

            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertTrue(estado.containsKey("cronogramaSala"));
            assertNull(estado.get("cronogramaSala"));
        }

        @Test
        @DisplayName("Incluye las notas de la evaluación cuando existe")
        void incluyeEvaluacion() {
            Evaluacion e = new Evaluacion();
            e.setNotaInstructor(8.5);
            e.setNotaJurado(9.0);
            when(evaluacionRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(e));

            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertAll(
                    () -> assertEquals(8.5, estado.get("evaluacionNotaInstructor")),
                    () -> assertEquals(9.0, estado.get("evaluacionNotaJurado"))
            );
        }

        @Test
        @DisplayName("Reporta el acta como incompleta mientras falte alguna firma")
        void actaConFirmasPendientes() {
            ActaFirma firmada = new ActaFirma();
            firmada.setFirmada(true);
            ActaFirma pendiente = new ActaFirma();
            pendiente.setFirmada(false);

            Acta acta = new Acta();
            acta.setFirmas(List.of(firmada, pendiente));
            when(actaRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(acta));

            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertAll(
                    () -> assertEquals(true, estado.get("actaGenerada")),
                    () -> assertEquals(1L, estado.get("actaFirmasCompletadas")),
                    () -> assertEquals(2L, estado.get("actaFirmasRequeridas")),
                    () -> assertEquals(false, estado.get("actaCompleta"))
            );
        }

        @Test
        @DisplayName("Reporta el acta como completa cuando todas las firmas están puestas")
        void actaCompleta() {
            ActaFirma f1 = new ActaFirma();
            f1.setFirmada(true);
            ActaFirma f2 = new ActaFirma();
            f2.setFirmada(true);

            Acta acta = new Acta();
            acta.setFirmas(List.of(f1, f2));
            when(actaRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(acta));

            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertEquals(true, estado.get("actaCompleta"));
            assertEquals(2L, estado.get("actaFirmasCompletadas"));
        }

        @Test
        @DisplayName("Una solicitud inexistente devuelve el mapa mínimo sin lanzar excepción")
        void solicitudInexistente() {
            when(solicitudRepo.findById(SOLICITUD_ID)).thenReturn(Optional.empty());

            Map<String, Object> estado = service.obtenerEstadoSolicitud(SOLICITUD_ID);

            assertAll(
                    () -> assertFalse(estado.containsKey("solicitudEstado")),
                    () -> assertEquals(false, estado.get("actaGenerada")),
                    () -> assertTrue(estado.containsKey("timestamp"))
            );
        }

        @Test
        @DisplayName("Consulta cada repositorio exactamente una vez por solicitud")
        void consultaCadaRepositorioUnaVez() {
            service.obtenerEstadoSolicitud(SOLICITUD_ID);

            verify(solicitudRepo, times(1)).findById(SOLICITUD_ID);
            verify(anteproyectoRepo, times(1)).findBySolicitudId(SOLICITUD_ID);
            verify(cronogramaRepo, times(1)).findBySolicitudId(SOLICITUD_ID);
            verify(evaluacionRepo, times(1)).findBySolicitudId(SOLICITUD_ID);
            verify(actaRepo, times(1)).findBySolicitudId(SOLICITUD_ID);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Estado por lotes")
    class EstadoBatch {

        @Test
        @DisplayName("Devuelve una entrada por cada identificador solicitado")
        void devuelveEntradaPorCadaId() {
            Solicitud otra = new Solicitud();
            otra.setId(43L);
            otra.setEstado(EstadoSolicitud.APROBADA);
            when(solicitudRepo.findById(43L)).thenReturn(Optional.of(otra));
            when(evaluacionRepo.findBySolicitudId(43L)).thenReturn(Optional.empty());

            Map<Long, Map<String, Object>> res = service.obtenerEstadoBatch(List.of(SOLICITUD_ID, 43L));

            assertAll(
                    () -> assertEquals(2, res.size()),
                    () -> assertEquals(EstadoSolicitud.ENVIADA, res.get(SOLICITUD_ID).get("estado")),
                    () -> assertEquals(EstadoSolicitud.APROBADA, res.get(43L).get("estado"))
            );
        }

        @Test
        @DisplayName("Marca evaluada=true solo cuando existe evaluación")
        void marcaEvaluada() {
            when(evaluacionRepo.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(new Evaluacion()));

            Map<Long, Map<String, Object>> res = service.obtenerEstadoBatch(List.of(SOLICITUD_ID));

            assertEquals(true, res.get(SOLICITUD_ID).get("evaluada"));
        }

        @Test
        @DisplayName("Marca evaluada=false cuando no existe evaluación")
        void marcaNoEvaluada() {
            Map<Long, Map<String, Object>> res = service.obtenerEstadoBatch(List.of(SOLICITUD_ID));

            assertEquals(false, res.get(SOLICITUD_ID).get("evaluada"));
        }

        @Test
        @DisplayName("Una solicitud inexistente aparece sin clave estado pero con evaluada=false")
        void idInexistenteEnBatch() {
            when(solicitudRepo.findById(99L)).thenReturn(Optional.empty());
            when(evaluacionRepo.findBySolicitudId(99L)).thenReturn(Optional.empty());

            Map<Long, Map<String, Object>> res = service.obtenerEstadoBatch(List.of(99L));

            assertAll(
                    () -> assertTrue(res.containsKey(99L)),
                    () -> assertFalse(res.get(99L).containsKey("estado")),
                    () -> assertEquals(false, res.get(99L).get("evaluada"))
            );
        }

        @Test
        @DisplayName("Una lista vacía devuelve un mapa vacío sin consultar repositorios")
        void listaVacia() {
            Map<Long, Map<String, Object>> res = service.obtenerEstadoBatch(List.of());

            assertTrue(res.isEmpty());
            verifyNoInteractions(solicitudRepo);
        }

        @Test
        @DisplayName("Una lista nula devuelve un mapa vacío en lugar de fallar")
        void listaNula() {
            assertTrue(service.obtenerEstadoBatch(null).isEmpty());
        }
    }
}
