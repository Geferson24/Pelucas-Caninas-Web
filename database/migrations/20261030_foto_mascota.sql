-- Para una base de Pelucas Caninas YA instalada. Ejecutar antes de reiniciar Spring Boot.
-- No borra ni reemplaza registros. Si la columna ya existe, no vuelve a crearla.
USE pelucas_caninas;

SET @foto_existe = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mascota' AND COLUMN_NAME = 'foto'
);
SET @foto_sql = IF(@foto_existe = 0,
  'ALTER TABLE mascota ADD COLUMN foto VARCHAR(40) NULL COMMENT ''Nombre generado por el servidor; archivo en PET_PHOTOS_DIR''',
  'SELECT ''La columna foto ya existe. No se modificaron registros.'' AS resultado');
PREPARE foto_migracion FROM @foto_sql;
EXECUTE foto_migracion;
DEALLOCATE PREPARE foto_migracion;
