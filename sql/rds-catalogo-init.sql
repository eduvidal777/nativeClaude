-- Ejecutar en RDS-1 (RDS Catálogo) conectado desde EC2-3
CREATE DATABASE IF NOT EXISTS mesatech_catalogo
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

-- Usuario exclusivo de aplicación (reemplazar contraseña antes de ejecutar)
CREATE USER IF NOT EXISTS 'mesatech_cat_user'@'%' IDENTIFIED BY 'REEMPLAZAR_PASSWORD_SEGURA';
GRANT ALL PRIVILEGES ON mesatech_catalogo.* TO 'mesatech_cat_user'@'%';
FLUSH PRIVILEGES;

-- Las tablas (categorias, prioridades, auditoria_cambio_prioridad)
-- se crean/actualizan automáticamente vía JPA (spring.jpa.hibernate.ddl-auto=update).
-- Consultas útiles para demostración en vivo:
-- SELECT * FROM mesatech_catalogo.categorias ORDER BY id DESC;
-- SELECT * FROM mesatech_catalogo.prioridades ORDER BY id;
-- SELECT * FROM mesatech_catalogo.auditoria_cambio_prioridad ORDER BY fecha_procesamiento DESC;
