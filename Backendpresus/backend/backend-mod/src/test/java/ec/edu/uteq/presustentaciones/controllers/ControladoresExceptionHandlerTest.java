package ec.edu.uteq.presustentaciones.controllers;

import ec.edu.uteq.presustentaciones.services.ActaService;
import ec.edu.uteq.presustentaciones.services.JuradoService;
import ec.edu.uteq.presustentaciones.services.SolicitudService;
import ec.edu.uteq.presustentaciones.services.TutoriaService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ControladoresExceptionHandlerTest {

    @Test
    void tutoriaMantieneJsonDeErrorYRespuestaCorrecta() throws Exception {
        TutoriaService service = mock(TutoriaService.class);
        when(service.obtenerTutoriasDocente(8L)).thenThrow(new RuntimeException("fallo tutoria"));
        when(service.obtenerTutoriasDocente(9L)).thenReturn(java.util.List.of());
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new TutoriaController(service)).build();

        mvc.perform(get("/api/tutorias/docente/8"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"error\":\"fallo tutoria\"}", true));
        mvc.perform(get("/api/tutorias/docente/9"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", true));
    }

    @Test
    void solicitudConservaErrorFallbackYRespuestaCorrecta() throws Exception {
        SolicitudService service = mock(SolicitudService.class);
        when(service.crearSolicitudPorUsuario(eq(8L), any()))
                .thenThrow(new RuntimeException("solicitud duplicada"));
        when(service.listarPorUsuario(8L)).thenThrow(new RuntimeException("error listado"));
        when(service.listarPorUsuario(9L)).thenReturn(java.util.List.of());
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new SolicitudController(service)).build();

        mvc.perform(post("/api/solicitudes/crear-por-usuario/8").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"error\":\"solicitud duplicada\"}", true));
        mvc.perform(get("/api/solicitudes/usuario/8"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", true));
        mvc.perform(get("/api/solicitudes/usuario/9"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", true));
    }

    @Test
    void actaConservaErrorYRespuestaCorrecta() throws Exception {
        ActaService service = mock(ActaService.class);
        when(service.generarActa(4L)).thenThrow(new RuntimeException("sin evaluacion"));
        when(service.listarActas()).thenReturn(java.util.List.of());
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ActaController(service)).build();

        mvc.perform(post("/api/actas/generar/4"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"error\":\"sin evaluacion\"}", true));
        mvc.perform(get("/api/actas"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", true));
    }

    @Test
    void juradoConservaErrorYRespuestaCorrecta() throws Exception {
        JuradoService service = mock(JuradoService.class);
        when(service.asignarJurado(4L, 5L, "PRESIDENTE"))
                .thenThrow(new RuntimeException("docente no disponible"));
        when(service.listarPorSolicitud(6L)).thenReturn(java.util.List.of());
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new JuradoController(service)).build();

        mvc.perform(post("/api/jurados/asignar")
                        .param("solicitudId", "4")
                        .param("docenteId", "5")
                        .param("rol", "PRESIDENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"error\":\"docente no disponible\"}", true));
        mvc.perform(get("/api/jurados/solicitud/6"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", true));
    }

    @Test
    void endpointQueNoTeniaCatchConservaClaveMensaje() throws Exception {
        JuradoService service = mock(JuradoService.class);
        when(service.listarPorSolicitud(4L)).thenThrow(new RuntimeException("error no interceptado antes"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new JuradoController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();

        mvc.perform(get("/api/jurados/solicitud/4"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"mensaje\":\"error no interceptado antes\"}", true));
    }
}
