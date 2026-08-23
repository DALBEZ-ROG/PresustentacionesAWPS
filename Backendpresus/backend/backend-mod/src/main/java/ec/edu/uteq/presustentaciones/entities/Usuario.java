package ec.edu.uteq.presustentaciones.entities;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "usuarios")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String apellido;

    @Column(unique = true, nullable = false)
    private String email;

    /**
     * RNF Seguridad › Confidencialidad: el hash nunca debe salir en una respuesta JSON.
     * WRITE_ONLY permite seguir recibiéndolo en el alta de usuario (POST /api/auth/register)
     * pero lo excluye de toda serialización.
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String rol; // ESTUDIANTE, DOCENTE, ADMIN

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    @Column
    private String telefono;

    /** Correo donde llegan las notificaciones del sistema (puede ser distinto al de login) */
    @Column(name = "email_notificaciones")
    private String emailNotificaciones;
}