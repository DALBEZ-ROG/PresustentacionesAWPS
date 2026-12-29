# CLAUDE.md — Sistema de Pre-Sustentaciones UTEQ

> Instrucciones del proyecto. Claude Code carga este archivo automáticamente al
> iniciar la sesión, así que lo que esté aquí se aplica sin tener que repetirlo.
> Si una convención cambia, actualízala aquí y no en el chat.

## Descripción del Proyecto

Sistema integral para la gestión de pre-sustentaciones de trabajos de titulación en la Universidad Técnica Estatal de Quevedo.

- **Backend**: Spring Boot 3.2.1 + Java 17
- **Frontend**: Angular 21
- **Base de datos**: PostgreSQL 18
- **Autenticación**: Spring Security + JWT

> **El backend solo compila con JDK 17.** Con JDK 21+ el build falla en Lombok
> (`ExceptionInInitializerError: com.sun.tools.javac.code.TypeTag :: UNKNOWN`).
> Si el terminal inyecta otro JDK, fija `JAVA_HOME` al 17 antes de compilar.

---

## Comandos de Build, Lint y Test

### Backend (Spring Boot)

```bash
# Compilar proyecto
mvn clean install

# Ejecutar aplicación
mvn spring-boot:run

# Ejecutar todos los tests
mvn test

# Ejecutar un test específico
mvn test -Dtest=NombreClaseTest

# Ejecutar tests con cobertura
mvn test jacoco:report

# Solo compilar sin ejecutar
mvn compile
```

### Frontend (Angular)

```bash
# Instalar dependencias
npm install

# Iniciar servidor de desarrollo (http://localhost:4200)
npm run start

# Compilar para producción
npm run build

# Compilar en modo watch
npm run build --watch --configuration development

# Ejecutar tests unitarios
npm run test

# Ejecutar un test específico
ng test --include=**/archivo.spec.ts

# Ejecutar tests con watch mode
ng test --watch
```

---

## Convenciones de Código - Backend (Java)

### Estructura de Paquetes

```
ec.edu.uteq.presustentaciones/
├── config/              # Configuraciones (@Configuration)
├── controllers/         # Controladores REST (@RestController)
├── dto/                 # Data Transfer Objects
├── entities/            # Entidades JPA (@Entity), incluidos los catálogos
├── enums/               # Enumeraciones
├── repositories/        # Repositorios JPA (extends JpaRepository)
├── security/           # Seguridad JWT
│   ├── jwt/             # JwtTokenProvider, JwtAuthenticationFilter
│   ├── service/          # CustomUserDetailsService
│   └── dto/             # LoginRequest, LoginResponse
└── services/            # Lógica de negocio (interfaces + impl)
```

### Convenciones de Nomenclatura

| Elemento | Convención | Ejemplo |
|----------|------------|---------|
| Paquetes | minúsculas | `ec.edu.uteq.presustentaciones.services` |
| Clases | PascalCase | `UsuarioServiceImpl` |
| Interfaces | PascalCase con prefijo I | `IUsuarioService` |
| Métodos | camelCase | `obtenerPorId()` |
| Variables | camelCase | `usuarioRepository` |
| Constantes | UPPER_SNAKE_CASE | `MAX_REINTENTOS` |

### Patrones de Implementación

#### Repositorios
```java
@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    boolean existsByEmail(String email);
    List<Usuario> findByActivoTrue();
}
```

#### Servicios
```java
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class UsuarioServiceImpl implements IUsuarioService {

    private final UsuarioRepository usuarioRepository;

    @Override
    public Usuario crear(Usuario usuario) {
        log.info("Creando usuario con email: {}", usuario.getEmail());
        // lógica...
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Usuario> obtenerPorId(Long id) {
        return usuarioRepository.findById(id);
    }
}
```

#### Controladores REST
```java
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        // lógica...
    }
}
```

CORS se configura en un único lugar: el bean `corsConfigurationSource()` de
`SecurityConfig`. No añadas `@CrossOrigin` a los controladores ni un
`WebMvcConfigurer` con `addCorsMappings`.

