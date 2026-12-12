package com.example.asistencia.mcp;

import com.example.asistencia.modelo.Respuestas.EmpleadoDto;
import com.example.asistencia.modelo.Respuestas.MarcacionDto;
import com.example.asistencia.modelo.Respuestas.ResumenAsistencia;
import com.example.asistencia.modelo.Respuestas.TardanzaEmpleado;
import com.example.asistencia.servicio.AsistenciaService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Las tools que ve el agente. Esta clase es una capa delgada: solo describe cada tool
 * (nombre, descripción, parámetros) y delega en {@link AsistenciaService}.
 *
 * La descripción es lo que el modelo lee para decidir CUÁNDO y CÓMO usar la tool,
 * así que es tan importante como el código.
 *
 * Todas son de solo lectura: el agente no puede modificar nada (readOnlyHint = true).
 */
@Component
public class AsistenciaTools {

    private final AsistenciaService service;

    public AsistenciaTools(AsistenciaService service) {
        this.service = service;
    }

    @McpTool(name = "listar_empleados",
            description = "Lista los empleados con su legajo, nombre, área y horario. "
                    + "Úsala primero cuando no conozcas el legajo de alguien o para ver quién trabaja en un área.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<EmpleadoDto> listarEmpleados(
            @McpToolParam(description = "Texto para filtrar por área, por ejemplo 'Sistemas'. Omítelo para listar a todos.",
                    required = false) String area) {
        return service.listarEmpleados(area);
    }

    @McpTool(name = "buscar_marcaciones",
            description = "Devuelve las marcaciones diarias (entrada, salida, minutos de retraso y minutos trabajados) "
                    + "de UN empleado en un rango de fechas. Úsala para ver el detalle día por día. "
                    + "Para totales usa resumen_asistencia.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<MarcacionDto> buscarMarcaciones(
            @McpToolParam(description = "Legajo del empleado, por ejemplo E004.") String legajo,
            @McpToolParam(description = "Fecha inicial, formato AAAA-MM-DD.") String desde,
            @McpToolParam(description = "Fecha final (inclusive), formato AAAA-MM-DD.") String hasta) {
        return service.buscarMarcaciones(legajo, desde, hasta);
    }

    @McpTool(name = "resumen_asistencia",
            description = "Resume la asistencia de UN empleado en un rango: días con marcación, ausencias "
                    + "(días hábiles sin marcar), llegadas tarde, minutos de retraso, días sin marcación de salida "
                    + "y horas trabajadas. Una llegada cuenta como tarde si supera la tolerancia.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public ResumenAsistencia resumenAsistencia(
            @McpToolParam(description = "Legajo del empleado, por ejemplo E004.") String legajo,
            @McpToolParam(description = "Fecha inicial, formato AAAA-MM-DD.") String desde,
            @McpToolParam(description = "Fecha final (inclusive), formato AAAA-MM-DD.") String hasta,
            @McpToolParam(description = "Minutos de tolerancia antes de considerar una llegada tarde (0 a 60). Por defecto 5.",
                    required = false) Integer toleranciaMinutos) {
        return service.resumen(legajo, desde, hasta, toleranciaMinutos);
    }

    @McpTool(name = "ranking_llegadas_tarde",
            description = "Ranking de TODOS los empleados con llegadas tarde en un rango de fechas, "
                    + "ordenado de más a menos llegadas tarde. Úsala para preguntas como "
                    + "'¿quién llega tarde más seguido?'. Los empleados sin llegadas tarde no aparecen.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<TardanzaEmpleado> rankingLlegadasTarde(
            @McpToolParam(description = "Fecha inicial, formato AAAA-MM-DD.") String desde,
            @McpToolParam(description = "Fecha final (inclusive), formato AAAA-MM-DD.") String hasta,
            @McpToolParam(description = "Minutos de tolerancia antes de considerar una llegada tarde (0 a 60). Por defecto 5.",
                    required = false) Integer toleranciaMinutos) {
        return service.rankingTardanzas(desde, hasta, toleranciaMinutos);
    }
}
