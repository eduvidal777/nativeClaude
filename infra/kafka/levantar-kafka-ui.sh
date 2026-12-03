#!/usr/bin/env bash
set -euo pipefail

# Ejecutar en EC2-6 (mesatech-ec2-kafka) después de levantar Apache Kafka KRaft.
# Toma KAFKA_PRIVATE_IP desde .env (si existe) o usa 172.31.30.106 por defecto.
if [ -f .env ]; then
  set -a
  source .env
  set +a
fi

KAFKA_HOST="${KAFKA_PRIVATE_IP:-172.31.30.106}"

echo "Desplegando UI for Apache Kafka (v0.7.2) apuntando a ${KAFKA_HOST}:9092..."
docker rm -f mesatech-kafka-ui >/dev/null 2>&1 || true

docker run -d --name mesatech-kafka-ui \
  --restart unless-stopped \
  --network host \
  -e KAFKA_CLUSTERS_0_NAME=MesaTech-KRaft \
  -e KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS="${KAFKA_HOST}:9092" \
  -e SERVER_PORT=8090 \
  -e JAVA_OPTS="-Xmx384m" \
  -e DYNAMIC_CONFIG_ENABLED=false \
  provectuslabs/kafka-ui:v0.7.2

echo "Esperando respuesta HTTP en http://localhost:8090..."
for i in $(seq 1 20); do
  CODE=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8090 || true)
  if [ "${CODE}" = "200" ] || [ "${CODE}" = "302" ]; then
    echo "UI for Apache Kafka operativo (HTTP ${CODE}) en puerto 8090 (restringido en mesatech-sg-admin)."
    exit 0
  fi
  sleep 2
done

echo "Contenedor lanzado; verifica logs con: docker logs mesatech-kafka-ui"
