# Guía Paso a Paso de Despliegue — MesaTech Cloud EP3 (6 EC2 + 2 RDS + API GW + Entra ID)

Esta guía está optimizada para **AWS Academy Learner Lab (`us-east-1`, \$50 de saldo)**, **Azure for Students (Microsoft Entra ID)** y **portabilidad Casa ↔ DUOC**.

---

## Fase 0 — Microsoft Entra ID (Azure Portal)

1. **Tenant ID:** Entra ID → Overview → copia tu `Directory (tenant) ID`.
2. **App Registration 1 (API protegida — `MesaTech-API`):**
   - Expose an API → Set Application ID URI: `api://<API_CLIENT_ID>`
   - Add a scope: `access_as_user` (Enabled, Admins and users).
   - App roles → crear exactamente estos 3 roles (Allowed member types: Users/Groups):
     - Value: `ROLE_CLIENTE` (Display name: Cliente)
     - Value: `ROLE_OPERADOR` (Display name: Operador)
     - Value: `ROLE_ADMINISTRADOR` (Display name: Administrador)
   - Token configuration / Manifest: verificar `"requestedAccessTokenVersion": 2` en `api` para que emita tokens JWT v2 (`https://login.microsoftonline.com/<TENANT_ID>/v2.0`).
3. **App Registration 2 (Frontend SPA — `MesaTech-SPA`):**
   - Authentication → Add a platform → **Single-page application (SPA)**:
     - `http://localhost:3000/` (pruebas locales)
     - `https://<EIP_REACT_CON_GUIONES>.sslip.io/` (producción en EC2-1 — se agrega apenas asignes la Elastic IP de EC2-1)
   - API permissions → Add a permission → My APIs → `MesaTech-API` → marcar `access_as_user` → **Grant admin consent**.
4. **Usuarios y asignación de roles:**
   - Enterprise Applications → `MesaTech-API` → Users and groups → asignar tus 3 usuarios de prueba (`cliente@...`, `operador@...`, `admin@...`) con sus respectivos roles (`ROLE_CLIENTE`, `ROLE_OPERADOR`, `ROLE_ADMINISTRADOR`).

---

## Fase 1 — Security Groups en AWS (`us-east-1`, VPC por defecto)

Crear **7 Security Groups** con principio de mínimo privilegio (NUNCA `0.0.0.0/0` en RDS, RabbitMQ 5672/15672, Kafka 9092 ni SSH 22):

1. `mesatech-sg-admin` (regla administrativa para SSH y RabbitMQ UI):
   - Inbound TCP `22` → **My IP (`/32`)**
   - Inbound TCP `15672` → **My IP (`/32`)**
   - *(Al llegar al DUOC solo actualizas este SG con `.\scripts\actualizar-ip-admin.ps1 -SecurityGroupId <SG_ADMIN_ID>` o cambiando a "My IP" en AWS Console)*
