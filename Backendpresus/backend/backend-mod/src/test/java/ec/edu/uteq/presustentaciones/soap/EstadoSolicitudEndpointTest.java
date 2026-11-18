package ec.edu.uteq.presustentaciones.soap;

import ec.edu.uteq.presustentaciones.services.EstadoConsultaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("EstadoSolicitudEndpoint — consulta de estado por SOAP")
class EstadoSolicitudEndpointTest {

    @Mock
    private EstadoConsultaService estadoConsultaService;

    @InjectMocks
    private EstadoSolicitudEndpoint endpoint;

    private ConsultarEstadoSolicitudRequest peticion(long id) {
        ConsultarEstadoSolicitudRequest peticion = new ConsultarEstadoSolicitudRequest();
        peticion.setSolicitudId(id);
        return peticion;
    }

    @Test
    @DisplayName("Copia al contrato SOAP los mismos datos que devuelve el servicio de estado")
    void copiaLosDatosDelServicio() {
        Map<String, Object> estado = new HashMap<>();
        estado.put("solicitudId", 7L);
        estado.put("solicitudEstado", "APROBADA");
        estado.put("anteproyectoEstado", "ENVIADO");
        estado.put("anteproyectoIntegridadVerificada", true);
        estado.put("cronogramaFecha", LocalDateTime.of(2026, 11, 23, 9, 0));
        estado.put("cronogramaSala", "Sala 1");
        estado.put("evaluacionNotaInstructor", 8.5);
        estado.put("actaGenerada", true);
        estado.put("actaFirmasCompletadas", 2L);
        estado.put("actaFirmasRequeridas", 3);
        estado.put("actaCompleta", false);
        estado.put("timestamp", 1000L);
        when(estadoConsultaService.obtenerEstadoSolicitud(7L)).thenReturn(estado);

        ConsultarEstadoSolicitudResponse respuesta = endpoint.consultarEstado(peticion(7L));

        assertEquals(7L, respuesta.getSolicitudId());
        assertEquals("APROBADA", respuesta.getSolicitudEstado());
        assertEquals("ENVIADO", respuesta.getAnteproyectoEstado());
        assertTrue(respuesta.getAnteproyectoIntegridadVerificada());
        assertEquals("2026-11-23T09:00", respuesta.getCronogramaFecha());
        assertEquals("Sala 1", respuesta.getCronogramaSala());
        assertEquals(8.5, respuesta.getEvaluacionNotaInstructor());
        assertNull(respuesta.getEvaluacionNotaJurado());
        assertTrue(respuesta.isActaGenerada());
        assertEquals(2L, respuesta.getActaFirmasCompletadas());
        assertEquals(3, respuesta.getActaFirmasRequeridas());
        assertFalse(respuesta.getActaCompleta());
        assertEquals(1000L, respuesta.getTimestamp());
    }

    @Test
    @DisplayName("Lanza un SOAP Fault de cliente si la solicitud no existe")
    void solicitudInexistenteLanzaFault() {
        Map<String, Object> vacio = new HashMap<>();
        vacio.put("actaGenerada", false);
        vacio.put("timestamp", 1000L);
        when(estadoConsultaService.obtenerEstadoSolicitud(99L)).thenReturn(vacio);

        SolicitudNoEncontradaException error =
                assertThrows(SolicitudNoEncontradaException.class, () -> endpoint.consultarEstado(peticion(99L)));
        assertEquals("No existe la solicitud 99", error.getMessage());
    }
}
