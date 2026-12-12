package com.example.asistencia.modelo;

import java.time.LocalTime;

/** Empleado con su horario esperado de entrada y salida. */
public record Empleado(
        String legajo,
        String nombre,
        String area,
        LocalTime horarioEntrada,
        LocalTime horarioSalida) {
}
