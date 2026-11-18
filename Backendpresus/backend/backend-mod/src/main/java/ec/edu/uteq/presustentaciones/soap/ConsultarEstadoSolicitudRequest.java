package ec.edu.uteq.presustentaciones.soap;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@XmlRootElement(name = "ConsultarEstadoSolicitudRequest")
@XmlAccessorType(XmlAccessType.FIELD)
public class ConsultarEstadoSolicitudRequest {

    @XmlElement(required = true)
    private Long solicitudId;
}
