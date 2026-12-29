package ec.edu.uteq.presustentaciones.config;

import ec.edu.uteq.presustentaciones.controllers.AnteproyectoController;
import ec.edu.uteq.presustentaciones.controllers.NotificacionController;
import ec.edu.uteq.presustentaciones.controllers.SalaController;
import ec.edu.uteq.presustentaciones.controllers.UsuarioController;
import ec.edu.uteq.presustentaciones.repositories.SalaRepository;
import ec.edu.uteq.presustentaciones.security.jwt.JwtAuthenticationFilter;
import ec.edu.uteq.presustentaciones.security.jwt.JwtTokenProvider;
import ec.edu.uteq.presustentaciones.services.AnteproyectoService;
import ec.edu.uteq.presustentaciones.services.IUsuarioService;
import ec.edu.uteq.presustentaciones.services.NotificacionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;

/**
 * RE-01 · Prueba de caracterización del comportamiento CORS del backend.
 *
 * Recorre una matriz de endpoints, orígenes y métodos, y registra el estado HTTP
 * y las cabeceras Access-Control-* que devuelve la cadena completa de filtros
 * (Spring Security + Spring MVC). El resultado se compara con la línea base
 * guardada en src/test/resources/cors/linea-base-cors.txt, obtenida sobre el
 * código anterior a la reingeniería. Si una reestructuración de la configuración
 * altera cualquier respuesta, la prueba falla.
 *
 * Para regenerar la línea base (solo sobre código cuyo comportamiento se quiere
 * fijar): mvn test -Dtest=CorsCaracterizacionTest -Dcors.regenerar=true
 */
@WebMvcTest(controllers = {
        SalaController.class,
        UsuarioController.class,
        NotificacionController.class,
        AnteproyectoController.class
})
@DisplayName("RE-01 · Caracterización de CORS")
class CorsCaracterizacionTest {

    /**
     * Contexto mínimo: la configuración real del paquete config (la que exista en
     * cada versión), el filtro JWT y cuatro controladores representativos.
     * Se excluyen las clases que necesitan base de datos o el servicio SOAP.
     */
    @SpringBootConfiguration
    @ComponentScan(
            basePackageClasses = SecurityConfig.class,
            excludeFilters = @ComponentScan.Filter(
                    type = FilterType.ASSIGNABLE_TYPE,
                    classes = {DataInitializer.class, WebServiceConfig.class}))
    @Import({
            JwtAuthenticationFilter.class,
            SalaController.class,
            UsuarioController.class,
            NotificacionController.class,
            AnteproyectoController.class
    })
    static class ContextoCors {
    }

    private static final String LINEA_BASE = "/cors/linea-base-cors.txt";

    /** Endpoints GET: cada controlador declara (o no) CORS de forma distinta. */
    private static final List<String> ENDPOINTS = List.of(
            "/api/salas",                      // @CrossOrigin(4200)
            "/api/usuarios",                   // @CrossOrigin(4200, 3000)
            "/api/notificaciones",             // @CrossOrigin(4200), tiene endpoints PATCH
            "/api/anteproyectos/solicitud/1",  // sin @CrossOrigin
            "/api/auth/login"                  // ruta pública, controlador fuera del contexto
    );

    private static final List<String> ORIGENES = List.of(
            "http://localhost:4200",
            "http://localhost:3000",
            "http://sitio-externo.example"
    );

    private static final List<String> METODOS = List.of("GET", "POST", "PUT", "PATCH", "DELETE");

    private static final List<String> CABECERAS = List.of(
            HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
            HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
            HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
            HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS,
            HttpHeaders.ACCESS_CONTROL_MAX_AGE,
            HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS
    );

    @Autowired
    private MockMvc mockMvc;

    @MockBean private SalaRepository salaRepository;
    @MockBean private IUsuarioService usuarioService;
    @MockBean private NotificacionService notificacionService;
    @MockBean private AnteproyectoService anteproyectoService;
    @MockBean private JwtTokenProvider jwtTokenProvider;
    @MockBean private UserDetailsService userDetailsService;

    @Test
    @DisplayName("Las respuestas CORS coinciden con la línea base anterior a la reingeniería")
    void lasRespuestasCorsCoincidenConLaLineaBase() throws Exception {
        String observado = construirMatriz();

        if (Boolean.getBoolean("cors.regenerar")) {
            Path destino = Path.of("src", "test", "resources", "cors", "linea-base-cors.txt");
            Files.createDirectories(destino.getParent());
            Files.writeString(destino, observado, StandardCharsets.UTF_8);
        }

        assertEquals(leerLineaBase(), observado);
    }

    private String construirMatriz() throws Exception {
        StringBuilder sb = new StringBuilder();

        sb.append("# PREFLIGHT (OPTIONS con Access-Control-Request-Method)\n");
        for (String endpoint : ENDPOINTS) {
            for (String origen : ORIGENES) {
                for (String metodo : METODOS) {
                    MockHttpServletRequestBuilder peticion = options(endpoint)
                            .header(HttpHeaders.ORIGIN, origen)
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, metodo)
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type");
                    sb.append(linea("OPTIONS->" + metodo, endpoint, origen, ejecutar(peticion)));
                }
            }
        }

        sb.append("# PREFLIGHT con una cabecera no declarada\n");
        for (String origen : ORIGENES) {
            MockHttpServletRequestBuilder peticion = options("/api/salas")
                    .header(HttpHeaders.ORIGIN, origen)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "X-Cabecera-Propia");
            sb.append(linea("OPTIONS->GET(X-Cabecera-Propia)", "/api/salas", origen, ejecutar(peticion)));
        }

        sb.append("# PETICION GET con usuario autenticado\n");
        for (String endpoint : ENDPOINTS) {
            for (String origen : ORIGENES) {
                MockHttpServletRequestBuilder peticion = get(endpoint)
                        .header(HttpHeaders.ORIGIN, origen)
                        .with(user("prueba").roles("ADMIN"));
                sb.append(linea("GET autenticado", endpoint, origen, ejecutar(peticion)));
            }
        }

        sb.append("# PETICION GET sin autenticar\n");
        for (String endpoint : ENDPOINTS) {
            for (String origen : ORIGENES) {
                MockHttpServletRequestBuilder peticion = get(endpoint).header(HttpHeaders.ORIGIN, origen);
                sb.append(linea("GET anonimo", endpoint, origen, ejecutar(peticion)));
            }
        }

        return sb.toString();
    }

    private MockHttpServletResponse ejecutar(MockHttpServletRequestBuilder peticion) throws Exception {
        return mockMvc.perform(peticion).andReturn().getResponse();
    }

    private String linea(String caso, String endpoint, String origen, MockHttpServletResponse respuesta) {
        StringBuilder sb = new StringBuilder();
        sb.append(caso).append(" | ").append(endpoint).append(" | ").append(origen)
                .append(" | estado=").append(respuesta.getStatus());
        for (String cabecera : CABECERAS) {
            List<String> valores = respuesta.getHeaders(cabecera);
            if (!valores.isEmpty()) {
                sb.append(" | ").append(cabecera).append('=').append(String.join(",", valores));
            }
        }
        return sb.append('\n').toString();
    }

    private String leerLineaBase() throws Exception {
        try (InputStream is = getClass().getResourceAsStream(LINEA_BASE)) {
            assertNotNull(is, "Falta la línea base " + LINEA_BASE
                    + ". Generarla con -Dcors.regenerar=true sobre el código original.");
            // Git puede entregar el archivo con fin de linea CRLF (Windows) o LF;
            // se normaliza para que la comparacion no dependa del sistema operativo.
            return new String(is.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }
}
