package com.example.asistencia.servicio;

import com.example.asistencia.datos.RepositorioAsistencia;
import com.example.asistencia.modelo.Empleado;
import com.example.asistencia.modelo.Marcacion;
import com.example.asistencia.modelo.Respuestas.EmpleadoDto;
import com.example.asistencia.modelo.Respuestas.MarcacionDto;
import com.example.asistencia.modelo.Respuestas.ResumenAsistencia;
import com.example.asistencia.modelo.Respuestas.TardanzaEmpleado;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lógica de negocio en Java puro (sin Spring ni MCP), para poder probarla con tests simples.
 *
 * Los mensajes de error están escritos pensando en que los lee el MODELO: dicen qué estuvo mal
 * y cómo corregirlo, para que el agente pueda reintentar solo.
 */
public class AsistenciaService {

    public static final int MAX_DIAS_RANGO = 92;
    public static final int TOLERANCIA_POR_DEFECTO = 5;
    public static final int TOLERANCIA_MAXIMA = 60;

    private final RepositorioAsistencia repo;

    public AsistenciaService(RepositorioAsistencia repo) {
        this.repo = repo;
    }

    public List<EmpleadoDto> listarEmpleados(String area) {
        String filtro = area == null ? "" : area.trim().toLowerCase(Locale.ROOT);
        return repo.empleados().stream()
                .filter(e -> filtro.isEmpty() || e.area().toLowerCase(Locale.ROOT).contains(filtro))
                .map(e -> new EmpleadoDto(e.legajo(), e.nombre(), e.area(),
                        e.horarioEntrada() + "-" + e.horarioSalida()))
                .toList();
    }

    public List<MarcacionDto> buscarMarcaciones(String legajo, String desde, String hasta) {
        Empleado empleado = empleadoExistente(legajo);
        Rango rango = rangoValido(desde, hasta);
        return repo.marcaciones(empleado.legajo(), rango.desde(), rango.hasta()).stream()
                .map(m -> new MarcacionDto(
                        m.fecha().toString(),
                        m.entrada().toString(),
                        m.salida() == null ? null : m.salida().toString(),
                        minutosTarde(empleado, m),
                        m.salida() == null ? null : minutosTrabajados(m)))
                .toList();
    }

    public ResumenAsistencia resumen(String legajo, String desde, String hasta, Integer tolerancia) {
        Empleado empleado = empleadoExistente(legajo);
        Rango rango = rangoValido(desde, hasta);
        int tol = toleranciaValida(tolerancia);
        List<Marcacion> marcaciones = repo.marcaciones(empleado.legajo(), rango.desde(), rango.hasta());

        Set<LocalDate> diasConMarcacion = marcaciones.stream()
                .map(Marcacion::fecha)
                .collect(Collectors.toSet());
        List<String> ausencias = diasHabiles(rango).stream()
                .filter(d -> !diasConMarcacion.contains(d))
                .map(LocalDate::toString)
                .toList();

        int llegadasTarde = 0;
        int minutosTardeTotal = 0;
        int minutosTrabajados = 0;
        List<String> diasSinSalida = new ArrayList<>();
        for (Marcacion m : marcaciones) {
            int tarde = minutosTarde(empleado, m);
            if (tarde > tol) {
                llegadasTarde++;
                minutosTardeTotal += tarde;
            }
            if (m.salida() == null) {
                diasSinSalida.add(m.fecha().toString());
            } else {
                minutosTrabajados += minutosTrabajados(m);
            }
        }

        return new ResumenAsistencia(
                empleado.legajo(), empleado.nombre(),
                rango.desde().toString(), rango.hasta().toString(), tol,
                marcaciones.size(), ausencias,
                llegadasTarde, minutosTardeTotal,
                diasSinSalida,
                minutosTrabajados, formatearHoras(minutosTrabajados));
    }

