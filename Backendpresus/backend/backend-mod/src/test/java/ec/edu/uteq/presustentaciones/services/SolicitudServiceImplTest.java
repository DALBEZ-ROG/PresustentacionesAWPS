package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.entities.Anteproyecto;
import ec.edu.uteq.presustentaciones.entities.Carrera;
import ec.edu.uteq.presustentaciones.entities.Estudiante;
import ec.edu.uteq.presustentaciones.entities.PeriodoAcademico;
import ec.edu.uteq.presustentaciones.entities.Solicitud;
import ec.edu.uteq.presustentaciones.entities.Usuario;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import ec.edu.uteq.presustentaciones.repositories.AnteproyectoRepository;
import ec.edu.uteq.presustentaciones.repositories.EstudianteRepository;
import ec.edu.uteq.presustentaciones.repositories.PeriodoAcademicoRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import ec.edu.uteq.presustentaciones.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de SolicitudServiceImpl — RF-01 (creación de solicitud) y
 * RF-03 (transiciones de estado).
 *
 * Todas las dependencias de persistencia están sustituidas por dobles de prueba,
 * por lo que ninguna prueba depende de datos preexistentes en la base.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SolicitudServiceImpl — RF-01 y RF-03")
class SolicitudServiceImplTest {

    @Mock private SolicitudRepository solicitudRepository;
    @Mock private EstudianteRepository estudianteRepository;
    @Mock private AnteproyectoRepository anteproyectoRepository;
    @Mock private NotificacionService notificacionService;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PeriodoAcademicoRepository periodoAcademicoRepository;

    @InjectMocks private SolicitudServiceImpl service;

    private static final Long ESTUDIANTE_ID = 7L;
    private static final Long USUARIO_ID = 3L;
    private static final Long SOLICITUD_ID = 42L;
    private static final Long PERIODO_ID = 6L;
    private static final Long CARRERA_ID = 1L;
    private static final String CARRERA_NOMBRE = "Ingenieria en Software";
    private static final String TITULO_VALIDO = "Sistema web de gestion de pre-sustentaciones";

    private Usuario usuario;
    private Estudiante estudiante;
    private Carrera carrera;
    private PeriodoAcademico periodo;

    @BeforeEach
    void setUp() {
        carrera = new Carrera();
        carrera.setId(CARRERA_ID);
        carrera.setNombre(CARRERA_NOMBRE);

        usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setNombre("Ana");
        usuario.setApellido("Perez");
        usuario.setEmail("ana.perez@uteq.edu.ec");

        estudiante = new Estudiante();
        estudiante.setId(ESTUDIANTE_ID);
        estudiante.setUsuario(usuario);
        estudiante.setCarreraRef(carrera);
        estudiante.setExpedienteCodigo("EXP-0001");

        periodo = new PeriodoAcademico();
        periodo.setId(PERIODO_ID);
        periodo.setNombre("2026-PAO-I");
        periodo.setActivo(true);

        // RF-01: la creación siempre resuelve el período académico vigente
        when(periodoAcademicoRepository.findByActivoTrue()).thenReturn(Optional.of(periodo));
    }

    /** Solicitud mínima válida tal como llega desde el controlador. */
    private Solicitud datosEntrada() {
        Solicitud s = new Solicitud();
        s.setTituloTema(TITULO_VALIDO);
        s.setModalidad("PROYECTO");
        return s;
    }

    private Solicitud solicitudPersistida(EstadoSolicitud estado) {
        Solicitud s = new Solicitud();
        s.setId(SOLICITUD_ID);
        s.setTituloTema(TITULO_VALIDO);
        s.setEstudiante(estudiante);
        s.setEstado(estado);
        s.setFechaRegistro(LocalDateTime.now().minusDays(1));
        s.setActualizadoEn(LocalDateTime.now().minusDays(1));
        return s;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // RF-01 — Creación de la solicitud
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("RF-01 · Creación de solicitud")
    class CreacionSolicitud {

        @Test
        @DisplayName("Crea la solicitud en estado CREADA y la vincula al expediente del estudiante")
        void creaPrimeraSolicitudCorrectamente() {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID)).thenReturn(List.of());
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud creada = service.crearSolicitud(ESTUDIANTE_ID, datosEntrada());

            assertAll(
                    () -> assertEquals(EstadoSolicitud.CREADA, creada.getEstado()),
                    () -> assertSame(estudiante, creada.getEstudiante()),
                    () -> assertEquals(usuario, creada.getCreadoPor()),
                    () -> assertEquals(usuario, creada.getActualizadoPor()),
                    () -> assertEquals(TITULO_VALIDO, creada.getTituloTema())
            );
            verify(solicitudRepository).save(any(Solicitud.class));
        }

