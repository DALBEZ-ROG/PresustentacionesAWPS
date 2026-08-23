# Resumen del trabajo realizado — Módulo de Solicitudes y Anteproyectos

> Documento de traspaso de contexto. Recoge el estado del proyecto tras una auditoría
> de configuración, una reconciliación entre artefactos y código, la generación de
> diagramas y la elaboración de los artefactos A15–A18.
> **Fecha:** 22 de agosto de 2026.

---

## 1. El proyecto

**Sistema Web de Gestión de Pre-Sustentaciones de Titulación II (UTEQ).**
Trabajo académico de la carrera de Ingeniería en Software. Grupo Benites_Bueno_Castro
(Dariem Benites Pérez, Erwin Bueno Troya, Mario Castro Coello).

El alcance de todo lo descrito aquí es el **Módulo de Solicitudes y Anteproyectos**,
que cubre tres requisitos funcionales:

| Req. | Descripción | Criterio de aceptación |
|---|---|---|
| RF-01 | Crear una única solicitud de pre-sustentación por estudiante y período académico, vinculada al expediente, con fecha y hora | Estado inicial en menos de 5 s |
| RF-02 | Cargar el anteproyecto en PDF (máx. 20 MB), verificar integridad con hash SHA-256 y rechazar archivos corruptos o con formato incorrecto | Confirmación o error en menos de 10 s |
| RF-03 | Mostrar el estado actual de la solicitud con actualización automática | Retraso menor a 1 minuto |

El sistema completo incluye además cronograma, jurados, evaluación, actas y tutorías.
**Esos módulos no se auditaron ni se verificaron**; comparten el mismo ejecutable pero
quedaron fuera de alcance salvo cuando el módulo auditado los consulta en solo lectura.

### Stack y rutas

| Componente | Tecnología | Puerto | Ubicación en el repositorio |
|---|---|---|---|
| Backend | Spring Boot 3.2.1 · Java 17 (Temurin 17.0.20) · Maven 3.9.16 | **8090** | `Backendpresus/backend/backend-mod` |
| Frontend | Angular 21 (standalone) · Node v24.14.0 | 4200 | `frontendpresus` |
| Base de datos | PostgreSQL 18.3 — base `PresustentacionesAWPS` | **5433** | — |

---

## 2. Estado actual, verificado

| Métrica | Valor | Cómo se obtuvo |
|---|---|---|
| Clases de prueba backend | 5 | `src/test/java` |
| Pruebas ejecutadas | **110** | `mvn clean test` |
| Pruebas exitosas | 110 (100 %) | BUILD SUCCESS |
| Cobertura `SolicitudServiceImpl` | 98,6 % | JaCoCo 0.8.11 |
| Cobertura `AnteproyectoServiceImpl` | 93,5 % | JaCoCo 0.8.11 |
| Cobertura `EstadoConsultaServiceImpl` | 100 % | JaCoCo 0.8.11 |
| Cobertura `JwtTokenProvider` | 100 % | JaCoCo 0.8.11 |
| Cobertura global del sistema | 12,0 % (1.433 de 11.909 instrucciones) | JaCoCo 0.8.11 |
| Avisos de compilación backend | 0 | `mvn clean compile` |
| Avisos de compilación frontend | 0 | `ng build` y `ng build --configuration development` |

La cobertura global es del 12 % porque solo están instrumentadas 4 de las 16 clases de
servicio del sistema, todas del módulo auditado. Dentro del alcance, se supera con
holgura el 80 % comprometido.

---

## 3. Qué se hizo, por fases

### Fase A — Auditoría de artefactos (A9–A14)

Se verificó, con evidencia extraída del código y de la base, si los artefactos
comprometidos estaban implementados. Resultado inicial: **el módulo no tenía ni una
sola prueba unitaria** (`src/test` no existía) ni JaCoCo configurado.

Trabajo ejecutado: se configuró JaCoCo 0.8.11 y se crearon 81 pruebas unitarias en
3 clases, con dobles de prueba para todos los repositorios.

Defectos encontrados y corregidos en esta fase:

- **RF-02 no validaba nada de lo declarado.** No comprobaba el tamaño máximo ni el
  formato PDF: renombrar un `.docx` a `.pdf` bastaba para que lo aceptara. Se
  implementó validación de 20 MB, tipo MIME, extensión y firma binaria `%PDF`, todo
  **antes** de escribir en disco.
- El límite de multipart estaba en 10 MB, la mitad de lo comprometido. Corregido a 20 MB.
- `"SUSPENDIDA".equals(solicitud.getEstado())` comparaba un texto con un enumerado:
  siempre falso. El bloqueo de carga en solicitudes suspendidas **nunca se activaba**.

### Fase B — Reconciliación entre artefactos y sistema

Se tomaron siete discrepancias declaradas y se resolvieron: cinco corrigiendo el
código, una corrigiendo el artefacto y una queda parcialmente abierta.

