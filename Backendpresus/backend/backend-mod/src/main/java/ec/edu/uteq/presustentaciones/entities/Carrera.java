package ec.edu.uteq.presustentaciones.entities;

import jakarta.persistence.*;
import lombok.*;

/**
 * Catálogo de carreras de la facultad. Sustituye al texto libre que antes
 * guardaba {@code estudiante.carrera}: el estudiante referencia ahora una fila
 * de este catálogo mediante clave foránea (ver {@link Estudiante#getCarreraRef()}).
 */
@Entity
@Table(name = "carrera")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Carrera {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "nombre", nullable = false, unique = true, length = 180)
    private String nombre;
}
