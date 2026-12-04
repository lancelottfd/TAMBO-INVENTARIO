# Plan de monitoreo — Inventario Tambo APF3

## 1. Objetivo
Observar el **comportamiento** (logs), el **rendimiento** (métricas) y la **salud** (health checks) de la aplicación, para detectar fallas antes de que afecten a los usuarios del inventario.

## 2. Herramientas implementadas
| Componente | Herramienta | Qué aporta |
|---|---|---|
| Logs estructurados | SLF4J + Logback (`logback-spring.xml`) | Niveles, requestId y usuario por línea, rotación diaria, archivos separados |
| Salud | Spring Boot Actuator (`/actuator/health`) | Estado de la app, base de datos (MySQL), disco, indicador de negocio `inventario` |
| Rendimiento | Micrometer + Prometheus (`/actuator/prometheus`) | Latencia HTTP, JVM, memoria, hilos, pool de conexiones, métricas de negocio |
| Visualización | Grafana (opcional, `monitoring/docker-compose.monitoring.yml`) | Paneles y alertas |

## 3. Logs
Formato (una línea por evento, clave=valor):
```
2026-12-03T10:15:02.123-05:00 level=WARN app=inventario-tambo thread=http-nio-8080-exec-3 requestId=a1b2c3d4 user=admin logger=p.t.i.s.InventarioService msg="Salida rechazada: stock insuficiente ..."
```
| Archivo (carpeta `logs/`) | Contenido | Retención |
|---|---|---|
| `tambo-inventario.log` | Todo (INFO o superior) | 14 días, máx. 500 MB, comprimido |
| `tambo-errores.log` | Solo WARN y ERROR | 30 días |
| `tambo-auditoria.log` | Eventos de seguridad y negocio | 90 días |

**Niveles**
- `ERROR`: respuestas HTTP 5xx, excepciones inesperadas.
- `WARN`: salida rechazada por stock, cancelación rechazada, DNI no autorizado, login fallido, petición > 1 s, stock bajo.
- `INFO`: arranque, eventos de auditoría (login, movimiento registrado/cancelado, producto creado, rol cambiado).
- `DEBUG`: detalle de cada petición (desactivado por defecto; se activa en caliente con `/actuator/loggers`).

**Eventos de auditoría:** `LOGIN_OK`, `LOGIN_FALLIDO`, `USUARIO_REGISTRADO`, `ROL_CAMBIADO`, `PRODUCTO_CREADO`, `PRODUCTO_DESACTIVADO`, `MOVIMIENTO_REGISTRADO`, `MOVIMIENTO_CANCELADO`.

## 4. Endpoints de monitoreo
| Endpoint | Acceso | Uso |
|---|---|---|
| `/actuator/health` | Público (solo estado) | Verificación de vida (balanceador, script, Docker) |
| `/actuator/health/liveness` y `/readiness` | Público | ¿La app vive? / ¿puede atender (BD ok)? |
| `/actuator/info` | Público | Nombre y versión |
| `/actuator/metrics`, `/actuator/prometheus`, `/actuator/loggers` | Solo ADMIN (HTTP Basic) | Métricas y niveles de log |

## 5. Métricas clave y umbrales
| Métrica | Nombre | Qué indica | Umbral de alerta |
|---|---|---|---|
| Disponibilidad | `up` / `/actuator/health` | App y BD operativas | Caída > 1 min |
| Latencia p95 | `http_server_requests_seconds` | Rendimiento | > 1 s por 5 min |
| Errores 5xx | `http_server_requests_seconds_count{status=~"5.."}` | Fallas del servidor | > 0.1 por seg. por 5 min |
| Memoria JVM | `jvm_memory_used_bytes` | Fugas / falta de memoria | > 85 % del máximo |
| Conexiones BD | `hikaricp_connections_active` | Saturación del pool | cerca del máximo |
| Logins fallidos | `tambo_auth_intentos_total{resultado="fallo"}` | Posible ataque de fuerza bruta | > 10 en 5 min |
| Productos agotados | `tambo_productos_agotados` | Riesgo operativo del negocio | > 5 por 10 min |
| Productos con stock bajo | `tambo_productos_stock_bajo` | Reposición pendiente | informativo |
| Movimientos registrados | `tambo_movimientos_registrados_total{tipo}` | Actividad del sistema | informativo |
| Movimientos rechazados | `tambo_movimientos_rechazados_total{motivo}` | Errores de uso o de datos | aumento brusco |
| Movimientos cancelados | `tambo_movimientos_cancelados_total` | Control de calidad | aumento brusco |

## 6. Procedimiento de uso
1. **Verificación rápida:** abrir `http://localhost:8080/actuator/health` (debe mostrar `"status":"UP"`).
2. **Revisión diaria:** consultar `logs/tambo-errores.log`; buscar `level=ERROR` o `level=WARN`.
3. **Rastrear un incidente:** tomar el `requestId` (también se devuelve en el header `X-Request-Id`) y buscarlo en `logs/tambo-inventario.log`.
4. **Rendimiento:** Prometheus en `http://localhost:9090`, paneles en Grafana `http://localhost:3000`.
5. **Auditoría:** revisar `logs/tambo-auditoria.log` (quién cambió roles, canceló movimientos, etc.).

## 7. Responsables y respuesta ante alertas
| Severidad | Ejemplo | Acción | Tiempo de respuesta |
|---|---|---|---|
| Crítica | App/BD caída, 5xx sostenidos | Revisar logs de errores, reiniciar servicio, verificar MySQL | 15 min |
| Alta | Latencia alta, memoria > 85 % | Analizar métricas, revisar consultas lentas | 1 h |
| Media | Logins fallidos, stock agotado | Revisar auditoría, avisar al encargado de inventario | 1 día |

_Completar nombres de los responsables del grupo._

## 8. Cómo levantar el monitoreo
```bash
mvn spring-boot:run
# En otra terminal (requiere Docker):
docker compose -f monitoring/docker-compose.monitoring.yml up -d
```
En Grafana (`admin`/`admin`): *Connections → Data sources → Prometheus → URL `http://prometheus:9090`* y luego importar el dashboard **4701** (JVM Micrometer).