### Anotaciones Lombok

| Anotación | Uso |
|-----------|-----|
| `@Service` | Marcar clases de servicio |
| `@Repository` | Marcar repositorios |
| `@RestController` | Controladores REST |
| `@RequiredArgsConstructor` | Genera constructor con dependencias finales |
| `@Slf4j` | Logger `log.info()`, `log.error()` |
| `@Transactional` | Transaccionalidad por defecto |
| `@Transactional(readOnly = true)` | Solo lectura |
| `@Valid` | Validación de beans |

### Manejo de Errores

```java
// Lanzar excepciones
throw new RuntimeException("Usuario no encontrado con ID: " + id);

// En controladores
@PostMapping
public ResponseEntity<?> crear(@Valid @RequestBody DTO dto) {
    // usar Optional para valores que pueden ser nulos
}
```

---

## Convenciones de Código - Frontend (Angular/TypeScript)

### Estructura de Directorios

```
src/app/
├── components/           # Componentes por funcionalidad
│   ├── auth/
│   ├── admin/
│   ├── dashboard/
│   └── [demas]/
├── services/            # Servicios HTTP (API)
├── models/              # Interfaces y tipos
├── guards/              # Guards de ruta
├── interceptors/        # Interceptores HTTP
└── [demas]/
```

### Convenciones de Nomenclatura

| Elemento | Convención | Ejemplo |
|----------|------------|---------|
| Archivos | kebab-case | `auth.service.ts` |
| Clases | PascalCase | `AuthService` |
| Métodos | camelCase | `getToken()` |
| Variables | camelCase | `isLoggedIn` |
| Constantes | camelCase | `API_URL` |

### Patrones de Implementación

#### Servicios
```typescript
@Injectable({ providedIn: 'root' })
export class AuthService {
    // La URL base viene del entorno, nunca escrita a mano
    private apiUrl = `${environment.apiUrl}/auth`;

    constructor(private http: HttpClient, private router: Router) {}

    login(credentials: { email: string; password: string }): Observable<any> {
        return this.http.post(`${this.apiUrl}/login`, credentials).pipe(
            tap((res: any) => {
                localStorage.setItem('presus_token', res.token);
            })
        );
    }
}
```

#### Componentes Standalone
```typescript
@Component({
    encapsulation: ViewEncapsulation.None,
    selector: 'app-login',
    standalone: true,
    imports: [CommonModule, ReactiveFormsModule],
    templateUrl: './login.component.html',
    styleUrl: './login.component.css'
})
export class LoginComponent implements OnInit {
    loginForm!: FormGroup;

    constructor(private fb: FormBuilder, private authService: AuthService) {}

    ngOnInit(): void {
        this.loginForm = this.fb.group({
            email: ['', [Validators.required, Validators.email]],
            password: ['', [Validators.required, Validators.minLength(4)]]
        });
    }
}
```

### Importaciones

```typescript
// Imports relativos para la misma aplicación
import { AuthService } from '../../../services/auth.service';

// Angular core
import { Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';

// Módulos comunes
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
```

### Configuración Prettier (package.json)

```json
"prettier": {
    "printWidth": 100,
    "singleQuote": true
}
```

---

## Reglas Generales

### Validación de Entradas
- Backend: Usar `@Valid` en endpoints POST/PUT
- Frontend: Usar `Validators.required`, `Validators.email`, etc.

### Autenticación JWT
- Token almacenado en `localStorage` como `presus_token`
- Headers: `Authorization: Bearer {token}`
- Interceptor HTTP para agregar token automáticamente

### URLs de API
- Backend (desarrollo): `http://localhost:8090/api` — el 8080 y el 8081 están ocupados por Docker en la máquina de desarrollo
- Backend (producción): HTTPS en el 8443, ver `docs/Procedimiento_Instalacion_Certificado_TLS.md`
- Frontend: `http://localhost:4200`

