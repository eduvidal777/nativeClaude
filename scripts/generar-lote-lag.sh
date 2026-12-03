#!/usr/bin/env bash
set -euo pipefail

# Ejecutar en EC2-6 (mesatech-ec2-kafka) para generar un lote reproducible en mesatech.solicitudes.creadas
# y comparar tiempos de recuperación con concurrencia 1 vs concurrencia 3.
# Uso: ./generar-lote-lag.sh [cantidad_eventos] [prefijo_lote]
CANTIDAD="${1:-90}"
PREFIJO="${2:-lote1}"
TOPIC="mesatech.solicitudes.creadas"
BOOTSTRAP="localhost:9092"

TMP_FILE=$(mktemp)
trap 'rm -f "$TMP_FILE"' EXIT

NOW=$(date -u +"%Y-%m-%dT%H:%M:%SZ")
KEYS=(101 102 103 104 105 106 107 108 109 110 111 112 113 114 115 116 117 118)
PRIORIDADES=("ALTA" "MEDIA" "BAJA")

for ((i=1; i<=CANTIDAD; i++)); do
  KEY="${KEYS[$(( (i - 1) % ${#KEYS[@]} ))]}"
  PRIO="${PRIORIDADES[$(( (i - 1) % ${#PRIORIDADES[@]} ))]}"
  EVT_ID="evt-${PREFIJO}-$(printf '%04d' "$i")"
  PAYLOAD="{\"eventId\":\"${EVT_ID}\",\"tipoEvento\":\"SOLICITUD_CREADA\",\"fechaEvento\":\"${NOW}\",\"solicitudId\":${KEY},\"categoriaId\":1,\"prioridad\":\"${PRIO}\",\"estadoInicial\":\"CREADA\"}"
  echo "${KEY}:${PAYLOAD}" >> "$TMP_FILE"
done

echo "[$(date -u +"%Y-%m-%dT%H:%M:%SZ")] Publicando ${CANTIDAD} eventos (${PREFIJO}) en ${TOPIC}..."
docker exec -i mesatech-kafka /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server "${BOOTSTRAP}" \
  --topic "${TOPIC}" \
  --property "parse.key=true" \
  --property "key.separator=:" < "$TMP_FILE"

echo "[$(date -u +"%Y-%m-%dT%H:%M:%SZ")] Lote ${PREFIJO} (${CANTIDAD} eventos) publicado."