2. `mesatech-sg-react` (para EC2-1):
   - Inbound TCP `80` → `0.0.0.0/0` (Let's Encrypt + redirección a HTTPS)
   - Inbound TCP `443` → `0.0.0.0/0` (HTTPS React SPA)
3. `mesatech-sg-bff` (para EC2-2):
   - Inbound TCP `8080` → `0.0.0.0/0` *(requerido porque AWS HTTP API Gateway sin VPC Link llama al endpoint público del BFF; toda petición es validada nuevamente por Spring Security JWT)*
4. `mesatech-sg-catalogo` (para EC2-3):
   - Inbound TCP `8081` → Source: **`mesatech-sg-bff`**
5. `mesatech-sg-solicitudes` (para EC2-4):
   - Inbound TCP `8082` → Source: **`mesatech-sg-bff`**
6. `mesatech-sg-rabbitmq` (para EC2-5):
   - Inbound TCP `5672` → Source: **`mesatech-sg-catalogo`** y **`mesatech-sg-solicitudes`**
   - *(Adjuntar también `mesatech-sg-admin` a EC2-5 para 22 y 15672)*
7. `mesatech-sg-kafka` (para EC2-6):
   - Inbound TCP `9092` → Source: **`mesatech-sg-catalogo`** y **`mesatech-sg-solicitudes`**
8. `mesatech-sg-rds-catalogo` (para RDS-1):
   - Inbound TCP `3306` → Source: **`mesatech-sg-catalogo`**
9. `mesatech-sg-rds-solicitudes` (para RDS-2):
   - Inbound TCP `3306` → Source: **`mesatech-sg-solicitudes`**

---

## Fase 2 — Crear las 2 instancias Amazon RDS (MySQL 8)

Crear 2 instancias **separadas** (NO dos esquemas en una misma instancia):
- **RDS-1 (`mesatech-rds-catalogo`):** MySQL 8, `db.t3.micro`, 20 GB gp2/gp3, Single-AZ, **Public access: No**, VPC Security Group: `mesatech-sg-rds-catalogo`.
- **RDS-2 (`mesatech-rds-solicitudes`):** MySQL 8, `db.t3.micro`, 20 GB gp2/gp3, Single-AZ, **Public access: No**, VPC Security Group: `mesatech-sg-rds-solicitudes`.

---

## Fase 3 — Crear las 6 instancias EC2 (Ubuntu 24.04 LTS) + 2 Elastic IPs

Crear un Key Pair `mesatech-key.pem` y lanzar **6 EC2 Ubuntu 24.04 LTS** (a todas se les adjunta su SG específico + `mesatech-sg-admin` para SSH):

| # | Nombre EC2 | Tipo | Security Groups | Elastic IP |
|---|---|---|---|---|
| 1 | `mesatech-ec2-react` | `t3.micro` | `mesatech-sg-react` + `mesatech-sg-admin` | **Sí (`EIP_REACT`)** |
| 2 | `mesatech-ec2-bff` | `t3.small` | `mesatech-sg-bff` + `mesatech-sg-admin` | **Sí (`EIP_BFF`)** |
| 3 | `mesatech-ec2-catalogo` | `t3.small` | `mesatech-sg-catalogo` + `mesatech-sg-admin` | No (usa IP privada) |
| 4 | `mesatech-ec2-solicitudes` | `t3.small` | `mesatech-sg-solicitudes` + `mesatech-sg-admin` | No (usa IP privada) |
| 5 | `mesatech-ec2-rabbitmq` | `t3.small` | `mesatech-sg-rabbitmq` + `mesatech-sg-admin` | No (usa IP privada) |
| 6 | `mesatech-ec2-kafka` | `t3.medium` | `mesatech-sg-kafka` + `mesatech-sg-admin` | No (usa IP privada) |

> **Anota en una hoja/bloque:**
> - `EIP_REACT` (y su dominio gratis `https://<A-B-C-D>.sslip.io`)
> - `EIP_BFF`
> - `PRIV_CATALOGO` (IP privada de EC2-3)
> - `PRIV_SOLICITUDES` (IP privada de EC2-4)
> - `PRIV_RABBITMQ` (IP privada de EC2-5)
> - `PRIV_KAFKA` (IP privada de EC2-6)
> - `RDS_CATALOGO_ENDPOINT` y `RDS_SOLICITUDES_ENDPOINT`

---

## Fase 4 — Instalar Docker Engine + Compose en EC2-5 (RabbitMQ) y EC2-6 (Kafka)

Ejecutar en **EC2-5** y en **EC2-6**:

```bash
sudo apt update && sudo apt install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker
sudo usermod -aG docker $USER
newgrp docker
docker --version && docker compose version
```

### En EC2-5 (`mesatech-ec2-rabbitmq`):
1. Copiar `infra/rabbitmq/compose.yaml`, `.env.example` y `setup-recursos.sh` a `~/rabbitmq/`.
2. `cd ~/rabbitmq && cp .env.example .env && nano .env` (poner contraseñas seguras).
3. `docker compose config --quiet && docker compose pull && docker compose up -d`
4. `docker compose ps && docker exec mesatech-rabbitmq rabbitmq-diagnostics ping`
5. `chmod +x setup-recursos.sh && ./setup-recursos.sh`

### En EC2-6 (`mesatech-ec2-kafka`):
1. Copiar `infra/kafka/compose.yaml`, `.env.example`, `crear-topicos.sh`, `contratos/` y `scripts/*.sh` a `~/kafka/`.
2. Generar Cluster ID: `docker run --rm apache/kafka:3.9.0 /opt/kafka/bin/kafka-storage.sh random-uuid`
3. `cd ~/kafka && cp .env.example .env && nano .env` (poner `KAFKA_PRIVATE_IP=<PRIV_KAFKA>` y `KAFKA_CLUSTER_ID=<UUID>`).
4. `docker compose config --quiet && docker compose pull && docker compose up -d`
5. `chmod +x crear-topicos.sh && ./crear-topicos.sh`

---

## Fase 5 — Inicializar RDS y desplegar los 3 servicios Spring Boot (EC2-2, EC2-3, EC2-4)

En **EC2-2**, **EC2-3** y **EC2-4**, instalar Java 21 (y `mysql-client` en EC2-3 y EC2-4):

```bash
sudo apt update && sudo apt install -y openjdk-21-jre-headless mysql-client
```

1. **Desde EC2-3**, conectar a `RDS_CATALOGO_ENDPOINT` y ejecutar `sql/rds-catalogo-init.sql` (cambiando la contraseña).
2. **Desde EC2-4**, conectar a `RDS_SOLICITUDES_ENDPOINT` y ejecutar `sql/rds-solicitudes-init.sql` (cambiando la contraseña).
3. Subir los JARs compilados por SCP:
   - `ms-catalogo/target/ms-catalogo-1.0.0.jar` → EC2-3 (`~/app/`)
   - `ms-solicitudes/target/ms-solicitudes-1.0.0.jar` → EC2-4 (`~/app/`)
   - `mesatech-bff/target/mesatech-bff-1.0.0.jar` → EC2-2 (`~/app/`)
4. Crear en cada EC2 un archivo `~/app/.env` (permisos `chmod 600 .env`) con las variables de entorno y arrancar con `set -a; source .env; set +a; nohup java -jar ... > app.out 2>&1 &` (o servicio `systemd`).

---

## Fase 6 — AWS API Gateway (HTTP API)

1. API Gateway → Create API → **HTTP API** (`mesatech-http-api`).
2. **Integrations:** HTTP URI hacia `http://<EIP_BFF>:8080/{proxy}` (o rutas explícitas `/v1/{proxy+}` y `/v2/{proxy+}`).
3. **Authorization (JWT Authorizer):**
   - Identity source: `$request.header.Authorization`
   - Issuer URL: `https://login.microsoftonline.com/<TENANT_ID>/v2.0`
   - Audience: `api://<API_CLIENT_ID>` y `<API_CLIENT_ID>`
   - Adjuntar el JWT Authorizer a todas las rutas `/v1/{proxy+}` y `/v2/{proxy+}`.
4. **CORS:**
   - Access-Control-Allow-Origin: `https://<EIP_REACT_CON_GUIONES>.sslip.io` y `http://localhost:3000`
   - Access-Control-Allow-Headers: `Authorization`, `Content-Type`, `Accept`
   - Access-Control-Allow-Methods: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`

---

## Fase 7 — Desplegar Frontend React + HTTPS en EC2-1 (`mesatech-ec2-react`)

1. En tu PC local, crea `mesatech-frontend/.env.production` con `REACT_APP_ENTRA_CLIENT_ID`, `REACT_APP_ENTRA_TENANT_ID`, `REACT_APP_API_SCOPE` y `REACT_APP_API_BASE_URL` (la Invoke URL de tu API Gateway).
2. Ejecuta `npm run build` y sube la carpeta `build/` a EC2-1 en `/var/www/mesatech-frontend`.
3. En EC2-1:
   ```bash
   sudo apt update && sudo apt install -y nginx certbot python3-certbot-nginx
   sudo cp mesatech-react.conf /etc/nginx/sites-available/mesatech-react
   sudo ln -sf /etc/nginx/sites-available/mesatech-react /etc/nginx/sites-enabled/mesatech-react
   sudo rm -f /etc/nginx/sites-enabled/default
   sudo nginx -t && sudo systemctl reload nginx
   sudo certbot --nginx -d <EIP_REACT_CON_GUIONES>.sslip.io --non-interactive --agree-tos -m tu_correo@duocuc.cl --redirect
   ```
4. Verifica abriendo `https://<EIP_REACT_CON_GUIONES>.sslip.io/` desde cualquier PC o celular.
