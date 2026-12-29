package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.dto.TutoriaFaseDTO;
import ec.edu.uteq.presustentaciones.dto.TutoriaMensajeDTO;
import ec.edu.uteq.presustentaciones.dto.TutoriaResumenDTO;
import ec.edu.uteq.presustentaciones.entities.*;
import ec.edu.uteq.presustentaciones.enums.EstadoSolicitud;
import ec.edu.uteq.presustentaciones.repositories.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@Transactional(readOnly = true)
public class TutoriaServiceImpl implements TutoriaService {

    /** Una tutoría se completa cuando sus tres fases están aprobadas. */
    private static final int TOTAL_FASES = 3;

    private static final String FASE_PENDIENTE_ESTUDIANTE = "PENDIENTE_ESTUDIANTE";
    private static final String FASE_PENDIENTE_TUTOR = "PENDIENTE_TUTOR";
    private static final String FASE_APROBADA = "APROBADA";
    private static final String TUTORIA_COMPLETADA = "COMPLETADA";

    private static final long TAMANO_MAXIMO_PDF_BYTES = 10L * 1024 * 1024;

    private final TutorRepository tutorRepository;
    private final TutoriaFaseRepository tutoriaFaseRepository;
    private final TutoriaMensajeRepository tutoriaMensajeRepository;
    private final UsuarioRepository usuarioRepository;
    private final AnteproyectoRepository anteproyectoRepository;
    private final NotificacionService notificacionService;
    private final AlmacenamientoPdf almacenamiento;

    public TutoriaServiceImpl(TutorRepository tutorRepository,
                              TutoriaFaseRepository tutoriaFaseRepository,
                              TutoriaMensajeRepository tutoriaMensajeRepository,
                              UsuarioRepository usuarioRepository,
                              AnteproyectoRepository anteproyectoRepository,
                              NotificacionService notificacionService,
                              AlmacenamientoPdf almacenamiento) {
        this.tutorRepository = tutorRepository;
        this.tutoriaFaseRepository = tutoriaFaseRepository;
        this.tutoriaMensajeRepository = tutoriaMensajeRepository;
        this.usuarioRepository = usuarioRepository;
        this.anteproyectoRepository = anteproyectoRepository;
        this.notificacionService = notificacionService;
        this.almacenamiento = almacenamiento;
    }

    // ── Resumen ───────────────────────────────────────────────────────────────

    @Override
    public TutoriaResumenDTO obtenerResumen(Long tutorId, Long usuarioId) {
        Tutor tutor = tutorRepository.findById(tutorId)
                .orElseThrow(() -> new RuntimeException("Tutor no encontrado"));

        return construirResumenParaTutor(tutor, usuarioId);
    }

    // ── Fases ─────────────────────────────────────────────────────────────────

