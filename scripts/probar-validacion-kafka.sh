#!/usr/bin/env bash
set -euo pipefail

# Ejecutar en EC2-6 (mesatech-ec2-kafka) desde la carpeta que contiene ../contratos/
# Envía el JSON inválido y luego el válido con la MISMA KEY por cada uno de los 3 tópicos.
BOOTSTRAP="localhost:9092"
CONTRATOS_DIR="${1:-../contratos}"

enviar_con_key() {
  local topic="$1"
  local key="$2"
  local file="$3"
  local compact
  compact=$(tr -d '\r\n' < "${file}")
  echo "${key}:${compact}" | docker exec -i mesatech-kafka /opt/kafka/bin/kafka-console-producer.sh \
    --bootstrap-server "${BOOTSTRAP}" \
    --topic "${topic}" \
    --property "parse.key=true" \
    --property "key.separator=:"
  echo "  -> Enviado ${file} a ${topic} con key=${key}"
}

echo "=== 1) Tópico mesatech.solicitudes.creadas (key=9001) ==="
enviar_con_key "mesatech.solicitudes.creadas" "9001" "${CONTRATOS_DIR}/solicitud-creada-invalido.json"
enviar_con_key "mesatech.solicitudes.creadas" "9001" "${CONTRATOS_DIR}/solicitud-creada-valido.json"

echo "=== 2) Tópico mesatech.solicitudes.estado-cambiado (key=9001) ==="
enviar_con_key "mesatech.solicitudes.estado-cambiado" "9001" "${CONTRATOS_DIR}/estado-cambiado-invalido.json"
enviar_con_key "mesatech.solicitudes.estado-cambiado" "9001" "${CONTRATOS_DIR}/estado-cambiado-valido.json"

echo "=== 3) Tópico mesatech.prioridades.renombradas (key=1) ==="
enviar_con_key "mesatech.prioridades.renombradas" "1" "${CONTRATOS_DIR}/prioridad-renombrada-invalido.json"
enviar_con_key "mesatech.prioridades.renombradas" "1" "${CONTRATOS_DIR}/prioridad-renombrada-valido.json"

echo ""
echo "Prueba completada. Verifica logs/operacion-*.jsonl, tablas en RDS y el tópico DLT mesatech.eventos.rechazados."
