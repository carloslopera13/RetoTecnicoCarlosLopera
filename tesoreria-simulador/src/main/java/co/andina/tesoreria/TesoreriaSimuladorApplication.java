package co.andina.tesoreria;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TesoreriaSimuladorApplication {

    public static void main(String[] args) {
        SpringApplication.run(TesoreriaSimuladorApplication.class, args);
    }
}