    @Override
    public List<TutoriaFaseDTO> obtenerFases(Long tutorId) {
        return tutoriaFaseRepository.findByTutorIdOrderByNumeroFaseAsc(tutorId).stream()
                .map(this::mapFaseConMensajes)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public TutoriaFaseDTO crearFaseConObservacion(Long tutorId, Long tutorUsuarioId, String observacion) {
        Tutor tutor = tutorRepository.findById(tutorId)
                .orElseThrow(() -> new RuntimeException("Tutor no encontrado"));

        if (!tutor.getDocente().getUsuario().getId().equals(tutorUsuarioId)) {
            throw new RuntimeException("No autorizado");
        }

        long totalFases = tutoriaFaseRepository.countByTutorId(tutorId);
        if (totalFases >= TOTAL_FASES) {
            throw new RuntimeException("No se pueden crear más de 3 fases de revisión");
        }

        if (totalFases > 0) {
            List<TutoriaFase> fases = tutoriaFaseRepository.findByTutorIdOrderByNumeroFaseAsc(tutorId);
            TutoriaFase ultima = fases.get(fases.size() - 1);
            if (!FASE_APROBADA.equals(ultima.getEstado())) {
                throw new RuntimeException("Debes aprobar la fase actual antes de crear una nueva");
            }
        }

        TutoriaFase fase = TutoriaFase.builder()
                .tutor(tutor)
                .numeroFase((int) totalFases + 1)
                .estado(FASE_PENDIENTE_ESTUDIANTE)
                .build();
        fase = tutoriaFaseRepository.save(fase);

        Usuario tutorUsuario = usuarioRepository.findById(tutorUsuarioId)
                .orElseThrow(() -> new RuntimeException("Usuario tutor no encontrado"));

        TutoriaMensaje mensaje = TutoriaMensaje.builder()
                .fase(fase)
                .remitente(tutorUsuario)
                .contenido(observacion)
                .tipo("OBSERVACION")
                .leido(false)
                .build();
        tutoriaMensajeRepository.save(mensaje);

        // Notificar al estudiante que se inició una nueva fase
        try {
            Long estudianteUsuarioId = tutor.getSolicitud().getEstudiante().getUsuario().getId();
            String nombreTutor = tutorUsuario.getNombre() + " " + tutorUsuario.getApellido();
            String tituloTema = tutor.getSolicitud().getTituloTema();
            notificacionService.crearNotificacion(estudianteUsuarioId,
                    String.format("📝 Tu tutor %s ha iniciado la Fase %d de la tutoría \"%s\". Revisa las observaciones y sube tus correcciones.",
                            nombreTutor, fase.getNumeroFase(), tituloTema));
        } catch (Exception e) {
            log.warn("No se pudo notificar al estudiante sobre nueva fase: {}", e.getMessage());
        }

        return mapFaseConMensajes(fase);
    }

    // ── Subida de PDF ─────────────────────────────────────────────────────────

    @Override
    @Transactional
    public TutoriaFaseDTO subirPdfCorregido(Long faseId, MultipartFile archivo, Long estudianteUsuarioId) {
        TutoriaFase fase = buscarFase(faseId);
        validarCarga(fase, estudianteUsuarioId);
        validarPdf(archivo);

        fase = guardarCorrecciones(fase, archivo);

        Usuario estudiante = usuarioRepository.findById(estudianteUsuarioId)
                .orElseThrow(() -> new RuntimeException("Usuario estudiante no encontrado"));
        registrarMensaje(fase, estudiante, "He subido las correcciones solicitadas.", "RESPUESTA");
        notificarCorreccionesAlTutor(fase, estudiante);

        return mapFaseConMensajes(fase);
    }

    private void validarCarga(TutoriaFase fase, Long estudianteUsuarioId) {
        Solicitud solicitud = fase.getTutor().getSolicitud();
        if (!solicitud.getEstudiante().getUsuario().getId().equals(estudianteUsuarioId)) {
            throw new RuntimeException("No autorizado");
        }
        if ("SUSPENDIDA".equals(solicitud.getEstado())) {
            throw new RuntimeException("No puedes subir más archivos. Este tema ha sido suspendido por: " + solicitud.getMotivoSuspension());
        }
        if (!FASE_PENDIENTE_ESTUDIANTE.equals(fase.getEstado())) {
            throw new RuntimeException("Solo puedes subir el PDF cuando el tutor ha enviado observaciones");
        }
    }

    private void validarPdf(MultipartFile archivo) {
        if (!"application/pdf".equals(archivo.getContentType())) {
            throw new RuntimeException("Solo se permiten archivos PDF");
        }
        if (archivo.getSize() > TAMANO_MAXIMO_PDF_BYTES) {
            throw new RuntimeException("El archivo no puede superar los 10 MB");
        }
    }

    /** Guarda el PDF en disco y deja la fase a la espera de la revisión del tutor. */
    private TutoriaFase guardarCorrecciones(TutoriaFase fase, MultipartFile archivo) {
        Long tutorId = fase.getTutor().getId();
        int numeroFase = fase.getNumeroFase();
        String nombreArchivo = "tutor_" + tutorId + "_fase" + numeroFase + "_" + UUID.randomUUID() + ".pdf";
        String sha256 = almacenamiento.guardarPdfFase(archivo, tutorId, numeroFase,
                nombreArchivo, fase.getArchivoPdfEstudiante());

        fase.setArchivoPdfEstudiante(nombreArchivo);
        fase.setSha256Pdf(sha256);
        fase.setTamanoPdfBytes(archivo.getSize());
        fase.setEstado(FASE_PENDIENTE_TUTOR);
        return tutoriaFaseRepository.save(fase);
    }

    private void notificarCorreccionesAlTutor(TutoriaFase fase, Usuario estudiante) {
        try {
            Long tutorUsuarioId = fase.getTutor().getDocente().getUsuario().getId();
            String tituloTema = fase.getTutor().getSolicitud().getTituloTema();
            notificacionService.crearNotificacion(tutorUsuarioId,
                    String.format("📄 %s ha subido correcciones en la Fase %d de la tutoría \"%s\". Revisa el PDF.",
                            nombreCompleto(estudiante), fase.getNumeroFase(), tituloTema));
        } catch (Exception e) {
            log.warn("No se pudo notificar al tutor sobre PDF subido: {}", e.getMessage());
        }
    }

    // ── Aprobación ────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public TutoriaFaseDTO aprobarFase(Long faseId, Long tutorUsuarioId, String comentario) {
        TutoriaFase fase = buscarFase(faseId);
        validarAprobacion(fase, tutorUsuarioId);

        fase = marcarAprobada(fase);

        Usuario tutorUsuario = usuarioRepository.findById(tutorUsuarioId)
                .orElseThrow(() -> new RuntimeException("Usuario tutor no encontrado"));
        registrarMensaje(fase, tutorUsuario,
                comentario != null && !comentario.isBlank() ? comentario : "Fase aprobada.", "APROBACION");

        boolean tutoriaCompletada = todasLasFasesAprobadas(fase.getTutor().getId());
        if (tutoriaCompletada) {
            completarTutoria(fase.getTutor());
        }
        notificarAprobacionAlEstudiante(fase, tutorUsuario, tutoriaCompletada);

        return mapFaseConMensajes(fase);
    }

