package ec.edu.uteq.presustentaciones.soap;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

@SoapFault(faultCode = FaultCode.CLIENT)
public class SolicitudNoEncontradaException extends RuntimeException {

    public SolicitudNoEncontradaException(Long solicitudId) {
        super("No existe la solicitud " + solicitudId);
    }
}
