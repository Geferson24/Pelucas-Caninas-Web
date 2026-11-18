-- Migración aditiva: conserva las tablas y sus registros.
USE pelucas_caninas;
CREATE TABLE IF NOT EXISTS auditoria_administrativa (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  id_administrador INT NOT NULL,
  nombre_administrador VARCHAR(120) NOT NULL,
  correo_administrador VARCHAR(120) NOT NULL,
  modulo VARCHAR(40) NOT NULL,
  accion VARCHAR(30) NOT NULL,
  id_registro INT NOT NULL,
  fecha DATETIME NOT NULL,
  CONSTRAINT ck_auditoria_accion CHECK (accion IN ('CREAR','ACTUALIZAR','ELIMINAR','DESACTIVAR','CAMBIAR_CONTRASENA')),
  INDEX ix_auditoria_actor_fecha (id_administrador, fecha)
) ENGINE=InnoDB;
