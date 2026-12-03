-- Ejecutar en RDS-2 (RDS Solicitudes) conectado desde EC2-4
CREATE DATABASE IF NOT EXISTS mesatech_solicitudes
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

-- Usuario exclusivo de aplicación (reemplazar contraseña antes de ejecutar)
CREATE USER IF NOT EXISTS 'mesatech_sol_user'@'%' IDENTIFIED BY 'REEMPLAZAR_PASSWORD_SEGURA';
GRANT ALL PRIVILEGES ON mesatech_solicitudes.* TO 'mesatech_sol_user'@'%';
FLUSH PRIVILEGES;

-- Las tablas (categoria_local, solicitudes, seguimiento_solicitud, historial_estado_solicitud)
-- se crean/actualizan automáticamente vía JPA (spring.jpa.hibernate.ddl-auto=update).
-- Consultas útiles para demostración en vivo:
-- SELECT * FROM mesatech_solicitudes.categoria_local ORDER BY categoria_id DESC;
-- SELECT * FROM mesatech_solicitudes.solicitudes ORDER BY id DESC;
-- SELECT * FROM mesatech_solicitudes.seguimiento_solicitud ORDER BY fecha_procesamiento DESC;
-- SELECT * FROM mesatech_solicitudes.historial_estado_solicitud ORDER BY fecha_procesamiento DESC;
