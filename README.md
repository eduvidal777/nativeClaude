# MesaTech Cloud — DSY1107 (EP1 + EP2 + EP3)

Plataforma cloud de soporte tecnológico con **React + MSAL**, **Microsoft Entra ID**, **AWS API Gateway (HTTP API)**, **BFF Spring Security**, **MS Catálogo**, **MS Solicitudes**, **2 Amazon RDS MySQL**, **RabbitMQ (Docker Compose)** y **Apache Kafka 3.9 KRaft + UI for Apache Kafka (Docker)** desplegada en **6 instancias EC2 separadas**.

## Estructura del repositorio

- `mesatech-frontend/` — SPA React 18 + `@azure/msal-browser` / `@azure/msal-react` (EC2-1 + Nginx HTTPS)
- `mesatech-bff/` — Spring Boot 3.4.5 + Spring Security OAuth2 Resource Server JWT (EC2-2, puerto 8080)
- `ms-catalogo/` — Spring Boot 3.4.5 + MySQL RDS Catálogo + RabbitMQ Pub + Kafka Pub/Sub Tópico 3 (EC2-3, puerto 8081)
- `ms-solicitudes/` — Spring Boot 3.4.5 + MySQL RDS Solicitudes + RabbitMQ Sub + Kafka Pub/Sub Tópicos 1 y 2 (EC2-4, puerto 8082)
- `infra/rabbitmq/` — `compose.yaml`, `.env.example` y `setup-recursos.sh` (EC2-5)
- `infra/kafka/` — `compose.yaml` (KRaft), `.env.example`, `crear-topicos.sh` y `levantar-kafka-ui.sh` (EC2-6, puerto 9092 + UI 8090)
- `infra/nginx/` — Configuración Nginx + HTTPS (`sslip.io` + Certbot) para React en EC2-1
- `contratos/` — 6 archivos JSON (1 válido + 1 inválido por tópico de negocio)
- `sql/` — Scripts de inicialización y consultas de verificación para ambos RDS
- `scripts/` — Scripts de portabilidad Casa ↔ DUOC (`actualizar-ip-admin.ps1`), pruebas de validación y medición de Consumer Lag
- `pruebas_txt/` y `evidencias/capturas/` — Playbooks paso a paso (obligatorias/extras) y capturas reales de AWS, Kafka UI, RabbitMQ, Entra ID y RDS

## Compilación local

```powershell
# 1. Compilar los 3 servicios Spring Boot (Java 21)
cd ms-catalogo; .\mvnw.cmd clean package -DskipTests
cd ..\ms-solicitudes; .\mvnw.cmd clean package -DskipTests
cd ..\mesatech-bff; .\mvnw.cmd clean package -DskipTests

# 2. Compilar Frontend React (crear .env.production a partir de .env.example)
cd ..\mesatech-frontend
npm install
npm run build
```

## Orden de arranque y recuperación de servicios

1. **RDS Catálogo** y **RDS Solicitudes** (en estado `Available`).
2. **EC2-5 (RabbitMQ):** `cd ~/rabbitmq && docker compose up -d` (y `./setup-recursos.sh` la primera vez).
3. **EC2-6 (Kafka KRaft + UI for Apache Kafka):** `cd ~/kafka && docker compose up -d` (y `./crear-topicos.sh` + `./levantar-kafka-ui.sh` la primera vez; puerto `8090` restringido en `mesatech-sg-admin`).
4. **EC2-3 (`ms-catalogo`):** arrancar servicio `systemd` o `java -jar ms-catalogo-1.0.0.jar` con variables de entorno cargadas desde `.env`.
5. **EC2-4 (`ms-solicitudes`):** arrancar servicio `systemd` o `java -jar ms-solicitudes-1.0.0.jar` con variables de entorno cargadas desde `.env`.
6. **EC2-2 (`mesatech-bff`):** arrancar servicio `systemd` o `java -jar mesatech-bff-1.0.0.jar` con variables de entorno de Entra ID e IPs privadas de MS1 y MS2.
7. **EC2-1 (React + Nginx):** verificar `sudo systemctl status nginx` y abrir `https://<EIP-CON-GUIONES>.sslip.io/`.

## Cambio de PC o Wi-Fi (Casa ↔ DUOC)

1. Los servicios internos (BFF ↔ MS1/MS2 ↔ RDS/RabbitMQ/Kafka) usan IPs privadas y Security Groups entre sí: **no requieren cambios**.
2. React (`EC2-1`) y BFF (`EC2-2`) usan Elastic IP: **ni Entra ID ni API Gateway requieren cambios**.
3. Para habilitar SSH (`22`), RabbitMQ Management UI (`15672`) y UI for Apache Kafka (`8090`) desde otra red (Casa ↔ DUOC), ejecuta:
   ```powershell
   .\scripts\actualizar-ip-admin.ps1 -SecurityGroupId sg-TU_SG_ADMIN -Region us-east-1
   ```
   (o actualiza tu regla `/32` a "My IP" en la consola de AWS).

## Búsqueda operativa por `eventId` en logs

```bash
grep "evt-sol-creada-val-0001" ~/ms-solicitudes/logs/operacion-solicitudes.jsonl
grep "evt-prioridad-val-0001" ~/ms-catalogo/logs/operacion-catalogo.jsonl
```
