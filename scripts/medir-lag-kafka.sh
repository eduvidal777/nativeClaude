#!/usr/bin/env bash
set -euo pipefail

# Ejecutar en EC2-6 (mesatech-ec2-kafka) para inspeccionar asignaciones de particiones,
# CURRENT-OFFSET, LOG-END-OFFSET y LAG por partición y total por grupo.
BOOTSTRAP="localhost:9092"
CONSUMER_GROUPS=(
  "mesatech-solicitudes-creadas-group"
  "mesatech-solicitudes-estados-group"
  "mesatech-catalogo-prioridades-group"
)

echo "=== Medición UTC: $(date -u +"%Y-%m-%dT%H:%M:%SZ") ==="
for GRP in "${CONSUMER_GROUPS[@]}"; do
  echo ""
  echo "--- Grupo: ${GRP} ---"
  OUTPUT=$(docker exec mesatech-kafka /opt/kafka/bin/kafka-consumer-groups.sh \
    --bootstrap-server "${BOOTSTRAP}" \
    --describe --group "${GRP}" 2>/dev/null || true)
  echo "${OUTPUT}"
  TOTAL_LAG=$(echo "${OUTPUT}" | awk 'NR>2 && $6 ~ /^[0-9]+$/ {sum+=$6} END {print sum+0}')
  echo ">>> TOTAL LAG (${GRP}): ${TOTAL_LAG}"
done
