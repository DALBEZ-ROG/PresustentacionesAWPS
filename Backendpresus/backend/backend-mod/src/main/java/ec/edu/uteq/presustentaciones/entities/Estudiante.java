package ec.edu.uteq.presustentaciones.entities;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties; // IMPORTANTE: Importar esto
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "estudiante")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
// Añadimos esto a nivel de clase para que Jackson ignore los proxies de Hibernate
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Estudiante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private Usuario usuario;

    /**
     * Carrera del estudiante, normalizada como referencia al catálogo
     * {@link Carrera}. Carga diferida: las consultas que serializan estudiantes
     * en lote la traen con {@code JOIN FETCH} para no incurrir en N+1.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "carrera_id", nullable = false)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private Carrera carreraRef;

    @Column(name = "semestre", length = 30)
    private String semestre;

    @Column(name = "expediente_codigo", unique = true, length = 60)
    private String expedienteCodigo;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }

    /**
     * Nombre de la carrera, derivado del catálogo. Es una propiedad de solo
     * lectura: la normalización no cambia el contrato hacia los consumidores,
     * que siguen recibiendo {@code carrera} como una cadena, igual que cuando
     * el dato era texto libre en la tabla.
     */
    @Transient
    @JsonProperty("carrera")
    public String getCarrera() {
        return carreraRef != null ? carreraRef.getNombre() : null;
    }
}