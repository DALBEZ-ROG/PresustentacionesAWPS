package ec.edu.uteq.presustentaciones.soap;

import ec.edu.uteq.presustentaciones.services.EstadoConsultaService;
import lombok.RequiredArgsConstructor;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import java.util.Map;

@Endpoint
@RequiredArgsConstructor
public class EstadoSolicitudEndpoint {

    public static final String NAMESPACE = "http://uteq.edu.ec/presustentaciones/estado";

    private final EstadoConsultaService estadoConsultaService;

    @PayloadRoot(namespace = NAMESPACE, localPart = "ConsultarEstadoSolicitudRequest")
    @ResponsePayload
    public ConsultarEstadoSolicitudResponse consultarEstado(@RequestPayload ConsultarEstadoSolicitudRequest peticion) {
        Map<String, Object> estado = estadoConsultaService.obtenerEstadoSolicitud(peticion.getSolicitudId());
        if (!estado.containsKey("solicitudId")) {
            throw new SolicitudNoEncontradaException(peticion.getSolicitudId());
        }

        ConsultarEstadoSolicitudResponse respuesta = new ConsultarEstadoSolicitudResponse();
        respuesta.setSolicitudId(entero(estado.get("solicitudId")));
        respuesta.setSolicitudEstado(texto(estado.get("solicitudEstado")));
        respuesta.setAnteproyectoEstado(texto(estado.get("anteproyectoEstado")));
        respuesta.setAnteproyectoSha256(texto(estado.get("anteproyectoSha256")));
        respuesta.setAnteproyectoIntegridadVerificada((Boolean) estado.get("anteproyectoIntegridadVerificada"));
        respuesta.setCronogramaFecha(texto(estado.get("cronogramaFecha")));
        respuesta.setCronogramaSala(texto(estado.get("cronogramaSala")));
        respuesta.setCronogramaEstado(texto(estado.get("cronogramaEstado")));
        respuesta.setEvaluacionNotaInstructor(decimal(estado.get("evaluacionNotaInstructor")));
        respuesta.setEvaluacionNotaJurado(decimal(estado.get("evaluacionNotaJurado")));
        respuesta.setActaGenerada(Boolean.TRUE.equals(estado.get("actaGenerada")));
        respuesta.setActaFirmasCompletadas(entero(estado.get("actaFirmasCompletadas")));
        Long requeridas = entero(estado.get("actaFirmasRequeridas"));
        respuesta.setActaFirmasRequeridas(requeridas == null ? null : requeridas.intValue());
        respuesta.setActaCompleta((Boolean) estado.get("actaCompleta"));
        Long timestamp = entero(estado.get("timestamp"));
        respuesta.setTimestamp(timestamp == null ? System.currentTimeMillis() : timestamp);
        return respuesta;
    }

    private static String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }

    private static Long entero(Object valor) {
        return valor instanceof Number numero ? numero.longValue() : null;
    }

    private static Double decimal(Object valor) {
        return valor instanceof Number numero ? numero.doubleValue() : null;
    }
}
