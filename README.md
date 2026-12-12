# asistencia-mcp

Servidor **MCP (Model Context Protocol)** escrito en Java con **Spring Boot 4.2 + Spring AI 2.1**.
Le da a un agente de IA (Claude Desktop, Cursor, etc.) herramientas para consultar las marcaciones de
asistencia de empleados y responder preguntas como:

- "¿Quién llegó tarde más veces en noviembre?"
- "Hazme un resumen de la asistencia de Diego Fernández del 1 al 30 de noviembre."
- "¿Qué días se olvidó Diego de marcar la salida?"
- "Compara a los dos empleados de Sistemas: llegadas tarde y horas trabajadas."

> Todos los datos son **ficticios** (`src/main/resources/*.csv`): 6 empleados, marcaciones del 2 al 27 de noviembre de 2026.

## Tools que expone

| Tool | Para qué sirve |
|---|---|
| `listar_empleados` | Legajo, nombre, área y horario. Se puede filtrar por área. |
| `buscar_marcaciones` | Detalle día por día de un empleado en un rango de fechas. |
| `resumen_asistencia` | Totales de un empleado: ausencias, llegadas tarde, días sin salida, horas trabajadas. |
| `ranking_llegadas_tarde` | Todos los empleados ordenados por cantidad de llegadas tarde. |

Todas son de **solo lectura** (`readOnlyHint = true`).

## Requisitos

- Java 21: `java -version`. El wrapper `mvnw` usa el JDK de `JAVA_HOME`, así que también debe apuntar a un JDK 21
- Node.js 18 o superior, solo para probar con MCP Inspector: `node -v`
- Internet la primera vez (el wrapper `mvnw` descarga Maven y las dependencias)

## 1. Compilar y correr los tests

```bash
# Linux / macOS
./mvnw package

# Windows
mvnw.cmd package
```

Esto corre los tests y genera `target/asistencia-mcp-0.1.0.jar`.

## 2. Probarlo con MCP Inspector (sin IA de por medio)

```bash
npx @modelcontextprotocol/inspector java -jar target/asistencia-mcp-0.1.0.jar
```

Se abre una página en el navegador: **Connect → Tools → List Tools**. Elige una tool, completa los
parámetros (por ejemplo `legajo = E004`, `desde = 2026-11-01`, `hasta = 2026-11-30`) y ejecútala.
Prueba también a mandar datos malos (legajo `X99`, fecha `02/11/2026`) para ver los mensajes de error.

## 3. Conectarlo a Claude Desktop

En Claude Desktop: **Settings → Developer → Edit Config**. Se abre `claude_desktop_config.json`:

- Windows: `%APPDATA%\Claude\claude_desktop_config.json`
- macOS: `~/Library/Application Support/Claude/claude_desktop_config.json`

Agrega el servidor con la **ruta absoluta** al jar:

```json
{
  "mcpServers": {
    "asistencia": {
      "command": "java",
      "args": ["-jar", "C:\\Users\\TU_USUARIO\\proyectos\\asistencia-mcp\\target\\asistencia-mcp-0.1.0.jar"]
    }
  }
}
```

En Windows las barras van dobles (`\\`). En macOS/Linux la ruta es normal: `/Users/tu_usuario/...`.
Si `java` no está en el PATH, pon la ruta completa al ejecutable de Java en `command`.

Cierra Claude Desktop **por completo** y vuelve a abrirlo. Las tools aparecen en el chat y puedes hacerle
las preguntas de arriba.

**¿No aparece o da error?** Revisa el log del servidor: `asistencia-mcp.log` en la carpeta temporal del
sistema (`%TEMP%` en Windows, `/tmp` en Linux/macOS).

## Estructura

```
src/main/java/com/example/asistencia/
├── AsistenciaMcpApplication.java   arranque de Spring Boot
├── mcp/AsistenciaTools.java        las tools (@McpTool): solo descripción + delegación
├── servicio/AsistenciaService.java lógica y validaciones, Java puro (testeable sin Spring)
├── datos/RepositorioAsistencia.java lectura de los CSV
├── modelo/                         records de dominio y respuestas (DTO)
└── config/AsistenciaConfig.java    beans
```

## Decisiones de diseño

- **Las descripciones son parte del producto.** El modelo decide qué tool usar leyendo solo el nombre,
  la descripción y los parámetros. Cada descripción dice cuándo usarla y cuándo usar otra.
- **Errores pensados para el agente.** Un legajo o una fecha inválidos devuelven un mensaje que explica
  cómo corregirlo (por ejemplo, "usa listar_empleados"), así el agente se recupera solo.
- **Alcance limitado.** Solo lectura, rango máximo de 92 días, tolerancia entre 0 y 60 minutos. Si se pide
  un rango que se sale de los datos, se recorta para no inventar ausencias.
- **Respuestas simples.** Los DTO solo usan texto y números, así el JSON es predecible para el modelo.
- **STDIO limpio.** En este transporte stdout es el canal del protocolo, así que el banner y los logs de
  consola están apagados y los logs van a un archivo.
- **Capas separadas.** La lógica no depende de Spring ni de MCP: se puede probar con JUnit puro y se puede
  cambiar el CSV por una base de datos real sin tocar las tools.

## Próximos pasos

- [ ] Tool nueva: `empleados_sin_salida` (todos los que olvidaron marcar salida en un rango)
- [ ] Reemplazar los CSV por H2/MySQL con Spring Data
- [ ] Transporte HTTP (`spring-ai-starter-mcp-server-webmvc`) para usarlo de forma remota
