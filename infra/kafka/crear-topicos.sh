#!/usr/bin/env bash
set -euo pipefail

# Ejecutar en EC2-6 (mesatech-ec2-kafka) después de `docker compose up -d`
BOOTSTRAP="localhost:9092"

TOPICS=(
  "mesatech.solicitudes.creadas"
  "mesatech.solicitudes.estado-cambiado"
  "mesatech.prioridades.renombradas"
  "mesatech.eventos.rechazados"
)

for TOPIC in "${TOPICS[@]}"; do
  echo "Creando tópico ${TOPIC} con exactamente 3 particiones..."
  docker exec mesatech-kafka /opt/kafka/bin/kafka-topics.sh \
    --bootstrap-server "${BOOTSTRAP}" \
    --create --if-not-exists \
    --topic "${TOPIC}" \
    --partitions 3 \
    --replication-factor 1
done

echo ""
echo "=== Verificación de topología (todos deben mostrar PartitionCount: 3) ==="
docker exec mesatech-kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server "${BOOTSTRAP}" \
  --describe
