-- Ejecutar antes de reiniciar en una base existente. Conserva todas las citas.
USE pelucas_caninas;
SET @existe = (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='cita' AND COLUMN_NAME='adicionales_solicitados');
SET @sql_migracion = IF(@existe=0,
  'ALTER TABLE cita ADD COLUMN adicionales_solicitados TEXT NULL', 'SELECT 1');
PREPARE actualizar FROM @sql_migracion;
EXECUTE actualizar;
DEALLOCATE PREPARE actualizar;
