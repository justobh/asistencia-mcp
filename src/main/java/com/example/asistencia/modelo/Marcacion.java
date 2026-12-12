package com.example.asistencia.modelo;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Marcación de un día. {@code salida} es null cuando el empleado no marcó la salida.
 */
public record Marcacion(
        String legajo,
        LocalDate fecha,
        LocalTime entrada,
        LocalTime salida) {
}