Nunca escribas la URL del backend a mano en un servicio del frontend: usa
`environment.apiUrl`, que Angular sustituye por entorno vía `fileReplacements`.

### Base de Datos
- PostgreSQL, base `PresustentacionesAWPS` en **localhost:5433** (el 5432 lo ocupa
  un contenedor Docker de otro proyecto)

Las credenciales **no se versionan**. Viven en `src/main/resources/application.properties`,
que está en `.gitignore`, y se sobreescriben con las variables `DB_URL`, `DB_USERNAME`
y `DB_PASSWORD`. Este repositorio es público: no escribas usuarios, contraseñas ni
volcados en ningún archivo versionado.

### Cambios de esquema

`spring.jpa.hibernate.ddl-auto` está en **`validate`**: si el esquema y las entidades
divergen, la aplicación no arranca. **Nunca lo pongas en `update` para esquivar un
error de validación** — si la validación falla, la divergencia es real.

Todo cambio de esquema se hace con un script en `docs/migraciones/`, con nombre
fechado (`AAAAMMDD_NN_descripcion.sql`), que debe ser:

- **idempotente** — `IF NOT EXISTS`, `ON CONFLICT DO NOTHING` o un guard `DO $$`;
- **transaccional** — `BEGIN … COMMIT`, con una verificación final que aborte con
  `RAISE EXCEPTION` si quedan filas sin migrar o referencias huérfanas;
- **verificable** — consulta el estado antes y después con `\echo`.

Antes de ejecutar una migración, genera un respaldo con `pg_dump` en `docs/respaldos/`
(esa carpeta está en `.gitignore`: los volcados incluyen hashes de contraseñas).

Los scripts que Spring ejecuta al arrancar (`schema.sql` para las FK de catálogo,
`data-catalogo.sql` para sembrarlos) y el `schema-completo.sql` de instalación limpia
deben quedar alineados con la migración, o un despliegue desde cero divergirá.

### Catálogos y normalización

Los valores de dominio viven en tablas catálogo, no como texto libre. Hay dos formas
en el proyecto, ambas válidas según el caso:

- **Catálogo con código como PK** (`estado_solicitud`, `modalidad`, `rol_usuario`):
  la entidad guarda el código y la FK se declara en `schema.sql`.
- **Catálogo con `id` numérico** (`carrera`): asociación `@ManyToOne`.

Cuando normalices un atributo de texto que ya consumen otros módulos, conserva el
contrato hacia fuera con una propiedad derivada en lugar de propagar el cambio:

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "carrera_id", nullable = false)
private Carrera carreraRef;

/** El consumidor sigue viendo `carrera` como cadena, igual que antes. */
@Transient
@JsonProperty("carrera")
public String getCarrera() {
    return carreraRef != null ? carreraRef.getNombre() : null;
}
```

Si la asociación es `LAZY` y se serializa en un listado, añade `JOIN FETCH` en la
consulta del repositorio o provocarás un N+1.

---

## Pruebas

Suite actual: **117 pruebas, todas en verde**. Cobertura de instrucciones entre
93,5 % y 100 % en los cuatro servicios del módulo, medida con JaCoCo.

- Pruebas unitarias puras: **todas** las dependencias de persistencia van dobladas
  con Mockito. Ninguna prueba puede depender de datos preexistentes en la base.
- Agrupa los casos en `@Nested` con `@DisplayName` en español, describiendo la regla
  de negocio y no el método (`"no se puede asociar a una carrera inexistente"`).
- Si una prueba falla tras un cambio, **corrige el código, no la prueba**.

```bash
mvn clean test              # ejecuta la suite y genera JaCoCo
# informe: target/site/jacoco/index.html
```

---

## Estados de Solicitud

### Flujo de Transiciones

```
CREADA → ENVIADA → APROBADA → TUTORIA → EVALUACION → CALIFICADA → COMPLETADA
                   ↓            ↓            ↓             ↓
              RECHAZADA    RECHAZADA     RECHAZADA      RECHAZADA
                   ↓            ↓            ↓             ↓