        @Test
        @DisplayName("Registra automáticamente fecha y hora de creación")
        void registraFechaYHoraAutomaticamente() {
            LocalDateTime antes = LocalDateTime.now().minusSeconds(1);
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID)).thenReturn(List.of());
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud creada = service.crearSolicitud(ESTUDIANTE_ID, datosEntrada());
            LocalDateTime despues = LocalDateTime.now().plusSeconds(1);

            assertNotNull(creada.getFechaRegistro(), "RF-01 exige registrar fecha y hora");
            assertNotNull(creada.getActualizadoEn());
            assertTrue(creada.getFechaRegistro().isAfter(antes) && creada.getFechaRegistro().isBefore(despues),
                    "La fecha de registro debe fijarse en el instante de la creación");
        }

        @Test
        @DisplayName("Rechaza una segunda solicitud cuando ya existe una activa")
        void rechazaSegundaSolicitudActiva() {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID))
                    .thenReturn(List.of(solicitudPersistida(EstadoSolicitud.CREADA)));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.crearSolicitud(ESTUDIANTE_ID, datosEntrada()));

            assertTrue(ex.getMessage().contains("Ya tienes una solicitud registrada"));
            verify(solicitudRepository, never()).save(any());
        }

        @ParameterizedTest(name = "estado previo {0} → permite crear una nueva")
        @EnumSource(value = EstadoSolicitud.class, names = {"SUSPENDIDA", "RECHAZADA"})
        @DisplayName("Permite una nueva solicitud si la anterior fue suspendida o rechazada")
        void permiteNuevaSolicitudTrasSuspensionORechazo(EstadoSolicitud estadoPrevio) {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID))
                    .thenReturn(List.of(solicitudPersistida(estadoPrevio)));
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud creada = service.crearSolicitud(ESTUDIANTE_ID, datosEntrada());

            assertEquals(EstadoSolicitud.CREADA, creada.getEstado());
        }

        @ParameterizedTest(name = "estado previo {0} → bloquea la creación")
        @EnumSource(value = EstadoSolicitud.class,
                names = {"CREADA", "ENVIADA", "APROBADA", "TUTORIA", "EVALUACION", "CALIFICADA", "COMPLETADA"})
        @DisplayName("Bloquea la creación mientras exista una solicitud en curso")
        void bloqueaCreacionConSolicitudEnCurso(EstadoSolicitud estadoPrevio) {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID))
                    .thenReturn(List.of(solicitudPersistida(estadoPrevio)));

            assertThrows(RuntimeException.class, () -> service.crearSolicitud(ESTUDIANTE_ID, datosEntrada()));
            verify(solicitudRepository, never()).save(any());
        }

        @Test
        @DisplayName("Vincula la solicitud al período académico vigente")
        void vinculaAlPeriodoActivo() {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID)).thenReturn(List.of());
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud creada = service.crearSolicitud(ESTUDIANTE_ID, datosEntrada());

            assertSame(periodo, creada.getPeriodoAcademico(),
                    "RF-01 exige vincular la solicitud al período académico");
        }

        @Test
        @DisplayName("La unicidad se evalúa solo dentro del período vigente, no globalmente")
        void unicidadSeEvaluaPorPeriodo() {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            // El estudiante tiene una solicitud COMPLETADA, pero de OTRO período:
            // la consulta acotada al período vigente no la devuelve.
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID)).thenReturn(List.of());
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud creada = service.crearSolicitud(ESTUDIANTE_ID, datosEntrada());

            assertEquals(EstadoSolicitud.CREADA, creada.getEstado());
            // Se consulta acotando por período, nunca el histórico completo del estudiante
            verify(solicitudRepository).findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID);
            verify(solicitudRepository, never()).findByEstudianteId(ESTUDIANTE_ID);
        }

        @Test
        @DisplayName("El mensaje de rechazo identifica el período en conflicto")
        void mensajeDeRechazoNombraElPeriodo() {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID))
                    .thenReturn(List.of(solicitudPersistida(EstadoSolicitud.ENVIADA)));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.crearSolicitud(ESTUDIANTE_ID, datosEntrada()));

            assertTrue(ex.getMessage().contains("2026-PAO-I"), "Mensaje real: " + ex.getMessage());
        }

        @Test
        @DisplayName("Falla si no hay ningún período académico activo")
        void fallaSinPeriodoActivo() {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(periodoAcademicoRepository.findByActivoTrue()).thenReturn(Optional.empty());

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.crearSolicitud(ESTUDIANTE_ID, datosEntrada()));

            assertTrue(ex.getMessage().contains("período académico activo"));
            verify(solicitudRepository, never()).save(any());
        }

        @Test
        @DisplayName("Falla si el estudiante no existe")
        void fallaSiEstudianteNoExiste() {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.empty());

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.crearSolicitud(ESTUDIANTE_ID, datosEntrada()));

            assertTrue(ex.getMessage().contains("Estudiante no encontrado"));
        }

        @Test
        @DisplayName("Normaliza el título colapsando espacios repetidos")
        void normalizaTitulo() {
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID)).thenReturn(List.of());
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud datos = datosEntrada();
            datos.setTituloTema("   Sistema   web   de   pre-sustentaciones  ");

            Solicitud creada = service.crearSolicitud(ESTUDIANTE_ID, datos);

            assertEquals("Sistema web de pre-sustentaciones", creada.getTituloTema());
        }

        @Test
        @DisplayName("Rechaza título vacío")
        void rechazaTituloVacio() {
            Solicitud datos = datosEntrada();
            datos.setTituloTema("   ");

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.crearSolicitud(ESTUDIANTE_ID, datos));

            assertTrue(ex.getMessage().contains("obligatorio"));
        }

        @Test
        @DisplayName("Rechaza título nulo")
        void rechazaTituloNulo() {
            Solicitud datos = datosEntrada();
            datos.setTituloTema(null);

            assertThrows(RuntimeException.class, () -> service.crearSolicitud(ESTUDIANTE_ID, datos));
        }

        @Test
        @DisplayName("Rechaza título más corto que el mínimo permitido")
        void rechazaTituloCorto() {
            Solicitud datos = datosEntrada();
            datos.setTituloTema("corto");

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.crearSolicitud(ESTUDIANTE_ID, datos));

            assertTrue(ex.getMessage().contains(String.valueOf(SolicitudServiceImpl.TITULO_TEMA_MIN)));
        }

        @Test
        @DisplayName("Rechaza título más largo que el máximo permitido")
        void rechazaTituloLargo() {
            Solicitud datos = datosEntrada();
            datos.setTituloTema("a".repeat(SolicitudServiceImpl.TITULO_TEMA_MAX + 1));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.crearSolicitud(ESTUDIANTE_ID, datos));

            assertTrue(ex.getMessage().contains("no puede superar"));
        }

        @Test
        @DisplayName("crearSolicitudPorUsuario resuelve el estudiante desde el usuario del JWT")
        void creaPorUsuarioResuelveEstudiante() {
            when(estudianteRepository.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.of(estudiante));
            when(estudianteRepository.findById(ESTUDIANTE_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteIdAndPeriodoId(ESTUDIANTE_ID, PERIODO_ID)).thenReturn(List.of());
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud creada = service.crearSolicitudPorUsuario(USUARIO_ID, datosEntrada());

            assertEquals(EstadoSolicitud.CREADA, creada.getEstado());
            assertSame(estudiante, creada.getEstudiante());
        }

        @Test
        @DisplayName("crearSolicitudPorUsuario falla si el usuario no tiene perfil de estudiante")
        void creaPorUsuarioSinPerfilFalla() {
            when(estudianteRepository.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.empty());

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.crearSolicitudPorUsuario(USUARIO_ID, datosEntrada()));

            assertTrue(ex.getMessage().contains("No existe perfil de estudiante"));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // RF-03 — Transiciones de estado
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("RF-03 · Transiciones de estado")
    class TransicionesEstado {

        @Test
        @DisplayName("Transición válida CREADA → ENVIADA cuando el PDF ya fue cargado")
        void enviaSolicitudConPdf() {
            Solicitud s = solicitudPersistida(EstadoSolicitud.CREADA);
            Anteproyecto ap = new Anteproyecto();
            ap.setArchivoPdf("solicitud_42_abc.pdf");

            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));
            when(usuarioRepository.findByRol("ADMIN")).thenReturn(List.of());

            Solicitud enviada = service.enviarSolicitud(SOLICITUD_ID);

            assertEquals(EstadoSolicitud.ENVIADA, enviada.getEstado());
        }

        @Test
        @DisplayName("Transición inválida: no permite ENVIAR sin PDF cargado")
        void noEnviaSinPdf() {
            Solicitud s = solicitudPersistida(EstadoSolicitud.CREADA);
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.empty());

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.enviarSolicitud(SOLICITUD_ID));

            assertTrue(ex.getMessage().contains("Debes cargar el PDF"));
            assertEquals(EstadoSolicitud.CREADA, s.getEstado(), "El estado no debe cambiar");
            verify(solicitudRepository, never()).save(any());
        }

        @Test
        @DisplayName("Transición inválida: anteproyecto existente sin archivo tampoco permite enviar")
        void noEnviaConAnteproyectoSinArchivo() {
            Solicitud s = solicitudPersistida(EstadoSolicitud.CREADA);
            Anteproyecto ap = new Anteproyecto();
            ap.setArchivoPdf("   ");

            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
            when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));

            assertThrows(RuntimeException.class, () -> service.enviarSolicitud(SOLICITUD_ID));
        }

        @Test
        @DisplayName("Transición válida ENVIADA → APROBADA y notifica al estudiante")
        void apruebaSolicitud() {
            Solicitud s = solicitudPersistida(EstadoSolicitud.ENVIADA);
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud aprobada = service.aprobarSolicitud(SOLICITUD_ID);

            assertEquals(EstadoSolicitud.APROBADA, aprobada.getEstado());
            verify(notificacionService).crearNotificacion(eq(USUARIO_ID), contains("APROBADA"));
        }

        @Test
        @DisplayName("Transición válida ENVIADA → RECHAZADA registrando la observación")
        void rechazaConObservacion() {
            Solicitud s = solicitudPersistida(EstadoSolicitud.ENVIADA);
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud rechazada = service.rechazarConObservacion(SOLICITUD_ID, "Tema fuera de linea de investigacion");

            assertAll(
                    () -> assertEquals(EstadoSolicitud.RECHAZADA, rechazada.getEstado()),
                    () -> assertEquals("Tema fuera de linea de investigacion", rechazada.getObservaciones())
            );
            verify(notificacionService).crearNotificacion(eq(USUARIO_ID), contains("RECHAZADA"));
        }

        @Test
        @DisplayName("rechazarSolicitud sin observación deja el campo sin modificar")
        void rechazaSinObservacion() {
            Solicitud s = solicitudPersistida(EstadoSolicitud.ENVIADA);
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud rechazada = service.rechazarSolicitud(SOLICITUD_ID);

            assertEquals(EstadoSolicitud.RECHAZADA, rechazada.getEstado());
            assertNull(rechazada.getObservaciones());
        }

        @ParameterizedTest(name = "{0} es suspendible")
        @EnumSource(value = EstadoSolicitud.class,
                names = {"CREADA", "ENVIADA", "APROBADA", "TUTORIA", "EVALUACION", "CALIFICADA"})
        @DisplayName("Transición válida: estados en curso pueden suspenderse")
        void suspendeEstadosValidos(EstadoSolicitud estado) {
            Solicitud s = solicitudPersistida(estado);
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
            when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

            Solicitud suspendida = service.suspenderSolicitud(SOLICITUD_ID, "Plagio detectado");

            assertAll(
                    () -> assertEquals(EstadoSolicitud.SUSPENDIDA, suspendida.getEstado()),
                    () -> assertEquals("Plagio detectado", suspendida.getMotivoSuspension()),
                    () -> assertNotNull(suspendida.getSuspendidoEn())
            );
        }

        @ParameterizedTest(name = "{0} NO es suspendible")
        @EnumSource(value = EstadoSolicitud.class, names = {"COMPLETADA", "SUSPENDIDA", "RECHAZADA"})
        @DisplayName("Transición inválida: estados terminales no pueden suspenderse")
        void noSuspendeEstadosTerminales(EstadoSolicitud estado) {
            Solicitud s = solicitudPersistida(estado);
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.suspenderSolicitud(SOLICITUD_ID, "Motivo cualquiera"));

            assertTrue(ex.getMessage().contains("no puede ser suspendida"));
            verify(solicitudRepository, never()).save(any());
        }

        @Test
        @DisplayName("Transición inválida: suspender sin motivo es rechazado")
        void noSuspendeSinMotivo() {
            Solicitud s = solicitudPersistida(EstadoSolicitud.ENVIADA);
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.suspenderSolicitud(SOLICITUD_ID, "  "));

            assertTrue(ex.getMessage().contains("motivo"));
            verify(solicitudRepository, never()).save(any());
        }

        @Test
        @DisplayName("Operaciones sobre una solicitud inexistente fallan explícitamente")
        void fallaConSolicitudInexistente() {
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.empty());

            assertAll(
                    () -> assertThrows(RuntimeException.class, () -> service.aprobarSolicitud(SOLICITUD_ID)),
                    () -> assertThrows(RuntimeException.class, () -> service.rechazarSolicitud(SOLICITUD_ID)),
                    () -> assertThrows(RuntimeException.class, () -> service.enviarSolicitud(SOLICITUD_ID)),
                    () -> assertThrows(RuntimeException.class, () -> service.suspenderSolicitud(SOLICITUD_ID, "x"))
            );
        }

        @Test
        @DisplayName("EstadoSolicitud.esSuspendible refleja la regla para todos los estados del catálogo")
        void reglaEsSuspendible() {
            assertFalse(EstadoSolicitud.esSuspendible(null));
            for (EstadoSolicitud e : EstadoSolicitud.values()) {
                boolean esperado = e != EstadoSolicitud.COMPLETADA
                        && e != EstadoSolicitud.SUSPENDIDA
                        && e != EstadoSolicitud.RECHAZADA;
                assertEquals(esperado, e.esSuspendible(), "Regla incorrecta para " + e);
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Consultas (RF-03 · lectura de estado)
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Consultas de solicitudes")
    class Consultas {

        @Test
        @DisplayName("listarSolicitudes delega en la consulta con fetch de estudiante")
        void listaTodas() {
            List<Solicitud> esperado = List.of(solicitudPersistida(EstadoSolicitud.ENVIADA));
            when(solicitudRepository.findAllWithEstudiante()).thenReturn(esperado);

            assertEquals(esperado, service.listarSolicitudes());
            verify(solicitudRepository).findAllWithEstudiante();
        }

        @Test
        @DisplayName("las solicitudes consultadas siguen entregando el nombre de la carrera")
        void listaTodasEntregaNombreDeCarrera() {
            when(solicitudRepository.findAllWithEstudiante())
                    .thenReturn(List.of(solicitudPersistida(EstadoSolicitud.ENVIADA)));

            Estudiante devuelto = service.listarSolicitudes().get(0).getEstudiante();

            assertEquals(CARRERA_NOMBRE, devuelto.getCarrera(),
                    "la normalización no debe alterar lo que ve el consumidor");
            assertEquals(CARRERA_ID, devuelto.getCarreraRef().getId());
        }

        @Test
        @DisplayName("listarPorEstudiante delega en el repositorio")
        void listaPorEstudiante() {
            List<Solicitud> esperado = List.of(solicitudPersistida(EstadoSolicitud.CREADA));
            when(solicitudRepository.findByEstudianteId(ESTUDIANTE_ID)).thenReturn(esperado);

            assertEquals(esperado, service.listarPorEstudiante(ESTUDIANTE_ID));
        }

        @Test
        @DisplayName("listarPorUsuario resuelve primero el expediente del estudiante")
        void listaPorUsuario() {
            List<Solicitud> esperado = List.of(solicitudPersistida(EstadoSolicitud.APROBADA));
            when(estudianteRepository.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteId(ESTUDIANTE_ID)).thenReturn(esperado);

            assertEquals(esperado, service.listarPorUsuario(USUARIO_ID));
        }

        @Test
        @DisplayName("listarPorUsuario falla si el usuario no tiene expediente")
        void listaPorUsuarioSinPerfil() {
            when(estudianteRepository.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.empty());

            assertThrows(RuntimeException.class, () -> service.listarPorUsuario(USUARIO_ID));
        }

        @Test
        @DisplayName("listarPorEmail resuelve el usuario desde el subject del JWT")
        void listaPorEmail() {
            List<Solicitud> esperado = List.of(solicitudPersistida(EstadoSolicitud.ENVIADA));
            when(usuarioRepository.findByEmail("ana.perez@uteq.edu.ec")).thenReturn(Optional.of(usuario));
            when(estudianteRepository.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.findByEstudianteId(ESTUDIANTE_ID)).thenReturn(esperado);

            assertEquals(esperado, service.listarPorEmail("ana.perez@uteq.edu.ec"));
        }

        @Test
        @DisplayName("listarPorEmail falla si el email no corresponde a ningún usuario")
        void listaPorEmailInexistente() {
            when(usuarioRepository.findByEmail("nadie@uteq.edu.ec")).thenReturn(Optional.empty());

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.listarPorEmail("nadie@uteq.edu.ec"));

            assertTrue(ex.getMessage().contains("Usuario no encontrado"));
        }

        @Test
        @DisplayName("obtenerPorId devuelve el estado actual de la solicitud")
        void obtienePorId() {
            Solicitud s = solicitudPersistida(EstadoSolicitud.APROBADA);
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));

            Optional<Solicitud> resultado = service.obtenerPorId(SOLICITUD_ID);

            assertTrue(resultado.isPresent());
            assertEquals(EstadoSolicitud.APROBADA, resultado.get().getEstado());
        }

        @Test
        @DisplayName("obtenerPorId devuelve vacío si no existe")
        void obtienePorIdInexistente() {
            when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.empty());

            assertTrue(service.obtenerPorId(SOLICITUD_ID).isEmpty());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Notificaciones (robustez)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Notifica a todos los coordinadores al enviar la solicitud")
    void notificaATodosLosAdmins() {
        Solicitud s = solicitudPersistida(EstadoSolicitud.CREADA);
        Anteproyecto ap = new Anteproyecto();
        ap.setArchivoPdf("archivo.pdf");

        Usuario admin1 = new Usuario(); admin1.setId(100L);
        Usuario admin2 = new Usuario(); admin2.setId(200L);

        when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
        when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));
        when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.findByRol("ADMIN")).thenReturn(List.of(admin1, admin2));

        service.enviarSolicitud(SOLICITUD_ID);

        ArgumentCaptor<Long> destinatarios = ArgumentCaptor.forClass(Long.class);
        verify(notificacionService, times(2)).crearNotificacion(destinatarios.capture(), anyString());
        assertEquals(List.of(100L, 200L), destinatarios.getAllValues());
    }

    @Test
    @DisplayName("Un fallo al notificar no impide completar la transición de estado")
    void falloDeNotificacionNoRompeElFlujo() {
        Solicitud s = solicitudPersistida(EstadoSolicitud.CREADA);
        Anteproyecto ap = new Anteproyecto();
        ap.setArchivoPdf("archivo.pdf");

        Usuario admin = new Usuario(); admin.setId(100L);

        when(solicitudRepository.findById(SOLICITUD_ID)).thenReturn(Optional.of(s));
        when(anteproyectoRepository.findBySolicitudId(SOLICITUD_ID)).thenReturn(Optional.of(ap));
        when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.findByRol("ADMIN")).thenReturn(List.of(admin));
        when(notificacionService.crearNotificacion(anyLong(), anyString()))
                .thenThrow(new RuntimeException("SMTP caído"));

        Solicitud enviada = service.enviarSolicitud(SOLICITUD_ID);

        assertEquals(EstadoSolicitud.ENVIADA, enviada.getEstado());
    }
}