    private void validarAprobacion(TutoriaFase fase, Long tutorUsuarioId) {
        if (!fase.getTutor().getDocente().getUsuario().getId().equals(tutorUsuarioId)) {
            throw new RuntimeException("No autorizado");
        }
        if (!FASE_PENDIENTE_TUTOR.equals(fase.getEstado())) {
            throw new RuntimeException("No puedes aprobar una fase sin correcciones del estudiante");
        }
        if (fase.getArchivoPdfEstudiante() == null) {
            throw new RuntimeException("No existe un PDF del estudiante para aprobar");
        }
    }

    private TutoriaFase marcarAprobada(TutoriaFase fase) {
        fase.setEstado(FASE_APROBADA);
        fase.setFechaAprobacion(LocalDateTime.now());
        return tutoriaFaseRepository.save(fase);
    }

    private boolean todasLasFasesAprobadas(Long tutorId) {
        long totalFases = tutoriaFaseRepository.countByTutorId(tutorId);
        long fasesAprobadas = tutoriaFaseRepository.countByTutorIdAndEstado(tutorId, FASE_APROBADA);
        return totalFases == TOTAL_FASES && fasesAprobadas == TOTAL_FASES;
    }

    /** Cierra la tutoría y convierte el PDF de la última fase en el anteproyecto aprobado. */
    private void completarTutoria(Tutor tutor) {
        tutor.setEstado(TUTORIA_COMPLETADA);
        tutorRepository.save(tutor);

        TutoriaFase faseFinal = tutoriaFaseRepository.findByTutorIdOrderByNumeroFaseAsc(tutor.getId())
                .stream()
                .filter(f -> f.getNumeroFase() == TOTAL_FASES)
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Fase 3 no encontrada"));

        almacenamiento.copiarFaseAAnteproyectos(tutor.getId(), TOTAL_FASES, faseFinal.getArchivoPdfEstudiante());

        anteproyectoRepository.findBySolicitudId(tutor.getSolicitud().getId())
                .ifPresent(anteproyecto -> publicarPdfFinal(anteproyecto, faseFinal));
    }

    private void publicarPdfFinal(Anteproyecto anteproyecto, TutoriaFase faseFinal) {
        anteproyecto.setArchivoPdf(faseFinal.getArchivoPdfEstudiante());
        anteproyecto.setSha256Hash(faseFinal.getSha256Pdf());
        anteproyecto.setTamanoBytes(faseFinal.getTamanoPdfBytes());
        anteproyecto.setEstado("APROBADO");
        anteproyecto.setObservaciones("PDF final aprobado tras completar las 3 fases de tutoría");
        anteproyectoRepository.save(anteproyecto);
    }

