package com.example.asistencia.servicio;

import com.example.asistencia.datos.RepositorioAsistencia;
import com.example.asistencia.modelo.Empleado;
import com.example.asistencia.modelo.Marcacion;
import com.example.asistencia.modelo.Respuestas.MarcacionDto;
import com.example.asistencia.modelo.Respuestas.ResumenAsistencia;
import com.example.asistencia.modelo.Respuestas.TardanzaEmpleado;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AsistenciaServiceTest {

    // Semana del lunes 2026-11-02 al viernes 2026-11-06, horario 08:00-17:00
    private final AsistenciaService service = new AsistenciaService(new RepositorioAsistencia(
            List.of(
                    empleado("E1", "Ana", "Sistemas"),
                    empleado("E2", "Beto", "Contabilidad")),
            List.of(
                    marcacion("E1", "2026-11-02", "08:00", "17:00"), // puntual, 540 min
                    marcacion("E1", "2026-11-03", "08:20", "17:00"), // 20 min tarde, 520 min
                    marcacion("E1", "2026-11-04", "07:55", null),    // sin salida
                    // 2026-11-05: ausente
                    marcacion("E1", "2026-11-06", "08:04", "17:10"), // 4 min: dentro de la tolerancia, 546 min
                    marcacion("E2", "2026-11-02", "08:10", "17:00"),
                    marcacion("E2", "2026-11-03", "08:30", "17:00"),
                    marcacion("E2", "2026-11-04", "08:15", "17:00"))));

    @Test
    void resumenCuentaTardanzasAusenciasYHoras() {
        ResumenAsistencia r = service.resumen("e1", "2026-11-02", "2026-11-06", null);

        assertEquals("E1", r.legajo());
        assertEquals(4, r.diasConMarcacion());
        assertEquals(List.of("2026-11-05"), r.ausencias());
        assertEquals(1, r.llegadasTarde());
        assertEquals(20, r.minutosTardeTotal());
        assertEquals(List.of("2026-11-04"), r.diasSinSalida());
        assertEquals(540 + 520 + 546, r.minutosTrabajados());
        assertEquals("26h 46m", r.horasTrabajadas());
    }

    @Test
    void toleranciaCeroCuentaTambienLosCuatroMinutos() {
        ResumenAsistencia r = service.resumen("E1", "2026-11-02", "2026-11-06", 0);
        assertEquals(2, r.llegadasTarde());
        assertEquals(24, r.minutosTardeTotal());
    }

    @Test
    void marcacionSinSalidaDevuelveNulos() {
        List<MarcacionDto> lista = service.buscarMarcaciones("E1", "2026-11-04", "2026-11-04");
        assertEquals(1, lista.size());
        assertNull(lista.get(0).salida());
        assertNull(lista.get(0).minutosTrabajados());
    }

    @Test
    void rankingOrdenaDeMasAMenosTardanzas() {
        List<TardanzaEmpleado> ranking = service.rankingTardanzas("2026-11-02", "2026-11-06", null);
        assertEquals(List.of("E2", "E1"), ranking.stream().map(TardanzaEmpleado::legajo).toList());
        assertEquals(3, ranking.get(0).llegadasTarde());
    }

    @Test
    void rangoFueraDeLosDatosNoInventaAusencias() {
        // El rango se recorta al periodo con datos: el fin de semana siguiente no cuenta.
        ResumenAsistencia r = service.resumen("E1", "2026-11-02", "2026-11-30", null);
        assertEquals("2026-11-06", r.hasta());
        assertEquals(List.of("2026-11-05"), r.ausencias());
    }

    @Test
    void erroresExplicanComoCorregir() {
        var legajo = assertThrows(IllegalArgumentException.class,
                () -> service.resumen("X99", "2026-11-02", "2026-11-06", null));
        assertTrue(legajo.getMessage().contains("listar_empleados"));

        var fecha = assertThrows(IllegalArgumentException.class,
                () -> service.resumen("E1", "02/11/2026", "2026-11-06", null));
        assertTrue(fecha.getMessage().contains("AAAA-MM-DD"));

        var invertido = assertThrows(IllegalArgumentException.class,
                () -> service.resumen("E1", "2026-11-06", "2026-11-02", null));
        assertTrue(invertido.getMessage().contains("anterior"));

        var largo = assertThrows(IllegalArgumentException.class,
                () -> service.resumen("E1", "2026-01-01", "2026-12-31", null));
        assertTrue(largo.getMessage().contains("máximo"));

        var sinDatos = assertThrows(IllegalArgumentException.class,
                () -> service.resumen("E1", "2027-01-04", "2027-01-08", null));
        assertTrue(sinDatos.getMessage().contains("Solo hay marcaciones"));

        assertThrows(IllegalArgumentException.class,
                () -> service.resumen("E1", "2026-11-02", "2026-11-06", 120));
    }

    @Test
    void cargaLosCsvFicticiosDelClasspath() {
        AsistenciaService real = new AsistenciaService(RepositorioAsistencia.desdeClasspath());
        assertEquals(6, real.listarEmpleados(null).size());
        assertEquals(2, real.listarEmpleados("sistemas").size());
    }

    private static Empleado empleado(String legajo, String nombre, String area) {
        return new Empleado(legajo, nombre, area, LocalTime.of(8, 0), LocalTime.of(17, 0));
    }

    private static Marcacion marcacion(String legajo, String fecha, String entrada, String salida) {
        return new Marcacion(legajo, LocalDate.parse(fecha), LocalTime.parse(entrada),
                salida == null ? null : LocalTime.parse(salida));
    }
}
