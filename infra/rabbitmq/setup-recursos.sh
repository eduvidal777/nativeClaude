#!/usr/bin/env bash
set -euo pipefail

# Ejecutar en EC2-5 después de levantar RabbitMQ con `docker compose up -d`
# Lee las credenciales desde el archivo .env local (fuera del repositorio)
if [ ! -f .env ]; then
  echo "ERROR: Falta archivo .env (copiar desde .env.example y completar contraseñas)"
  exit 1
fi
set -a
source .env
set +a

echo "1) Creando virtual host 'mesatech'..."
docker exec mesatech-rabbitmq rabbitmqctl add_vhost mesatech || true
docker exec mesatech-rabbitmq rabbitmqctl set_permissions -p mesatech "${RABBITMQ_ADMIN_USER}" ".*" ".*" ".*"

echo "2) Creando usuarios de aplicación sin privilegios administrativos..."
docker exec mesatech-rabbitmq rabbitmqctl add_user "${RABBITMQ_PUB_USER}" "${RABBITMQ_PUB_PASS}" || true
docker exec mesatech-rabbitmq rabbitmqctl set_user_tags "${RABBITMQ_PUB_USER}" ""
docker exec mesatech-rabbitmq rabbitmqctl set_permissions -p mesatech "${RABBITMQ_PUB_USER}" "^$" "^catalogo\\.exchange$" "^$"

docker exec mesatech-rabbitmq rabbitmqctl add_user "${RABBITMQ_SUB_USER}" "${RABBITMQ_SUB_PASS}" || true
docker exec mesatech-rabbitmq rabbitmqctl set_user_tags "${RABBITMQ_SUB_USER}" ""
docker exec mesatech-rabbitmq rabbitmqctl set_permissions -p mesatech "${RABBITMQ_SUB_USER}" "^$" "^$" "^solicitudes\\.catalogo\\.queue$"

echo "3) Creando exchange durable, cola durable y binding vía Management HTTP API..."
AUTH="${RABBITMQ_ADMIN_USER}:${RABBITMQ_ADMIN_PASS}"
BASE="http://127.0.0.1:15672/api"

curl -sS -u "${AUTH}" -H "content-type:application/json" -X PUT \
  "${BASE}/exchanges/mesatech/catalogo.exchange" \
  -d '{"type":"direct","durable":true,"auto_delete":false,"internal":false,"arguments":{}}'

curl -sS -u "${AUTH}" -H "content-type:application/json" -X PUT \
  "${BASE}/queues/mesatech/solicitudes.catalogo.queue" \
  -d '{"durable":true,"auto_delete":false,"arguments":{"x-queue-type":"classic"}}'

curl -sS -u "${AUTH}" -H "content-type:application/json" -X POST \
  "${BASE}/bindings/mesatech/e/catalogo.exchange/q/solicitudes.catalogo.queue" \
  -d '{"routing_key":"categoria.creada","arguments":{}}'

echo ""
echo "4) Verificación de recursos creados:"
docker exec mesatech-rabbitmq rabbitmqctl list_vhosts
docker exec mesatech-rabbitmq rabbitmqctl list_permissions -p mesatech
docker exec mesatech-rabbitmq rabbitmqctl list_exchanges -p mesatech name type durable
docker exec mesatech-rabbitmq rabbitmqctl list_queues -p mesatech name durable messages
docker exec mesatech-rabbitmq rabbitmqctl list_bindings -p mesatech
