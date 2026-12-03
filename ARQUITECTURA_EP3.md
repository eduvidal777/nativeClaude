# MesaTech Cloud — Arquitectura y Diseño EP3 (DSY1107)

## 1. Visión general de la infraestructura (6 EC2 + 2 RDS + API Gateway + Entra ID)

Cumple estrictamente el requerimiento de **mínimo 6 instancias EC2**, **2 instancias Amazon RDS exclusivas**, **AWS API Gateway (HTTP API)** y **Microsoft Entra ID**:

| Componente | Instancia / Servicio | SO / Runtime | Tamaño sugerido (AWS Learner Lab) | Puerto(s) | Acceso / Red |
|---|---|---|---|---|---|
| Frontend SPA | **EC2-1** `mesatech-ec2-react` | Ubuntu 24.04 + Nginx + React + MSAL | `t3.micro` + **Elastic IP** | 80 / 443 (HTTPS via `sslip.io` + Let's Encrypt) | Público 80/443; SSH 22 solo IP admin `/32` |
| API Manager | **AWS API Gateway** (HTTP API) | Gestionado AWS | N/A | 443 | Público; JWT Authorizer Entra ID + CORS; integra hacia `EC2-2` |
| BFF | **EC2-2** `mesatech-ec2-bff` | Ubuntu 24.04 + Java 21 + Spring Boot | `t3.small` + **Elastic IP** | 8080 | 8080 desde API Gateway; saliente a `EC2-3:8081` y `EC2-4:8082` por **IP privada**; SSH 22 `/32` |
| MS1 Catálogo | **EC2-3** `mesatech-ec2-catalogo` | Ubuntu 24.04 + Java 21 + Spring Boot | `t3.small` | 8081 | 8081 solo desde SG de `EC2-2`; saliente a `RDS Catálogo:3306`, `EC2-5:5672`, `EC2-6:9092`; SSH 22 `/32` |
| MS2 Solicitudes | **EC2-4** `mesatech-ec2-solicitudes` | Ubuntu 24.04 + Java 21 + Spring Boot | `t3.small` | 8082 | 8082 solo desde SG de `EC2-2`; saliente a `RDS Solicitudes:3306`, `EC2-5:5672`, `EC2-6:9092`; SSH 22 `/32` |
| Broker RabbitMQ | **EC2-5** `mesatech-ec2-rabbitmq` | Ubuntu 24.04 + Docker Engine + Compose | `t3.small` | 5672 (AMQP), 15672 (UI) | 5672 solo desde SGs de `EC2-3` y `EC2-4` (IP privada); 15672 y 22 solo IP admin `/32` |
| Broker Kafka | **EC2-6** `mesatech-ec2-kafka` | Ubuntu 24.04 + Docker Engine + Compose (KRaft) | `t3.medium` | 9092 (Kafka) | 9092 solo desde SGs de `EC2-3` y `EC2-4` (IP privada); 22 solo IP admin `/32` |
| BD Catálogo | **RDS-1** `mesatech-rds-catalogo` | Amazon RDS MySQL 8 | `db.t3.micro` (Single-AZ, sin acceso público) | 3306 | 3306 solo desde SG de `EC2-3` |
| BD Solicitudes | **RDS-2** `mesatech-rds-solicitudes` | Amazon RDS MySQL 8 | `db.t3.micro` (Single-AZ, sin acceso público) | 3306 | 3306 solo desde SG de `EC2-4` |

### Portabilidad entre PCs y Wi-Fi (Casa ↔ DUOC)
- Toda la comunicación interna (`BFF → MS1/MS2`, `MS1/MS2 → RDS`, `MS1/MS2 → RabbitMQ`, `MS1/MS2 → Kafka`) usa **IPs privadas de la VPC** y **reglas entre Security Groups**: nunca se rompe al cambiar de PC ni de Wi-Fi.
- `EC2-1 (React)` y `EC2-2 (BFF)` usan **Elastic IP**, de modo que al detener/reiniciar el Learner Lab ni la URL HTTPS de React (ni la Redirect URI de Entra ID) ni la integración de API Gateway cambian.
- Al llegar al DUOC (nueva IP pública Wi-Fi), solo se actualiza la regla `/32` del Security Group administrativo (`mesatech-sg-admin`) con el script `scripts/actualizar-ip-admin.ps1` (o 2 clics en AWS Console) para SSH (22) y RabbitMQ UI (15672).

---

## 2. Topología de Mensajería

### 2.1 RabbitMQ (Continuidad EP2 — Categorías)
- **Virtual Host:** `mesatech`
- **Usuarios (sin privilegios admin):**
  - `mesatech_catalogo_pub` (permisos `^$` configure, `^catalogo\.exchange$` write, `^$` read)
  - `mesatech_solicitudes_sub` (permisos `^$` configure, `^$` write, `^solicitudes\.catalogo\.queue$` read)
- **Exchange:** `catalogo.exchange` (type `direct`, durable `true`, auto-delete `false`)
- **Queue:** `solicitudes.catalogo.queue` (type `classic`, durable `true`, auto-delete `false`)
- **Binding:** `catalogo.exchange` → `solicitudes.catalogo.queue` con routing key `categoria.creada`
- **Contrato JSON (`CategoriaCreadaEvent`):**
  ```json
  {
    "eventId": "uuid",
    "tipoEvento": "CATEGORIA_CREADA",
    "fechaEvento": "2026-11-28T19:00:00Z",
    "categoriaId": 10,
    "nombre": "Redes y Conectividad"
  }
  ```

### 2.2 Apache Kafka (EP3 — 3 Tópicos de negocio + 1 DLT auxiliar, TODOS con 3 particiones exactas)

| Tópico | Particiones | Productor | Consumidor (Grupo) | Key de particionamiento | Regla de negocio en Service | Tabla destino en RDS |
|---|---|---|---|---|---|---|
| `mesatech.solicitudes.creadas` | **3** | `ms-solicitudes` (al crear solicitud) | `ms-solicitudes` (`mesatech-solicitudes-creadas-group`) | `solicitudId` (ej. `"101"`) | Prioridad `ALTA` → `ATENCION_PREFERENTE`; otras válidas → `ATENCION_NORMAL` | `seguimiento_solicitud` (`RDS Solicitudes`) |
| `mesatech.solicitudes.estado-cambiado` | **3** | `ms-solicitudes` (al cambiar estado) | `ms-solicitudes` (`mesatech-solicitudes-estados-group`) | `solicitudId` (ej. `"101"`) | `estadoNuevo` en `{RESUELTA, CERRADA}` → `SALIO_DE_ATENCION`; otros cambios válidos → `EN_SEGUIMIENTO` (guarda `estadoAnterior` y `estadoNuevo`) | `historial_estado_solicitud` (`RDS Solicitudes`) |
| `mesatech.prioridades.renombradas` | **3** | `ms-catalogo` (al renombrar prioridad) | `ms-catalogo` (`mesatech-catalogo-prioridades-group`) | `prioridadId` (ej. `"1"`) | Si solo cambia mayúsculas/espacios (`nombreAnterior` vs `nombreNuevo` normalizados iguales) → `CORRECCION_FORMATO`; si cambia texto real → `REQUIERE_REVISION_CATALOGO` | `auditoria_cambio_prioridad` (`RDS Catálogo`) |
| `mesatech.eventos.rechazados` | **3** | `ms-solicitudes` y `ms-catalogo` (DLT de rechazos de validación) | Auditoría / producción | Misma `key` del evento rechazado | Registro de destino de rechazo con tópico origen, partición, offset, `eventId`, campo y motivo | N/A (tópico DLT + `operacion.jsonl`) |

### 2.3 Estrategia de Validación, Reintentos y Rechazos
- **Validación DTO tipado:** cada `@KafkaListener` recibe el DTO tipado (`SolicitudCreadaEvent`, `SolicitudEstadoCambiadoEvent`, `PrioridadRenombradaEvent`) y ejecuta `jakarta.validation.Validator` antes de invocar al `@Service`.
- **Datos inválidos (error no recuperable):** NO se reintenta y NO se persiste en tablas de negocio; se registra en `operacion.jsonl` con `result: "REJECTED"`, `field` y `reason`, y se envía al tópico auxiliar `mesatech.eventos.rechazados` (3 particiones), permitiendo que el offset avance y el siguiente evento válido con la misma key se procese sin bloqueo.
- **Fallos transitorios (ej. desconexión temporal de RDS):** `DefaultErrorHandler` con backoff fijo acotado (`3` reintentos, intervalo `1000 ms`) antes de derivar al manejador de recuperación/rechazo.

### 2.4 Versionamiento API (EP1/EP2/EP3)
- **`/v1/solicitudes`** y **`/v1/solicitudes/mias`**: retornan la lista de solicitudes (`List<SolicitudDto>`).
- **`/v2/solicitudes`** y **`/v2/solicitudes/mias`**: extienden el contrato sin romper `v1`, retornando un objeto enriquecido `{ apiVersion: "v2", generatedAtUtc, total, resumenPorEstado, atencionPreferenteCount, solicitudes: [...] }`.
- **Roles Microsoft Entra ID:**
  - `ROLE_CLIENTE`: crear solicitudes, ver sus propias solicitudes (`/v1/solicitudes/mias`, `/v2/solicitudes/mias`), consultar catálogo y categorías locales.
  - `ROLE_OPERADOR`: ver todas las solicitudes (`/v1/solicitudes`, `/v2/solicitudes`), cambiar estados (`PATCH /v1/solicitudes/{id}/estado`), ver seguimiento e historial de estados, consultar catálogo.
  - `ROLE_ADMINISTRADOR`: acceso completo incluyendo CRUD de categorías y prioridades (`/v1/catalogo/...`), renombrar prioridades y auditoría de prioridades.
