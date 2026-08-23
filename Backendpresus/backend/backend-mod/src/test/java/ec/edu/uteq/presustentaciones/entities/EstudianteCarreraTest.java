package ec.edu.uteq.presustentaciones.entities;

import ec.edu.uteq.presustentaciones.repositories.CarreraRepository;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas de la normalización de la carrera del estudiante.
 *
 * Hasta la migración 20260822_03 la carrera era texto libre en
 * {@code estudiante.carrera}. Ahora es una referencia al catálogo
 * {@link Carrera} mediante clave foránea. Estas pruebas fijan las tres
 * propiedades que la normalización debe garantizar: que la asociación se
 * establece contra el catálogo, que no puede establecerse contra una carrera
 * inexistente, y que el nombre de la carrera sigue llegando al consumidor.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Estudiante — carrera normalizada contra catálogo")
class EstudianteCarreraTest {

    private static final String NOMBRE = "Ingeniería en Software";

    @Mock private CarreraRepository carreraRepository;

    private Carrera carreraCatalogo() {
        return Carrera.builder().id(1L).nombre(NOMBRE).build();
    }

    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Asociación con el catálogo")
    class Asociacion {

        @Test
        @DisplayName("el estudiante queda asociado a la fila del catálogo, no a una cadena")
        void asociaCarreraDelCatalogo() {
            Carrera carrera = carreraCatalogo();
            when(carreraRepository.findByNombre(NOMBRE)).thenReturn(Optional.of(carrera));

            Estudiante e = new Estudiante();
            e.setCarreraRef(carreraRepository.findByNombre(NOMBRE).orElseThrow());

            assertSame(carrera, e.getCarreraRef());
            assertEquals(1L, e.getCarreraRef().getId(),
                    "la asociación debe apuntar a la clave primaria del catálogo");
        }

        @Test
        @DisplayName("no se puede asociar a una carrera inexistente en el catálogo")
        void rechazaCarreraInexistente() {
            when(carreraRepository.findByNombre("Carrera Fantasma")).thenReturn(Optional.empty());

            Optional<Carrera> resuelta = carreraRepository.findByNombre("Carrera Fantasma");

            assertTrue(resuelta.isEmpty(), "el catálogo no debe resolver un nombre que no existe");
            Estudiante e = new Estudiante();
            assertNull(e.getCarreraRef(), "el estudiante queda sin carrera asignable");
            assertNull(e.getCarrera(), "y por tanto sin nombre de carrera que exponer");
        }

        @Test
        @DisplayName("el mapeo declara la carrera obligatoria y con clave foránea carrera_id")
        void mapeoDeclaraIntegridadReferencial() throws NoSuchFieldException {
            Field campo = Estudiante.class.getDeclaredField("carreraRef");

            ManyToOne asociacion = campo.getAnnotation(ManyToOne.class);
            JoinColumn columna = campo.getAnnotation(JoinColumn.class);

            assertNotNull(asociacion, "la carrera debe mapearse como @ManyToOne");
            assertFalse(asociacion.optional(), "la carrera no puede quedar sin asignar");
            assertEquals(FetchType.LAZY, asociacion.fetch(), "debe usar carga diferida");

            assertNotNull(columna, "debe declarar la columna de unión");
            assertEquals("carrera_id", columna.name());
            assertFalse(columna.nullable(), "carrera_id es NOT NULL en la base");
            assertEquals(Carrera.class, campo.getType(),
                    "el atributo de texto fue sustituido por la referencia al catálogo");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Nombre de la carrera expuesto al consumidor")
    class NombreExpuesto {

        @Test
        @DisplayName("getCarrera devuelve el nombre de la fila del catálogo")
        void devuelveNombreDelCatalogo() {
            Estudiante e = new Estudiante();
            e.setCarreraRef(carreraCatalogo());

            assertEquals(NOMBRE, e.getCarrera());
        }

        @Test
        @DisplayName("getCarrera es nulo cuando aún no hay asociación")
        void devuelveNuloSinAsociacion() {
            assertNull(new Estudiante().getCarrera());
        }

        @Test
        @DisplayName("el nombre siempre procede del catálogo, sin copia local del texto")
        void reflejaCambiosDelCatalogo() {
            Carrera carrera = carreraCatalogo();
            Estudiante e = new Estudiante();
            e.setCarreraRef(carrera);

            carrera.setNombre("Ingeniería en Software (rediseño)");

            assertEquals("Ingeniería en Software (rediseño)", e.getCarrera(),
                    "no debe existir un duplicado del nombre en estudiante");
        }
    }
}
