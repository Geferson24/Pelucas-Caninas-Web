-- Actualización aditiva. Ejecutar antes de reiniciar. No modifica inventario ni registros anteriores.
USE pelucas_caninas;
SET @existe = (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pedido' AND COLUMN_NAME='stock_descontado');
SET @sql_migracion = IF(@existe=0, 'ALTER TABLE pedido ADD COLUMN stock_descontado BOOLEAN NOT NULL DEFAULT FALSE', 'SELECT 1');
PREPARE actualizar FROM @sql_migracion;
EXECUTE actualizar;
DEALLOCATE PREPARE actualizar;
SET @existe = (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='reclamo' AND COLUMN_NAME='respuesta');
SET @sql_migracion = IF(@existe=0, 'ALTER TABLE reclamo ADD COLUMN respuesta TEXT NULL', 'SELECT 1');
PREPARE actualizar FROM @sql_migracion;
EXECUTE actualizar;
DEALLOCATE PREPARE actualizar;
SET @existe = (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='reclamo' AND COLUMN_NAME='fecha_respuesta');
SET @sql_migracion = IF(@existe=0, 'ALTER TABLE reclamo ADD COLUMN fecha_respuesta DATETIME NULL', 'SELECT 1');
PREPARE actualizar FROM @sql_migracion;
EXECUTE actualizar;
DEALLOCATE PREPARE actualizar;
