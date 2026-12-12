package com.example.asistencia.config;

import com.example.asistencia.datos.RepositorioAsistencia;
import com.example.asistencia.servicio.AsistenciaService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AsistenciaConfig {

    @Bean
    public RepositorioAsistencia repositorioAsistencia() {
        return RepositorioAsistencia.desdeClasspath();
    }

    @Bean
    public AsistenciaService asistenciaService(RepositorioAsistencia repositorio) {
        return new AsistenciaService(repositorio);
    }
}
