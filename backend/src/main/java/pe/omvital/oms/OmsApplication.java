package pe.omvital.oms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

/**
 * OMS — OmVital Management System.
 * Monolito Modular (ADR-0001) con cuatro módulos bajo Clean Architecture:
 * personal, clinico, pagos y reportes, comunicados in-process (ADR-0004).
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
@ConfigurationPropertiesScan
public class OmsApplication {
    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Lima"));
        SpringApplication.run(OmsApplication.class, args);
    }
}
