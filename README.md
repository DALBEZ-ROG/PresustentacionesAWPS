# Sistema de Gestión de Pre-Sustentaciones — UTEQ

Aplicación web para la gestión de solicitudes y anteproyectos de pre-sustentación
de Titulación II en la Universidad Técnica Estatal de Quevedo.

**Módulo desarrollado:** Solicitudes y Anteproyectos. El repositorio contiene además
los módulos de cronograma, jurados, evaluación, actas y tutorías, con los que el
módulo se integra.

| | |
|---|---|
| **Backend** | Spring Boot 3.2.1 · Java 17 · Spring Security + JWT |
| **Frontend** | Angular 21 · TypeScript 5.9 |
| **Base de datos** | PostgreSQL 18 |
| **Pruebas** | JUnit 5 + Mockito · 117 casos · cobertura 93,5 %–100 % (JaCoCo) |

---

## Requisitos funcionales del módulo

| ID | Requisito | Verificación |
|----|-----------|--------------|
| **RF-01** | Registro de una única solicitud por estudiante y período académico | Índice único parcial `ux_solicitud_estudiante_periodo_activa` |
| **RF-02** | Carga del anteproyecto en PDF con verificación de integridad SHA-256 | Hash calculado durante la escritura y recomprobado en cada consulta |
| **RF-03** | Consulta del estado del trámite en tiempo real | Servicio de consulta agregada, individual y por lotes |

---

## Arquitectura

```
Angular 21  ──HTTP/JWT──▶  Controller  ──▶  Service  ──▶  Repository  ──▶  PostgreSQL
                           (@RestController)  (reglas)    (JPA/Hibernate)
```

Capas separadas con interfaz e implementación en los servicios, y capa de acceso a
datos explícita (Repository/DAO). El modelo de datos está normalizado: los valores
de dominio —estados, modalidades, roles, carreras— viven en tablas catálogo
referenciadas por clave foránea, no como texto libre.

`spring.jpa.hibernate.ddl-auto` está fijado en `validate`: si el esquema real y las
entidades divergen, la aplicación no arranca. Los cambios de esquema se aplican con
los scripts versionados de [`docs/migraciones/`](docs/migraciones), todos
idempotentes y transaccionales.

---

## Puesta en marcha

### Requisitos previos

- **JDK 17** (el proyecto no compila con versiones superiores: Lombok 1.18.30 falla)
- Maven 3.6+
- Node.js 20+ y npm
- PostgreSQL 18 con la base `PresustentacionesAWPS` creada

### Base de datos

```bash
createdb -h localhost -p 5433 PresustentacionesAWPS
psql -h localhost -p 5433 -d PresustentacionesAWPS -f Backendpresus/backend/backend-mod/schema-completo.sql
```

Después, aplica en orden los scripts de `docs/migraciones/`.

### Configuración

Las credenciales **no están versionadas**. Crea
`Backendpresus/backend/backend-mod/src/main/resources/application.properties`
o define las variables de entorno equivalentes:

| Variable | Descripción | Por defecto |
|---|---|---|
| `DB_URL` | Cadena JDBC | `jdbc:postgresql://localhost:5433/PresustentacionesAWPS` |
| `DB_USERNAME` / `DB_PASSWORD` | Credenciales de PostgreSQL | — |
| `SERVER_PORT` | Puerto del backend | `8090` |
| `JWT_SECRET` / `JWT_EXPIRATION` | Firma y vigencia del token | — |
| `UPLOAD_DIR` | Directorio de anteproyectos | `uploads/anteproyectos` |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | SMTP de notificaciones | — |

Para despliegue con HTTPS, ver
[`docs/Procedimiento_Instalacion_Certificado_TLS.md`](docs/Procedimiento_Instalacion_Certificado_TLS.md).

### Ejecución

```bash
# Backend  →  http://localhost:8090
cd Backendpresus/backend/backend-mod
mvn spring-boot:run

# Frontend →  http://localhost:4200
cd frontendpresus
npm install
npm start
```

Al arrancar con la base vacía, `DataInitializer` siembra usuarios de prueba
(un administrador, cuatro docentes y tres estudiantes). No hay usuarios reales en
el repositorio ni en los datos de ejemplo.

### Pruebas

```bash
cd Backendpresus/backend/backend-mod
mvn clean test        # 117 pruebas + informe JaCoCo
```

El informe de cobertura queda en `target/site/jacoco/index.html`.

| Componente | Cobertura de instrucciones |
|---|---|
| `EstadoConsultaServiceImpl` | 100 % |
| `JwtTokenProvider` | 100 % |
| `SolicitudServiceImpl` | 98,6 % |
| `AnteproyectoServiceImpl` | 93,5 % |

En el frontend:

```bash
cd frontendpresus
npm test              # 2 pruebas (Vitest)
```

---

## Documentación

Los 18 artefactos del ciclo de vida están en [`docs/`](docs):

| Ruta | Contenido |
|---|---|
| [`01-artefactos/`](docs/01-artefactos) | Artículo IEEE del módulo |
| [`02-metricas/`](docs/02-metricas) | Informes de calidad y métricas de producto |
| [`03-gestion/`](docs/03-gestion) | Protocolo de control de cambios (Pressman) |
| [`04-despliegue/`](docs/04-despliegue) | Manual de despliegue y manual de usuario |
| [`05-cierre/`](docs/05-cierre) | Informe SUS y documento de cierre |
| [`diagramas/`](docs/diagramas) | Los 9 diagramas, con fuente `.puml` y `.png` |
| [`migraciones/`](docs/migraciones) | Scripts de cambio de esquema, fechados |

### Diagramas

| | |
|---|---|
| Fig. 1 | Arquitectura del sistema |
| Fig. 2 | Modelo conceptual (entidad-relación, notación Chen) |
| Fig. 3 | Modelo lógico (relacional) |
| Fig. 4 | Modelo físico (PostgreSQL) |
| Fig. 5 | Casos de uso |
| Fig. 6 | Diagrama de clases con capa de acceso a datos |
| Fig. 7–9 | Secuencia de RF-01, RF-02 y RF-03 |

Se regeneran desde el `.puml` con PlantUML; la fuente es lo que se edita.

---

## Convenciones para contribuir

Las convenciones de código, el flujo de migraciones y las reglas de las pruebas
están en [`CLAUDE.md`](CLAUDE.md).

Dos reglas que conviene no saltarse:

- **Nada de credenciales en archivos versionados.** Este repositorio es público.
  Los archivos de propiedades y los volcados de `pg_dump` están en `.gitignore`.
- **No cambies `ddl-auto` a `update`** para esquivar un fallo de validación: la
  divergencia entre esquema y entidades es real y hay que corregirla con una
  migración.

---

Universidad Técnica Estatal de Quevedo · Facultad de Ciencias de la Computación
Carrera de Ingeniería en Software · Titulación II
