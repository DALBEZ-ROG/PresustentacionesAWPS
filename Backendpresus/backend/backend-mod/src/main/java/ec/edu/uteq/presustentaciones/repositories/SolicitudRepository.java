package ec.edu.uteq.presustentaciones.repositories;

import ec.edu.uteq.presustentaciones.entities.Solicitud;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {

    /** Carga solicitudes con estudiante+usuario+carrera en un solo query — evita LazyInitializationException y N+1 */
    @Query("SELECT s FROM Solicitud s JOIN FETCH s.estudiante e JOIN FETCH e.usuario u JOIN FETCH e.carreraRef LEFT JOIN FETCH s.periodoAcademico ORDER BY s.fechaRegistro DESC")
    List<Solicitud> findAllWithEstudiante();

    @Query("SELECT s FROM Solicitud s JOIN FETCH s.estudiante e JOIN FETCH e.usuario u JOIN FETCH e.carreraRef LEFT JOIN FETCH s.periodoAcademico WHERE e.id = :estudianteId ORDER BY s.fechaRegistro DESC")
    List<Solicitud> findByEstudianteId(@Param("estudianteId") Long estudianteId);

    @Query("SELECT s FROM Solicitud s JOIN FETCH s.estudiante e JOIN FETCH e.usuario u JOIN FETCH e.carreraRef LEFT JOIN FETCH s.periodoAcademico WHERE u.id = :usuarioId ORDER BY s.fechaRegistro DESC")
    List<Solicitud> findByUsuarioId(@Param("usuarioId") Long usuarioId);

    @Query("SELECT s FROM Solicitud s JOIN FETCH s.estudiante e JOIN FETCH e.usuario u JOIN FETCH e.carreraRef LEFT JOIN FETCH s.periodoAcademico WHERE s.id = :id")
    Optional<Solicitud> findByIdWithEstudiante(@Param("id") Long id);

    /**
     * RF-01: solicitudes de un estudiante dentro de un período académico concreto.
     * Sustenta la regla de unicidad por estudiante y período.
     */
    @Query("SELECT s FROM Solicitud s JOIN FETCH s.periodoAcademico p "
         + "WHERE s.estudiante.id = :estudianteId AND p.id = :periodoId "
         + "ORDER BY s.fechaRegistro DESC")
    List<Solicitud> findByEstudianteIdAndPeriodoId(@Param("estudianteId") Long estudianteId,
                                                   @Param("periodoId") Long periodoId);

    long countByEstado(ec.edu.uteq.presustentaciones.enums.EstadoSolicitud estado);
}