    private void notificarAprobacionAlEstudiante(TutoriaFase fase, Usuario tutorUsuario, boolean tutoriaCompletada) {
        try {
            Solicitud solicitud = fase.getTutor().getSolicitud();
            Long estudianteUsuarioId = solicitud.getEstudiante().getUsuario().getId();
            String msg;
            if (tutoriaCompletada) {
                msg = String.format("🎉 ¡Tutoría completada! Tu tutor %s ha aprobado la Fase 3 de \"%s\". Las 3 fases están aprobadas. Puedes continuar con el proceso de sustentación.",
                        nombreCompleto(tutorUsuario), solicitud.getTituloTema());
            } else {
                msg = String.format("✅ Tu tutor %s ha aprobado la Fase %d de la tutoría \"%s\".",
                        nombreCompleto(tutorUsuario), fase.getNumeroFase(), solicitud.getTituloTema());
            }
            notificacionService.crearNotificacion(estudianteUsuarioId, msg);
        } catch (Exception e) {
            log.warn("No se pudo notificar al estudiante sobre fase aprobada: {}", e.getMessage());
        }
    }

    // ── Mensajes ──────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public TutoriaMensajeDTO enviarMensaje(Long faseId, Long remitenteId, String contenido, String tipo) {
        TutoriaFase fase = tutoriaFaseRepository.findById(faseId)
                .orElseThrow(() -> new RuntimeException("Fase no encontrada"));

        Usuario remitente = usuarioRepository.findById(remitenteId)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

        TutoriaMensaje mensaje = TutoriaMensaje.builder()
                .fase(fase)
                .remitente(remitente)
                .contenido(contenido)
                .tipo(tipo)
                .leido(false)
                .build();

        TutoriaMensajeDTO dto = mapMensaje(tutoriaMensajeRepository.save(mensaje));

        // Notificar al destinatario
        try {
            Tutor tutor = fase.getTutor();
            Long estudianteUsuarioId = tutor.getSolicitud().getEstudiante().getUsuario().getId();
            Long tutorUsuarioId = tutor.getDocente().getUsuario().getId();
            String nombreRemitente = remitente.getNombre() + " " + remitente.getApellido();
            String tituloTema = tutor.getSolicitud().getTituloTema();

            // Si el remitente es el tutor → notificar al estudiante
            // Si el remitente es el estudiante → notificar al tutor
            Long destinatarioId = remitenteId.equals(tutorUsuarioId) ? estudianteUsuarioId : tutorUsuarioId;

            String msg = String.format(
                "💬 Nuevo mensaje de %s en la tutoría de \"%s\" (Fase %d).",
                nombreRemitente, tituloTema, fase.getNumeroFase());

            notificacionService.crearNotificacion(destinatarioId, msg);
        } catch (Exception e) {
            log.warn("No se pudo notificar mensaje de tutoría: {}", e.getMessage());
        }