| # | Discrepancia | Resolución |
|---|---|---|
| D1 | BCrypt con factor 10 en vez de ≥ 12 | **Código.** Factor 12 y migración idempotente de los 8 usuarios de prueba |
| D2 | TLS 1.3 declarado, sin configurar | **Parcial.** Perfil `prod` con TLS 1.3 creado; sin verificar contra servidor real |
| D3 | 5 estados declarados frente a 9 implementados | **Artefacto.** Los 9 son alcanzables, ninguno muerto; se corrigió el documento |
| D4 | Unicidad global por estudiante, no por período | **Código.** Columna, clave foránea e índice único parcial, más regla en el servicio |
| D5 | Controlador accediendo a 5 repositorios | **Código.** Nuevo `EstadoConsultaService`; los 3 controladores quedan sin repositorios |
| D6 | Modelo del frontend vacío, todo tipado con `any` | **Código.** 12 interfaces derivadas de las respuestas reales |
| D7 | `ddl-auto=update` ocultaba divergencias | **Código.** Cambiado a `validate`; la aplicación arranca sin errores |

Además aparecieron tres discrepancias no previstas:

- **El endpoint `GET /api/solicitudes` serializaba el hash BCrypt de cada usuario.**
  Corregido con `@JsonProperty(access = WRITE_ONLY)`, que mantiene la recepción en el
  alta de usuario pero lo excluye de toda respuesta.
- El puerto de PostgreSQL configurado (5432) no era el real (5433).
- Varias afirmaciones del Informe de Calidad describían código inexistente.

### Fase C — Documentos corregidos y saneamiento

Se crearon versiones `_CORREGIDO` de tres documentos, **conservando el formato
original intacto**: se parcheó únicamente `word/document.xml` dentro del paquete ZIP,
sustituyendo texto dentro de cada `<w:t>`. Estilos, tablas y fuentes quedan iguales.

Se externalizaron las 22 URLs de API que estaban escritas a mano en 19 archivos, a un
único fichero por entorno (`src/environments/`).

Defectos adicionales encontrados y corregidos:

- **Las denegaciones de permisos devolvían HTTP 400 en lugar de 403.**
  `AccessDeniedException` extiende `RuntimeException` y la capturaba el manejador
  genérico. El acceso sí se denegaba, pero el cliente no podía distinguir «datos
  inválidos» de «sin permiso».
- **`isLoggedIn()` nunca comprobaba la expiración del token.** Con un token vencido el
  guard dejaba entrar, todas las llamadas fallaban y el usuario veía pantallas vacías.
  Ahora decodifica el claim `exp`.
- No había interceptor de errores HTTP. Añadido: un 401 cierra la sesión y redirige.
- El rechazo por tamaño devolvía el mensaje genérico de Tomcat en inglés. Ahora da un
  mensaje claro y **HTTP 413**.
- Siete campos `@Builder` sin `@Builder.Default`, los siete sobre columnas NOT NULL.

### Fase D — Los nueve diagramas

Generados con PlantUML 1.2024.7 (motor Smetana, sin Graphviz), **derivados
exclusivamente del código y del `information_schema`**, e incrustados en el artículo.

| Fig. | Diagrama | Fig. | Diagrama |
|---|---|---|---|
| 1 | Arquitectura del módulo | 6 | Clases con capa Repository/DAO |
| 2 | Modelo conceptual (Chen) | 7 | DS-01 Registro de solicitud |
| 3 | Modelo lógico | 8 | DS-02 Carga y validación SHA-256 |
| 4 | Modelo físico (PostgreSQL) | 9 | DS-03 Consulta de estado |
| 5 | Casos de uso | | |

Ningún diagrama de secuencia contiene sentencias SQL: las interacciones con la base se
rotulan con el nombre del método del repositorio.

**Dos elementos declarados en la documentación se omitieron por no existir:**

1. **La herencia `Usuario → Estudiante` no existe.** En el código es una asociación
   `@ManyToOne` con restricción de unicidad, o sea composición, no generalización.
2. **No existe tabla `carrera`.** Es una columna `VARCHAR(180)` libre en `estudiante`.

### Fase E — Artefactos A15 a A18

Generados como `.docx` reutilizando los estilos institucionales de la plantilla.

| Artefacto | Contenido |
|---|---|
| **A15** Manual de despliegue | Requisitos con versiones verificadas, preparación de la base, migraciones, despliegue en desarrollo y producción, variables de entorno, 13 comprobaciones posteriores, reversión y resolución de problemas |
| **A16** Manual de usuario | Los tres flujos paso a paso, con los nombres de campo y los 11 mensajes de error literales del sistema, y **4 capturas de pantalla reales** |
| **A17** Informe SUS | Instrumento, método de cálculo, resultados, estadísticos y análisis por ítem |
| **A18** Documento de cierre | Estado de objetivos, requisitos, artefactos, métricas, 12 incidencias resueltas, lecciones aprendidas y pendientes |