SUSPENDIDA ← Puede suspenderse desde cualquier estado activo
                                              ↓
                                          COMPLETADA
                                      (Estado final - no suspendible)
```

### Estados Disponibles

| Estado | Descripción | Trigger |
|--------|-------------|---------|
| `CREADA` | Solicitud creada por el estudiante | Creación |
| `ENVIADA` | Enviada a revisión | Estudiante envía |
| `APROBADA` | Aprobada por admin/docente | Admin aprueba |
| `RECHAZADA` | Rechazada | Admin/Docente rechaza |
| `SUSPENDIDA` | Suspendida por coordinador | Coordinador suspende (cualquier fase) |
| `TUTORIA` | Tutor asignado | Se asigna tutor |
| `EVALUACION` | Tribunal asignado | Se asignan jurados |
| `CALIFICADA` | Evaluada | Se registra evaluación |
| `COMPLETADA` | Acta firmada | Todos firman el acta |

### Reglas de Suspensión

- El coordinador puede suspender la solicitud desde **cualquier estado activo**
- No se puede suspender: `COMPLETADA`, `SUSPENDIDA`, `RECHAZADA`

### Enum Backend

```java
// Backendpresus/backend/backend-mod/src/main/java/ec/edu/uteq/presustentaciones/enums/EstadoSolicitud.java
public enum EstadoSolicitud {
    CREADA,
    ENVIADA,
    APROBADA,
    RECHAZADA,
    SUSPENDIDA,
    TUTORIA,
    EVALUACION,
    CALIFICADA,
    COMPLETADA;

    public boolean esSuspendible() {
        return this != COMPLETADA && this != SUSPENDIDA && this != RECHAZADA;
    }
}
```

### Badges Frontend

| Estado | Badge CSS | Color |
|--------|-----------|-------|
| CREADA | `badge-creada` | Amarillo |
| ENVIADA | `badge-enviada` | Azul |
| APROBADA | `badge-aprobada` | Verde |
| RECHAZADA | `badge-rechazada` | Rojo |
| SUSPENDIDA | `badge-suspendida` | Naranja |
| TUTORIA | `badge-tutoria` | Índigo |
| EVALUACION | `badge-evaluacion` | Púrpura |
| CALIFICADA | `badge-calificada` | Verde oscuro |
| COMPLETADA | `badge-completada` | Teal |

---

## Recursos Adicionales

- Swagger UI: `http://localhost:8090/swagger-ui.html` (springdoc-openapi 2.3.0)
- Backend: `Backendpresus/backend/backend-mod/README.md`

### Mapa de `docs/`

| Ruta | Contenido |
|------|-----------|
| `docs/00-planificacion/` | Planificación y cronograma |
| `docs/01-artefactos/` | Artículo IEEE del módulo, con sus copias `.pre-*.bak.docx` |
| `docs/02-metricas/` | Informes de calidad y métricas de producto |
| `docs/03-gestion/` | Protocolo de control de cambios (Pressman) |
| `docs/04-despliegue/` | Manual de despliegue y manual de usuario |
| `docs/05-cierre/` | Informe SUS y documento de cierre |
| `docs/diagramas/` | Los 9 diagramas: fuente `.puml` junto al `.png` generado |
| `docs/migraciones/` | Scripts de cambio de esquema, fechados |
| `docs/respaldos/` | Volcados `pg_dump` — **ignorado por git** |

Los diagramas se regeneran con PlantUML a partir del `.puml`; edita siempre la
fuente, nunca solo la imagen:

```bash
java -jar plantuml.jar -tpng -charset UTF-8 docs/diagramas/fig4_modelo_fisico.puml
```

Al cambiar el modelo de datos hay que actualizar el conceptual (fig. 2, notación
Chen, sin tipos ni claves), el lógico (fig. 3, claves con tipos genéricos), el
físico (fig. 4, tipos reales de PostgreSQL) y el de clases (fig. 6), y volver a
incrustarlos en el artículo IEEE. Ningún diagrama debe contener sentencias SQL.
