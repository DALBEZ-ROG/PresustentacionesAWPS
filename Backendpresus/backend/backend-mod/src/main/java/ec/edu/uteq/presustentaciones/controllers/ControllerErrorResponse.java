package ec.edu.uteq.presustentaciones.controllers;

import org.springframework.http.ResponseEntity;

import java.util.Map;

/** Construye la respuesta de error histórica usada por los endpoints RE-02. */
final class ControllerErrorResponse {

    private ControllerErrorResponse() {
    }

    static ResponseEntity<Map<String, String>> badRequest(Exception exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }

    static ResponseEntity<Map<String, Object>> badRequestObject(Exception exception) {
        return ResponseEntity.badRequest().body(Map.of("error", (Object) exception.getMessage()));
    }
}
