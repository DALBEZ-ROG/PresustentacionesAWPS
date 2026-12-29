package ec.edu.uteq.presustentaciones.services;

import ec.edu.uteq.presustentaciones.repositories.AnteproyectoRepository;
import ec.edu.uteq.presustentaciones.repositories.SolicitudRepository;
import ec.edu.uteq.presustentaciones.repositories.TutorRepository;
import ec.edu.uteq.presustentaciones.repositories.TutoriaFaseRepository;
import ec.edu.uteq.presustentaciones.repositories.TutoriaMensajeRepository;
import ec.edu.uteq.presustentaciones.repositories.UsuarioRepository;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.type.filter.RegexPatternTypeFilter;

import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;

import static org.mockito.Mockito.mock;

/**
 * Contexto de Spring mínimo para probar los servicios que guardan archivos.
 *
 * Los servicios se obtienen del contexto y no con {@code new}: así las pruebas
 * solo dependen de las propiedades de configuración y de los métodos públicos,
 * y se ejecutan sin cambios antes y después de la reingeniería aunque cambie el
 * constructor. Los repositorios y las notificaciones son dobles de prueba.
 */
final class ContextoServiciosArchivos implements AutoCloseable {

    private static final String PAQUETE = "ec.edu.uteq.presustentaciones.services";

    private final AnnotationConfigApplicationContext contexto = new AnnotationConfigApplicationContext();

    ContextoServiciosArchivos(Path dirAnteproyectos, Path dirTutorias) {
        contexto.getEnvironment().getPropertySources().addFirst(new MapPropertySource("prueba", Map.of(
                "app.upload.dir", dirAnteproyectos.toString(),
                "app.upload.dir.tutorias", dirTutorias.toString())));

        registrarDoble(AnteproyectoRepository.class);
        registrarDoble(SolicitudRepository.class);
        registrarDoble(TutorRepository.class);
        registrarDoble(TutoriaFaseRepository.class);
        registrarDoble(TutoriaMensajeRepository.class);
        registrarDoble(UsuarioRepository.class);
        registrarDoble(NotificacionService.class);

        ClassPathBeanDefinitionScanner escaner = new ClassPathBeanDefinitionScanner(contexto, false);
        escaner.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile(
                Pattern.quote(PAQUETE) + "\\.(AnteproyectoServiceImpl|TutoriaServiceImpl|Almacenamiento\\w*)")));
        escaner.scan(PAQUETE);
        contexto.refresh();
    }

    private <T> void registrarDoble(Class<T> tipo) {
        T doble = mock(tipo);
        contexto.registerBean(tipo, () -> doble);
    }

    <T> T obtener(Class<T> tipo) {
        return contexto.getBean(tipo);
    }

    @Override
    public void close() {
        contexto.close();
    }
}
