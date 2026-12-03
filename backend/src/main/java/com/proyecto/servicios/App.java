package com.proyecto.servicios;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.info.BuildProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@SpringBootApplication
@EnableScheduling
@EnableFeignClients
@Slf4j
@RequiredArgsConstructor
public class App implements CommandLineRunner {

    private final ObjectProvider<BuildProperties> buildPropertiesProvider;

    public static void main(String[] args) {
        SpringApplication.run(App.class, args);
    }

    @Override
    public void run(String... args) {
        buildPropertiesProvider.ifAvailable(App::mostrarInfoCompilacion);
    }

    private static void mostrarInfoCompilacion(BuildProperties buildProperties) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                .withZone(ZoneId.of("America/Mexico_City"));
        String fecha = formatter.format(buildProperties.getTime());
        log.info("""
                =============================================
                Aplicación: {}
                Versión: {}
                Compilado: {}
                Artefacto: {}
                Grupo: {}
                Propietario: Gerardo Manzano
                =============================================""",
                buildProperties.getName(),
                buildProperties.getVersion(),
                fecha,
                buildProperties.getArtifact(),
                buildProperties.getGroup());
    }
}
