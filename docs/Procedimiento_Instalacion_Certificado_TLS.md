# Procedimiento de instalación del certificado TLS 1.3

**Sistema:** Web de Gestión de Pre-Sustentaciones de Titulación II (UTEQ)
**Requisito que cubre:** RNF Seguridad › Confidencialidad — *Cifrado en tránsito TLS 1.3*
**Fecha:** 22 de agosto de 2026

---

## 1. Por qué existe este documento

El artículo del módulo declara TLS 1.3 como métrica del requisito no funcional de
confidencialidad, pero el repositorio no contenía ninguna propiedad `server.ssl.*`
ni certificado alguno: la aplicación servía HTTP plano en el puerto 8080.

Se revisó si el entorno de despliegue previsto contemplaba un proxy inverso que
terminara TLS por delante de la aplicación. **No lo contempla:**

| Comprobación | Resultado |
|---|---|
| Archivos `nginx`/`apache`/`Dockerfile`/`docker-compose` en el repositorio | No existen |
| Certificados (`.pem`, `.p12`, `.jks`) en el repositorio | No existen |
| Mención de proxy inverso en los artefactos de `docs/` | Ninguna |
| Despliegue previsto según el informe SIG | «Servidor privado virtual Linux, 4 GB de memoria» |

Al no haber un proxy documentado, la aplicación debe terminar TLS por sí misma.
Para ello se añadió el perfil `application-prod.properties`, que **no altera el
perfil de desarrollo**.

> Si la Dirección de TI de la UTEQ confirma que sí existe un proxy inverso
> institucional que termina TLS, este perfil no debe activarse; en su lugar debe
> corregirse el texto del artefacto para atribuir el requisito a la
> infraestructura y no al módulo. Esa corrección alternativa está redactada en el
> informe de reconciliación.

---

## 2. Requisitos previos

- Java 17 (incluye `keytool`).
- Acceso `sudo` al servidor de despliegue.
- Un nombre de dominio institucional resuelto por DNS hacia el servidor
  (por ejemplo `presustentaciones.uteq.edu.ec`).
- Puerto 443 (o el que se decida) abierto en el cortafuegos.

---

## 3. Obtención del certificado

### Opción A — Certificado institucional emitido por la UTEQ (recomendada)

1. Solicitar a la Dirección de TI el certificado del dominio y su clave privada.
2. Recibir los archivos, típicamente `certificado.crt`, `clave.key` y la cadena
   intermedia `ca-bundle.crt`.
3. Convertirlos al formato PKCS#12 que consume Spring Boot:

   ```bash
   openssl pkcs12 -export \
     -in certificado.crt \
     -inkey clave.key \
     -certfile ca-bundle.crt \
     -name presustentaciones \
     -out keystore.p12
   ```

   `openssl` pedirá una contraseña para el almacén. Anótela: será el valor de
   `TLS_KEYSTORE_PASSWORD`.

### Opción B — Let's Encrypt (si la UTEQ no emite el certificado)

```bash
sudo apt install certbot
sudo certbot certonly --standalone -d presustentaciones.uteq.edu.ec

sudo openssl pkcs12 -export \
  -in  /etc/letsencrypt/live/presustentaciones.uteq.edu.ec/fullchain.pem \
  -inkey /etc/letsencrypt/live/presustentaciones.uteq.edu.ec/privkey.pem \
  -name presustentaciones \
  -out keystore.p12
```

Los certificados de Let's Encrypt caducan a los 90 días. Programe la renovación
y la reconversión a PKCS#12 (véase la sección 7).

### Opción C — Certificado autofirmado (solo para preproducción)

**No usar en producción**: los navegadores mostrarán una advertencia de seguridad.

```bash
keytool -genkeypair -alias presustentaciones \
  -keyalg RSA -keysize 4096 -validity 365 \
  -storetype PKCS12 -keystore keystore.p12 \
  -dname "CN=presustentaciones.uteq.edu.ec, OU=FCC, O=UTEQ, L=Quevedo, C=EC"
```

---

## 4. Instalación en el servidor

```bash
# Directorio protegido, fuera del árbol de la aplicación
sudo mkdir -p /etc/presustentaciones
sudo mv keystore.p12 /etc/presustentaciones/

# Solo el usuario que ejecuta la aplicación puede leer la clave privada
sudo chown presustentaciones:presustentaciones /etc/presustentaciones/keystore.p12
sudo chmod 400 /etc/presustentaciones/keystore.p12
```

