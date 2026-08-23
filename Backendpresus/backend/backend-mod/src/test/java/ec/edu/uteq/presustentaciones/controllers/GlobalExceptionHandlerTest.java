package ec.edu.uteq.presustentaciones.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas del manejador global de excepciones.
 *
 * Cubren dos defectos detectados en pruebas end-to-end contra la API real:
 *  · AccessDeniedException caía en el manejador de RuntimeException y devolvía
 *    400 en lugar de 403, ocultando que se trataba de una falta de permisos.
 *  · MaxUploadSizeExceededException devolvía el mensaje por defecto del
 *    contenedor ("Maximum upload size exceeded"), sin indicar el límite de RF-02.
 */
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    @DisplayName("Una denegación de permisos devuelve 403, no 400")
    void accesoDenegadoDevuelve403() {
        ResponseEntity<Map<String, String>> r =
                handler.handleAccessDenied(new AccessDeniedException("Access is denied"));

        assertAll(
                () -> assertEquals(HttpStatus.FORBIDDEN, r.getStatusCode()),
                () -> assertNotNull(r.getBody()),
                () -> assertTrue(r.getBody().get("mensaje").contains("permisos"))
        );
    }

    @Test
    @DisplayName("El 403 no filtra el mensaje interno de Spring Security")
    void accesoDenegadoNoFiltraDetalleInterno() {
        ResponseEntity<Map<String, String>> r =
                handler.handleAccessDenied(new AccessDeniedException("Access is denied"));

        assertFalse(r.getBody().get("mensaje").contains("Access is denied"));
    }

    @Test
    @DisplayName("Un archivo que supera el límite devuelve 413 con el tamaño declarado en RF-02")
    void archivoDemasiadoGrandeDevuelve413() {
        ResponseEntity<Map<String, String>> r =
                handler.handleMaxUploadSize(new MaxUploadSizeExceededException(20L * 1024 * 1024));

        assertAll(
                () -> assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, r.getStatusCode()),
                () -> assertTrue(r.getBody().get("mensaje").contains("20 MB")),
                () -> assertFalse(r.getBody().get("mensaje").contains("Maximum upload size"))
        );
    }

    @Test
    @DisplayName("Las credenciales incorrectas siguen devolviendo 401")
    void credencialesIncorrectasDevuelve401() {
        ResponseEntity<Map<String, String>> r =
                handler.handleBadCredentials(new BadCredentialsException("Bad credentials"));

        assertEquals(HttpStatus.UNAUTHORIZED, r.getStatusCode());
        assertTrue(r.getBody().get("mensaje").contains("incorrectos"));
    }

    @Test
    @DisplayName("Una RuntimeException de negocio sigue devolviendo 400 con su mensaje")
    void errorDeNegocioDevuelve400() {
        ResponseEntity<Map<String, String>> r =
                handler.handleRuntimeException(new RuntimeException("Ya tienes una solicitud registrada"));

        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
        assertEquals("Ya tienes una solicitud registrada", r.getBody().get("mensaje"));
    }
}
