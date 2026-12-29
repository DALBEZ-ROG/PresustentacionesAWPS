package ec.edu.uteq.presustentaciones.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** RE-04 · Pruebas unitarias de AlmacenamientoPdf, sin servicios ni repositorios. */
@DisplayName("RE-04 · AlmacenamientoPdf")
class AlmacenamientoPdfTest {

    /** SHA-256 de "abc", valor de ejemplo publicado por el NIST. */
    private static final String SHA256_ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @TempDir Path raiz;

    private Path dirAnteproyectos;
    private Path dirTutorias;
    private AlmacenamientoPdf almacenamiento;

    @BeforeEach
    void preparar() {
        dirAnteproyectos = raiz.resolve("anteproyectos");
        dirTutorias = raiz.resolve("tutorias");
        almacenamiento = new AlmacenamientoPdf(dirAnteproyectos.toString(), dirTutorias.toString());
    }

    private static MockMultipartFile archivo(String contenido) {
        return new MockMultipartFile("archivo", contenido.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Las rutas conservan la estructura de carpetas existente")
    void rutas() {
        assertEquals(dirAnteproyectos.resolve("a.pdf"), almacenamiento.rutaAnteproyecto("a.pdf"));
        assertEquals(dirTutorias.resolve("5").resolve("fase_2").resolve("b.pdf"),
                almacenamiento.rutaPdfFase(5L, 2, "b.pdf"));
    }

    @Test
    @DisplayName("Guardar un anteproyecto devuelve el mismo hash que calcular el del archivo en disco")
    void guardaAnteproyecto() throws IOException {
        String hash = almacenamiento.guardarAnteproyecto(archivo("abc"), "a.pdf");

        assertEquals(SHA256_ABC, hash);
        assertEquals("abc", Files.readString(dirAnteproyectos.resolve("a.pdf")));
        assertEquals(SHA256_ABC, almacenamiento.calcularSha256(dirAnteproyectos.resolve("a.pdf")));
    }

    @Test
    @DisplayName("Guardar el PDF de una fase reemplaza el anterior")
    void guardaPdfFase() {
        almacenamiento.guardarPdfFase(archivo("uno"), 5L, 1, "uno.pdf", null);
        String hash = almacenamiento.guardarPdfFase(archivo("abc"), 5L, 1, "dos.pdf", "uno.pdf");

        assertEquals(SHA256_ABC, hash);
        assertFalse(Files.exists(almacenamiento.rutaPdfFase(5L, 1, "uno.pdf")));
        assertTrue(Files.exists(almacenamiento.rutaPdfFase(5L, 1, "dos.pdf")));
    }

    @Test
    @DisplayName("Copiar una fase a anteproyectos crea la carpeta y conserva el original")
    void copiaFase() throws IOException {
        almacenamiento.guardarPdfFase(archivo("abc"), 5L, 3, "final.pdf", null);

        almacenamiento.copiarFaseAAnteproyectos(5L, 3, "final.pdf");

        assertEquals("abc", Files.readString(dirAnteproyectos.resolve("final.pdf")));
        assertTrue(Files.exists(almacenamiento.rutaPdfFase(5L, 3, "final.pdf")));
    }

    @Test
    @DisplayName("Los errores de disco conservan los mensajes originales")
    void errores() {
        RuntimeException hash = assertThrows(RuntimeException.class,
                () -> almacenamiento.calcularSha256(raiz.resolve("no-existe.pdf")));
        assertEquals("Error al calcular SHA-256 del archivo", hash.getMessage());

        RuntimeException copia = assertThrows(RuntimeException.class,
                () -> almacenamiento.copiarFaseAAnteproyectos(5L, 3, "no-existe.pdf"));
        assertEquals("No se pudo copiar el PDF de la Fase 3 al directorio de anteproyectos", copia.getMessage());
    }
}