    public List<TardanzaEmpleado> rankingTardanzas(String desde, String hasta, Integer tolerancia) {
        Rango rango = rangoValido(desde, hasta);
        int tol = toleranciaValida(tolerancia);
        List<TardanzaEmpleado> ranking = new ArrayList<>();
        for (Empleado e : repo.empleados()) {
            int veces = 0;
            int minutos = 0;
            for (Marcacion m : repo.marcaciones(e.legajo(), rango.desde(), rango.hasta())) {
                int tarde = minutosTarde(e, m);
                if (tarde > tol) {
                    veces++;
                    minutos += tarde;
                }
            }
            if (veces > 0) {
                ranking.add(new TardanzaEmpleado(e.legajo(), e.nombre(), e.area(), veces, minutos));
            }
        }
        ranking.sort(Comparator.comparingInt(TardanzaEmpleado::llegadasTarde).reversed()
                .thenComparing(Comparator.comparingInt(TardanzaEmpleado::minutosTardeTotal).reversed()));
        return ranking;
    }

    // ---------------------------------------------------------------- validaciones

    private Empleado empleadoExistente(String legajo) {
        if (legajo == null || legajo.isBlank()) {
            throw new IllegalArgumentException(
                    "Falta el legajo. Usa la tool listar_empleados para obtener los legajos válidos.");
        }
        String normalizado = legajo.trim().toUpperCase(Locale.ROOT);
        return repo.empleado(normalizado).orElseThrow(() -> new IllegalArgumentException(
                "No existe un empleado con legajo '" + legajo
                        + "'. Usa la tool listar_empleados para obtener los legajos válidos."));
    }

    private Rango rangoValido(String desdeTexto, String hastaTexto) {
        LocalDate desde = parsearFecha(desdeTexto, "desde");
        LocalDate hasta = parsearFecha(hastaTexto, "hasta");
        if (hasta.isBefore(desde)) {
            throw new IllegalArgumentException("La fecha 'hasta' (" + hasta
                    + ") es anterior a 'desde' (" + desde + "). Invierte las fechas.");
        }
        long dias = ChronoUnit.DAYS.between(desde, hasta) + 1;
        if (dias > MAX_DIAS_RANGO) {
            throw new IllegalArgumentException("El rango pedido es de " + dias
                    + " días y el máximo permitido es " + MAX_DIAS_RANGO + ". Divide la consulta en rangos más cortos.");
        }
        LocalDate primera = repo.primeraFecha();
        LocalDate ultima = repo.ultimaFecha();
        if (primera == null || hasta.isBefore(primera) || desde.isAfter(ultima)) {
            throw new IllegalArgumentException("No hay datos entre " + desde + " y " + hasta
                    + ". Solo hay marcaciones del " + primera + " al " + ultima + ".");
        }
        // Se recorta al periodo con datos para no contar como ausencias días que no están cargados.
        LocalDate desdeEfectivo = desde.isBefore(primera) ? primera : desde;
        LocalDate hastaEfectivo = hasta.isAfter(ultima) ? ultima : hasta;
        return new Rango(desdeEfectivo, hastaEfectivo);
    }

    private static LocalDate parsearFecha(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("Falta la fecha '" + campo + "'. Usa el formato AAAA-MM-DD, por ejemplo 2026-11-03.");
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Fecha '" + campo + "' inválida: '" + texto
                    + "'. Usa el formato AAAA-MM-DD, por ejemplo 2026-11-03.");
        }
    }

    private static int toleranciaValida(Integer tolerancia) {
        if (tolerancia == null) {
            return TOLERANCIA_POR_DEFECTO;
        }
        if (tolerancia < 0 || tolerancia > TOLERANCIA_MAXIMA) {
            throw new IllegalArgumentException("La tolerancia debe estar entre 0 y " + TOLERANCIA_MAXIMA
                    + " minutos. Recibí " + tolerancia + ".");
        }
        return tolerancia;
    }

    // ---------------------------------------------------------------- cálculos

    private static int minutosTarde(Empleado e, Marcacion m) {
        long minutos = Duration.between(e.horarioEntrada(), m.entrada()).toMinutes();
        return (int) Math.max(0, minutos);
    }

    private static int minutosTrabajados(Marcacion m) {
        return (int) Duration.between(m.entrada(), m.salida()).toMinutes();
    }

    private static List<LocalDate> diasHabiles(Rango rango) {
        List<LocalDate> dias = new ArrayList<>();
        for (LocalDate d = rango.desde(); !d.isAfter(rango.hasta()); d = d.plusDays(1)) {
            if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
                dias.add(d);
            }
        }
        return dias;
    }

    private static String formatearHoras(int minutos) {
        return (minutos / 60) + "h " + String.format("%02d", minutos % 60) + "m";
    }

    private record Rango(LocalDate desde, LocalDate hasta) {
    }
}