        return dto;
    }

    @Override
    @Transactional
    public void marcarMensajesLeidos(Long faseId, Long usuarioId) {
        List<TutoriaMensaje> noLeidos = tutoriaMensajeRepository
                .findByFaseIdAndLeidoFalseAndRemitenteIdNot(faseId, usuarioId);
        noLeidos.forEach(m -> m.setLeido(true));
        tutoriaMensajeRepository.saveAll(noLeidos);
    }

    // ── PDF ───────────────────────────────────────────────────────────────────

    @Override
    public Resource obtenerPdfFase(Long faseId) {
        TutoriaFase fase = tutoriaFaseRepository.findById(faseId)
                .orElseThrow(() -> new RuntimeException("Fase no encontrada"));

        if (fase.getArchivoPdfEstudiante() == null) {
            throw new RuntimeException("Esta fase no tiene PDF cargado");
        }

        Path ruta = almacenamiento.rutaPdfFase(fase.getTutor().getId(), fase.getNumeroFase(),
                fase.getArchivoPdfEstudiante()).normalize();

        try {
            Resource resource = new UrlResource(ruta.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new RuntimeException("No se puede leer el archivo PDF");
            }
            return resource;
        } catch (Exception e) {
            throw new RuntimeException("Error al acceder al archivo PDF: " + e.getMessage(), e);
        }
    }

    // ── Listados por usuario ──────────────────────────────────────────────────

    @Override
    public List<TutoriaResumenDTO> obtenerTutoriasEstudiante(Long estudianteUsuarioId) {
        return tutorRepository.findBySolicitudEstudianteUsuarioId(estudianteUsuarioId).stream()
                .map(tutor -> construirResumenParaTutor(tutor, estudianteUsuarioId))
                .collect(Collectors.toList());
    }

    @Override
    public List<TutoriaResumenDTO> obtenerTutoriasDocente(Long docenteUsuarioId) {
        return tutorRepository.findByDocenteUsuarioId(docenteUsuarioId).stream()
                .map(tutor -> construirResumenParaTutor(tutor, docenteUsuarioId))
                .collect(Collectors.toList());
    }

    // ── Helpers privados ──────────────────────────────────────────────────────

    private TutoriaFase buscarFase(Long faseId) {
        return tutoriaFaseRepository.findById(faseId)
                .orElseThrow(() -> new RuntimeException("Fase no encontrada"));
    }

    private void registrarMensaje(TutoriaFase fase, Usuario remitente, String contenido, String tipo) {
        tutoriaMensajeRepository.save(TutoriaMensaje.builder()
                .fase(fase)
                .remitente(remitente)
                .contenido(contenido)
                .tipo(tipo)
                .leido(false)
                .build());
    }

    private static String nombreCompleto(Usuario usuario) {
        return usuario.getNombre() + " " + usuario.getApellido();
    }

    private TutoriaResumenDTO construirResumenParaTutor(Tutor tutor, Long usuarioId) {
        Long tutorId = tutor.getId();
        List<TutoriaFase> fases = tutoriaFaseRepository.findByTutorIdOrderByNumeroFaseAsc(tutorId);

        long mensajesNoLeidos = fases.stream()
                .mapToLong(fase -> tutoriaMensajeRepository
                        .countByFaseIdAndLeidoFalseAndRemitenteIdNot(fase.getId(), usuarioId))
                .sum();

        long fasesAprobadas = tutoriaFaseRepository.countByTutorIdAndEstado(tutorId, FASE_APROBADA);

        Solicitud solicitud = tutor.getSolicitud();
        String nombreEstudiante = solicitud.getEstudiante().getUsuario().getNombre()
                + " " + solicitud.getEstudiante().getUsuario().getApellido();
        String nombreTutor = tutor.getDocente().getUsuario().getNombre()
                + " " + tutor.getDocente().getUsuario().getApellido();

        boolean solicitudSuspendida = solicitud.getEstado() == EstadoSolicitud.SUSPENDIDA;

        return TutoriaResumenDTO.builder()
                .tutorId(tutorId)
                .solicitudId(solicitud.getId())
                .tituloTema(solicitud.getTituloTema())
                .nombreEstudiante(nombreEstudiante)
                .nombreTutor(nombreTutor)
                .totalFases(fases.size())
                .fasesAprobadas(fasesAprobadas)
                .estadoTutoria(tutor.getEstado())
                .mensajesNoLeidos(mensajesNoLeidos)
                .solicitudSuspendida(solicitudSuspendida)
                .build();
    }

    private TutoriaFaseDTO mapFaseConMensajes(TutoriaFase fase) {
        List<TutoriaMensajeDTO> mensajes = tutoriaMensajeRepository
                .findByFaseIdOrderByFechaEnvioAsc(fase.getId()).stream()
                .map(this::mapMensaje)
                .collect(Collectors.toList());

        return TutoriaFaseDTO.builder()
                .id(fase.getId())
                .tutorId(fase.getTutor().getId())
                .numeroFase(fase.getNumeroFase())
                .estado(fase.getEstado())
                .fechaInicio(fase.getFechaInicio())
                .fechaAprobacion(fase.getFechaAprobacion())
                .archivoPdfEstudiante(fase.getArchivoPdfEstudiante())
                .tamanoPdfBytes(fase.getTamanoPdfBytes())
                .mensajes(mensajes)
                .build();
    }

    private TutoriaMensajeDTO mapMensaje(TutoriaMensaje m) {
        String nombreRemitente = m.getRemitente().getNombre() + " " + m.getRemitente().getApellido();
        return TutoriaMensajeDTO.builder()
                .id(m.getId())
                .faseId(m.getFase().getId())
                .remitenteId(m.getRemitente().getId())
                .nombreRemitente(nombreRemitente)
                .contenido(m.getContenido())
                .fechaEnvio(m.getFechaEnvio())
                .tipo(m.getTipo())
                .leido(m.getLeido())
                .build();
    }
}
