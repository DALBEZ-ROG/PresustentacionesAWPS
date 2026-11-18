package ec.edu.uteq.presustentaciones.soap;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@XmlRootElement(name = "ConsultarEstadoSolicitudResponse")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = {
        "solicitudId", "solicitudEstado",
        "anteproyectoEstado", "anteproyectoSha256", "anteproyectoIntegridadVerificada",
        "cronogramaFecha", "cronogramaSala", "cronogramaEstado",
        "evaluacionNotaInstructor", "evaluacionNotaJurado",
        "actaGenerada", "actaFirmasCompletadas", "actaFirmasRequeridas", "actaCompleta",
        "timestamp"
})
public class ConsultarEstadoSolicitudResponse {

    @XmlElement(required = true)
    private Long solicitudId;

    @XmlElement(required = true)
    private String solicitudEstado;

    private String anteproyectoEstado;
    private String anteproyectoSha256;
    private Boolean anteproyectoIntegridadVerificada;

    private String cronogramaFecha;
    private String cronogramaSala;
    private String cronogramaEstado;

    private Double evaluacionNotaInstructor;
    private Double evaluacionNotaJurado;

    @XmlElement(required = true)
    private boolean actaGenerada;

    private Long actaFirmasCompletadas;
    private Integer actaFirmasRequeridas;
    private Boolean actaCompleta;

    @XmlElement(required = true)
    private long timestamp;
}
