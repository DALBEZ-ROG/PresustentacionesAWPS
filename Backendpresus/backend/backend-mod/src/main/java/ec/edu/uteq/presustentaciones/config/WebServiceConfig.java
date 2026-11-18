package ec.edu.uteq.presustentaciones.config;

import ec.edu.uteq.presustentaciones.soap.EstadoSolicitudEndpoint;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

@EnableWs
@Configuration
public class WebServiceConfig {

    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(ApplicationContext contexto) {
        MessageDispatcherServlet servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(contexto);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, "/ws/*");
    }

    @Bean(name = "estado")
    public DefaultWsdl11Definition estado(XsdSchema esquemaEstado) {
        DefaultWsdl11Definition wsdl = new DefaultWsdl11Definition();
        wsdl.setPortTypeName("EstadoSolicitudPort");
        wsdl.setLocationUri("/ws");
        wsdl.setTargetNamespace(EstadoSolicitudEndpoint.NAMESPACE);
        wsdl.setSchema(esquemaEstado);
        return wsdl;
    }

    @Bean
    public XsdSchema esquemaEstado() {
        return new SimpleXsdSchema(new ClassPathResource("ws/estado-solicitud.xsd"));
    }
}
