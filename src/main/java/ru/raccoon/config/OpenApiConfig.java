package ru.raccoon.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    public OpenAPI drillingTelemetryOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Drilling Telemetry API")
                        .description("Высоконагруженный сервис приема посекундной телеметрии с буровых (500+ скважин/сек) и расчета скорости проходки")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Drilling Dev Team")));
    }
}