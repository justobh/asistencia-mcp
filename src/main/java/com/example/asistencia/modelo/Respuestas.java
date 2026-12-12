package com.example.asistencia.modelo;

import java.util.List;

/**
 * Lo que devuelven las tools al agente. Solo usa String y números (nada de
 * LocalDate/LocalTime) para que el JSON sea simple y predecible para el modelo.
 */
public final class Respuestas {

    private Respuestas() {
    }

    public record EmpleadoDto(
            String legajo,
            String nombre,
            String area,
            String horario) {
    }

    public record MarcacionDto(
            String fecha,
            String entrada,
            String salida,              // null si no marcó salida
            int minutosTarde,           // respecto al horario, sin tolerancia
            Integer minutosTrabajados)  // null si no marcó salida
    {
    }

    public record ResumenAsistencia(
            String legajo,
            String nombre,
            String desde,
            String hasta,
            int toleranciaMinutos,
            int diasConMarcacion,
            List<String> ausencias,         // días hábiles sin ninguna marcación
            int llegadasTarde,
            int minutosTardeTotal,
            List<String> diasSinSalida,
            int minutosTrabajados,
            String horasTrabajadas) {
    }

    public record TardanzaEmpleado(
            String legajo,
            String nombre,
            String area,
            int llegadasTarde,
            int minutosTardeTotal) {
    }
}
