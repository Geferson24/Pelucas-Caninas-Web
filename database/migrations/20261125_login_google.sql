-- Inicio de sesión con Google. Ejecutar antes de reiniciar. No modifica usuarios existentes.
USE pelucas_caninas;
SET @c1 = (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='usuario' AND COLUMN_NAME='proveedor');
SET @s1 = IF(@c1=0, 'ALTER TABLE usuario ADD COLUMN proveedor VARCHAR(20) NOT NULL DEFAULT ''LOCAL''', 'SELECT 1');
PREPARE p1 FROM @s1; EXECUTE p1; DEALLOCATE PREPARE p1;
SET @c2 = (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='usuario' AND COLUMN_NAME='google_id');
SET @s2 = IF(@c2=0, 'ALTER TABLE usuario ADD COLUMN google_id VARCHAR(64) NULL, ADD CONSTRAINT uk_usuario_google UNIQUE (google_id)', 'SELECT 1');
PREPARE p2 FROM @s2; EXECUTE p2; DEALLOCATE PREPARE p2;