> El almacén **nunca** debe versionarse en Git. Verifique que
> `/etc/presustentaciones/` queda fuera del repositorio.

---

## 5. Variables de entorno

El perfil de producción no contiene ningún secreto: los lee del entorno.

| Variable | Obligatoria | Descripción |
|---|---|---|
| `TLS_KEYSTORE_PATH` | Sí | Ruta al almacén, con prefijo `file:` (p. ej. `file:/etc/presustentaciones/keystore.p12`) |
| `TLS_KEYSTORE_PASSWORD` | Sí | Contraseña del almacén PKCS#12 |
| `TLS_KEY_ALIAS` | No | Alias de la clave; por defecto `presustentaciones` |
| `SERVER_PORT` | No | Puerto HTTPS; por defecto `8443` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Sí | Conexión a PostgreSQL |
| `UPLOAD_DIR` | No | Directorio de anteproyectos; por defecto `/var/lib/presustentaciones/anteproyectos` |

Ejemplo de unidad `systemd` (`/etc/systemd/system/presustentaciones.service`):

```ini
[Unit]
Description=Pre-Sustentaciones UTEQ
After=network.target postgresql.service

[Service]
User=presustentaciones
Environment=SPRING_PROFILES_ACTIVE=prod
Environment=TLS_KEYSTORE_PATH=file:/etc/presustentaciones/keystore.p12
EnvironmentFile=/etc/presustentaciones/secretos.env
ExecStart=/usr/bin/java -jar /opt/presustentaciones/presustentaciones.jar
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

`secretos.env` contiene `TLS_KEYSTORE_PASSWORD`, `DB_PASSWORD` y `JWT_SECRET`,
con permisos `chmod 400`.

---

## 6. Arranque y verificación

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now presustentaciones
```

Verificar que **solo** se negocia TLS 1.3:

```bash
# Debe conectar correctamente
openssl s_client -connect presustentaciones.uteq.edu.ec:8443 -tls1_3 </dev/null

# Debe FALLAR: TLS 1.2 está deshabilitado
openssl s_client -connect presustentaciones.uteq.edu.ec:8443 -tls1_2 </dev/null
```

En la salida de la primera orden debe leerse `Protocol : TLSv1.3` y una suite
`TLS_AES_256_GCM_SHA384`, `TLS_AES_128_GCM_SHA256` o `TLS_CHACHA20_POLY1305_SHA256`.

Comprobación funcional:

```bash
curl -v https://presustentaciones.uteq.edu.ec:8443/actuator/health
```

---

## 7. Renovación del certificado

| Origen | Vigencia | Acción |
|---|---|---|
| Institucional UTEQ | Según emisión (habitualmente 1–2 años) | Repetir secciones 3.A y 4 antes del vencimiento |
| Let's Encrypt | 90 días | `certbot renew` + reconversión a PKCS#12 + reinicio del servicio |
| Autofirmado | 365 días | Solo preproducción |

Guion de renovación para Let's Encrypt (`/etc/cron.monthly/renovar-tls`):

```bash
#!/bin/bash
set -e
certbot renew --quiet
openssl pkcs12 -export \
  -in  /etc/letsencrypt/live/presustentaciones.uteq.edu.ec/fullchain.pem \
  -inkey /etc/letsencrypt/live/presustentaciones.uteq.edu.ec/privkey.pem \
  -name presustentaciones \
  -passout env:TLS_KEYSTORE_PASSWORD \
  -out /etc/presustentaciones/keystore.p12
chown presustentaciones:presustentaciones /etc/presustentaciones/keystore.p12
chmod 400 /etc/presustentaciones/keystore.p12
systemctl restart presustentaciones
```

---

## 8. Ajuste necesario en el frontend

Los servicios Angular del módulo apuntan a `http://localhost:8080`. Antes de
desplegar en producción deben pasar a la URL HTTPS mediante
`src/environments/environment.prod.ts`, en lugar de tener la URL escrita en cada
servicio. Esta externalización está pendiente y se reporta como tal: el informe
de calidad ya la había señalado (índice de configuración externalizada del 37,5 %).

---

## 9. Estado de la verificación

| Elemento | Estado |
|---|---|
| Perfil `application-prod.properties` con TLS 1.3 | Creado y versionado |
| Perfil de desarrollo intacto (HTTP 8080) | Verificado |
| Procedimiento de certificado documentado | Este documento |
| Negociación TLS 1.3 verificada contra un servidor real | **No verificable**: requiere un certificado emitido y un servidor de despliegue, ninguno de los cuales existe en el entorno actual |
