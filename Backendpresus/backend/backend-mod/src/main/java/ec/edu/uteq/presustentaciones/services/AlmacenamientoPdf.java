package ec.edu.uteq.presustentaciones.services;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Guarda los PDF de anteproyectos y tutorías en disco y calcula su SHA-256.
 *
 * Es la única clase de servicios de anteproyecto y tutoría que conoce las
 * carpetas de carga, la estructura de rutas y el algoritmo de hash.
 */
@Component
@Slf4j
public class AlmacenamientoPdf {

    private static final String ALGORITMO_HASH = "SHA-256";

    private final String dirAnteproyectos;
    private final String dirTutorias;

    public AlmacenamientoPdf(@Value("${app.upload.dir:uploads/anteproyectos}") String dirAnteproyectos,
                             @Value("${app.upload.dir.tutorias:uploads/tutorias}") String dirTutorias) {
        this.dirAnteproyectos = dirAnteproyectos;
        this.dirTutorias = dirTutorias;
    }

    /** Guarda el PDF de un anteproyecto y devuelve su SHA-256 en hexadecimal. */
    public String guardarAnteproyecto(MultipartFile archivo, String nombreArchivo) {
        crearDirectorio(Paths.get(dirAnteproyectos));
        return guardarConHash(archivo, rutaAnteproyecto(nombreArchivo));
    }

    /**
     * Guarda el PDF de una fase de tutoría, elimina el que reemplaza (si lo hay)
     * y devuelve el SHA-256 del nuevo en hexadecimal.
     */
    public String guardarPdfFase(MultipartFile archivo, Long tutorId, int numeroFase,
                                 String nombreArchivo, String nombreAnterior) {
        crearDirectorio(directorioFase(tutorId, numeroFase));
        if (nombreAnterior != null) {
            eliminarAnterior(rutaPdfFase(tutorId, numeroFase, nombreAnterior));
        }
        return guardarConHash(archivo, rutaPdfFase(tutorId, numeroFase, nombreArchivo));
    }

    /** Copia el PDF de una fase de tutoría a la carpeta de anteproyectos con el mismo nombre. */
    public void copiarFaseAAnteproyectos(Long tutorId, int numeroFase, String nombreArchivo) {
        Path origen = rutaPdfFase(tutorId, numeroFase, nombreArchivo);
        Path destino = rutaAnteproyecto(nombreArchivo);
        try {
            Files.createDirectories(Paths.get(dirAnteproyectos));
            Files.copy(origen, destino, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("No se pudo copiar el PDF de la Fase " + numeroFase
                    + " al directorio de anteproyectos", e);
        }
    }

    public Path rutaAnteproyecto(String nombreArchivo) {
        return Paths.get(dirAnteproyectos).resolve(nombreArchivo);
    }

    public Path rutaPdfFase(Long tutorId, int numeroFase, String nombreArchivo) {
        return directorioFase(tutorId, numeroFase).resolve(nombreArchivo);
    }

    /** Calcula el SHA-256 en hexadecimal de un archivo que ya está en disco. */
    public String calcularSha256(Path archivo) {
        try {
            return HexFormat.of().formatHex(nuevoDigest().digest(Files.readAllBytes(archivo)));
        } catch (NoSuchAlgorithmException | IOException e) {
            throw errorDeHash(e);
        }
    }

    private Path directorioFase(Long tutorId, int numeroFase) {
        return Paths.get(dirTutorias, tutorId.toString(), "fase_" + numeroFase);
    }

    private void crearDirectorio(Path directorio) {
        try {
            Files.createDirectories(directorio);
        } catch (IOException e) {
            throw new RuntimeException("No se pudo crear el directorio de uploads", e);
        }
    }

    private void eliminarAnterior(Path archivo) {
        try {
            Files.deleteIfExists(archivo);
        } catch (IOException e) {
            log.warn("No se pudo eliminar el archivo anterior: {}", e.getMessage());
        }
    }

    private String guardarConHash(MultipartFile archivo, Path destino) {
        try {
            MessageDigest digest = nuevoDigest();
            try (InputStream is = archivo.getInputStream();
                 DigestInputStream dis = new DigestInputStream(is, digest)) {
                Files.copy(dis, destino, StandardCopyOption.REPLACE_EXISTING);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException | IOException e) {
            throw errorDeHash(e);
        }
    }

    private static MessageDigest nuevoDigest() throws NoSuchAlgorithmException {
        return MessageDigest.getInstance(ALGORITMO_HASH);
    }

    private static RuntimeException errorDeHash(Exception causa) {
        return new RuntimeException("Error al calcular SHA-256 del archivo", causa);
    }
}