Las capturas del A16 se tomaron controlando Chrome por su protocolo de depuración
(CDP) con el `WebSocket` nativo de Node 24, recorriendo el trámite real con una cuenta
de estudiante. No son maquetas.

---

## 4. Advertencia importante sobre el A17

**Los datos del informe SUS son simulados, no reales.** Proceden de una aplicación
simulada del cuestionario a diez participantes ficticios, tal como declara el propio
Informe de Calidad del módulo.

Los diez puntajes se recalcularon desde las respuestas aplicando la fórmula estándar y
coinciden exactamente con los publicados (media 71,25; mediana 76,25; desviación típica
21,61). Pero **el puntaje no es evidencia empírica de la usabilidad del sistema**.

La advertencia figura en portada, en la sección de limitaciones y en la conclusión del
documento. Para convertirlo en una medición válida hace falta aplicar el cuestionario a
un mínimo de 30 usuarios reales; el protocolo está en la sección 9 del propio A17.

---

## 5. Estructura de `docs/`

```
docs/
├── 00-planificacion/   Gantt del módulo
├── 01-artefactos/      Artículo IEEE (original, _CORREGIDO y 2 respaldos)
├── 02-metricas/        Informe de Calidad, Informe SIG, Plan de datos (con _CORREGIDO)
├── 03-gestion/         Protocolo de Control de Cambios
├── 04-despliegue/      A15 Manual de despliegue · A16 Manual de usuario
├── 05-cierre/          A17 Informe SUS · A18 Documento de cierre
├── capturas/           4 PNG de las pantallas del A16
├── diagramas/          9 PNG + 9 .puml reproducibles
├── migraciones/        2 scripts SQL idempotentes y transaccionales
├── respaldos/          Respaldo pg_dump previo a las migraciones
└── Procedimiento_Instalacion_Certificado_TLS.md
```

Los documentos `_CORREGIDO` son los buenos. Los originales se conservan sin tocar.

---

## 6. Cosas que conviene saber antes de tocar el proyecto

- **PostgreSQL está en el puerto 5433, no en el 5432.** El 5432 lo ocupa un contenedor
  Docker de otro proyecto (retailmind).
- **El backend usa el puerto 8090.** Docker ocupa también el 8080 y el 8081.
- **`ddl-auto` está en `validate`.** Si falta aplicar una migración, la aplicación no
  arranca. No se debe volver a `update` para esquivarlo: eso oculta la divergencia.
- **Java 17 es obligatorio.** Con un JDK más reciente falla la compilación por Lombok.
- **`application.properties` no está versionado** (contiene credenciales), y
  `application-prod.properties` tampoco, por el `.gitignore` del proyecto.
- **Las contraseñas de los 8 usuarios de prueba se regeneraron** con BCrypt de factor 12.
- **En producción, `apiUrl` es la ruta relativa `/api`.** Si el frontend y la API no
  comparten origen, hay que poner la dirección absoluta en `environment.ts`.
- **Al limpiar archivos de `uploads/`, verificar antes con `git ls-files`.** Hay PDF
  preexistentes versionados cuyos nombres pueden coincidir con datos de prueba.

---

## 7. Pendientes

| Pendiente | Razón |
|---|---|
| Verificar TLS 1.3 contra un servidor real | Requiere certificado emitido y servidor de despliegue |
| Confirmar si existe proxy inverso institucional | Determina si el TLS corresponde a la aplicación o a la infraestructura, y qué texto del artículo es el correcto. **Decisión de la Dirección de TI de la UTEQ** |
| Aplicar el SUS a usuarios reales (n ≥ 30) | Los datos actuales son simulados |
| Medir P95, número de clics y disponibilidad | Exigen el sistema en producción bajo carga real |
| Pruebas unitarias del frontend (Jasmine/Karma) | Solo existe la prueba genérica que genera Angular |
| Extender la cobertura al resto de módulos | La cobertura global del sistema es del 12 % |
| Adoptar Flyway o Liquibase | Con `ddl-auto=validate`, los scripts se aplican a mano |
| Sustituir la exposición de entidades por objetos de transferencia | La interfaz pública queda acoplada al modelo de datos |
| Formalizar retroactivamente las órdenes de cambio de nivel 3 | Las migraciones de esquema y seguridad se ejecutaron con respaldo y plan de reversión, pero sin aprobación formal de la autoridad de control de cambios |

---

## 8. Resumen en una línea

El módulo cumple **los tres requisitos funcionales** y **cuatro de los siete no
funcionales**; uno queda parcial (TLS configurado sin verificar) y tres no son
verificables sin el sistema en producción. Dispone de red de regresión propia
(110 pruebas, 93,5 %–100 % de cobertura en sus servicios), modelo de datos coherente
entre entidades y base, los 18 artefactos entregados y 9 diagramas derivados del
sistema real.
