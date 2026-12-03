# Radio Jugoseo — Programas y Transmisiones

Microservicio Spring Boot 4.1.2, Java 17, JPA y MySQL. Administra la parrilla semanal, fichas de programas y simulación de emisiones. Puerto 8082, base `radiojugoseo_programas`.

## Instalación local

En una base nueva, ejecutar en MySQL Workbench con una cuenta administradora, en este orden:

1. `database/schema.sql`.
2. `database/migration_v2_catalogo.sql` (agrega información de fichas y horarios múltiples).
3. `USE radiojugoseo_programas;` y luego `database/migration_v3_emision_unica.sql` (índice que limita a una emisión activa).

Las migraciones se ejecutan una sola vez. Si la base existente ya está migrada, no repetirlas; respaldar antes de actualizar. Antes de v3, comprobar que no haya más de una emisión EN_VIVO. El backend usa `ddl-auto=none`. Estos scripts crean la estructura, no el catálogo original completo; en una instalación vacía, crear los programas y asignar locutores desde el panel administrativo del frontend. No reutilizar IDs de usuarios de otra base.

Configurar una cuenta MySQL `jugoseo_app`@`127.0.0.1` con contraseña propia o reutilizar la cuenta local ya creada para Usuarios:

```sql
GRANT SELECT, INSERT, UPDATE, DELETE ON radiojugoseo_programas.* TO 'jugoseo_app'@'127.0.0.1';
```

Configurar la contraseña `DB_PASSWORD` y la misma `JWT_SECRET` Base64 que utiliza Usuarios (al menos 32 bytes decodificados). No incluir secretos en Git.

```powershell
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Contrasena MySQL' -AsSecureString)).Password
$env:JWT_SECRET = [System.Net.NetworkCredential]::new('', (Read-Host 'Clave JWT compartida' -AsSecureString)).Password
.\mvnw.cmd spring-boot:run
```

## API REST

Swagger: http://localhost:8082/swagger-ui/index.html. OpenAPI: http://localhost:8082/v3/api-docs.

| Método | Ruta | Acceso |
|---|---|---|
| GET | `/api/v1/programas`, `/ahora`, `/{id}` (bajo la misma base) | Público |
| POST | `/api/v1/programas` | Administrador |
| PUT / DELETE | `/api/v1/programas/{id}` | Administrador |
| PUT | `/api/v1/programas/{id}/contenido` | Locutor asignado / Administrador |
| POST | `/api/v1/programas/{id}/transmisiones` | Locutor asignado / Administrador |
| GET | `/api/v1/transmisiones`, `/{id}` | Público |
| POST | `/api/v1/transmisiones/{id}/finalizar` | Locutor autorizado / Administrador |

Los programas admiten horarios semanales múltiples, horarios nocturnos y contenido editorial. El DTO acepta también los campos de horario simple por compatibilidad. Las transmisiones tienen estado EN_VIVO o FINALIZADA. Un proceso programado actualiza los oyentes simulados y el progreso (factor de velocidad predeterminado 60). La reproducción del audio real es independiente de esta simulación.

La seguridad valida firma HS256, vigencia, emisor `radiojugoseo-usuarios` y `tipo=acceso`. La revocación de cuentas no se consulta inmediatamente en este servicio.

## Testing

```powershell
.\mvnw.cmd clean verify
```

JUnit, Mockito, H2, Spring Security Test, pruebas HTTP y JaCoCo. Reportes en `target/site/jacoco` y `target/surefire-reports`. No requieren la base MySQL de uso normal.

Última ejecución validada: 50 pruebas aprobadas en 6 clases; instrucciones 90,95 %, ramas 69,57 %, líneas 92,92 %, métodos 93,33 %. La regresión final también comprobó inicio y fin de emisión con el frontend real.
