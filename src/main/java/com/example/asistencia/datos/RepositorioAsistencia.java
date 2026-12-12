package com.example.asistencia.datos;

import com.example.asistencia.modelo.Empleado;
import com.example.asistencia.modelo.Marcacion;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Fuente de datos de solo lectura. Carga datos FICTICIOS desde dos CSV del classpath.
 * Más adelante se puede cambiar por una implementación con JDBC/JPA sin tocar las tools.
 */
public class RepositorioAsistencia {

    private final Map<String, Empleado> empleados = new LinkedHashMap<>();
    private final List<Marcacion> marcaciones;

    public RepositorioAsistencia(List<Empleado> empleados, List<Marcacion> marcaciones) {
        empleados.forEach(e -> this.empleados.put(e.legajo(), e));
        this.marcaciones = marcaciones.stream()
                .sorted(Comparator.comparing(Marcacion::fecha).thenComparing(Marcacion::legajo))
                .toList();
    }

    public static RepositorioAsistencia desdeClasspath() {
        List<Empleado> empleados = leerCsv("/empleados.csv").stream()
                .map(c -> new Empleado(c[0], c[1], c[2], LocalTime.parse(c[3]), LocalTime.parse(c[4])))
                .toList();
        List<Marcacion> marcaciones = leerCsv("/marcaciones.csv").stream()
                .map(c -> new Marcacion(c[0], LocalDate.parse(c[1]), LocalTime.parse(c[2]),
                        c[3].isBlank() ? null : LocalTime.parse(c[3])))
                .toList();
        return new RepositorioAsistencia(empleados, marcaciones);
    }

    public List<Empleado> empleados() {
        return List.copyOf(empleados.values());
    }

    public Optional<Empleado> empleado(String legajo) {
        return Optional.ofNullable(empleados.get(legajo));
    }

    public List<Marcacion> marcaciones(String legajo, LocalDate desde, LocalDate hasta) {
        return marcaciones.stream()
                .filter(m -> m.legajo().equals(legajo))
                .filter(m -> !m.fecha().isBefore(desde) && !m.fecha().isAfter(hasta))
                .toList();
    }

    /** Primera fecha con datos, o null si no hay marcaciones. */
    public LocalDate primeraFecha() {
        return marcaciones.isEmpty() ? null : marcaciones.get(0).fecha();
    }

    /** Última fecha con datos, o null si no hay marcaciones. */
    public LocalDate ultimaFecha() {
        return marcaciones.isEmpty() ? null : marcaciones.get(marcaciones.size() - 1).fecha();
    }

    private static List<String[]> leerCsv(String recurso) {
        InputStream in = RepositorioAsistencia.class.getResourceAsStream(recurso);
        if (in == null) {
            throw new IllegalStateException("No se encontró el recurso " + recurso);
        }
        List<String[]> filas = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            reader.readLine(); // encabezado
            String linea;
            while ((linea = reader.readLine()) != null) {
                if (!linea.isBlank()) {
                    filas.add(linea.split(",", -1));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return filas;
    }
}
