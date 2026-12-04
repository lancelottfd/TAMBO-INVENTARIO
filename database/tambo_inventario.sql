CREATE DATABASE IF NOT EXISTS tambo_inventario CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE tambo_inventario;

INSERT INTO categorias (nombre, descripcion, activa)
SELECT 'Bebidas', 'Aguas, gaseosas y bebidas', 1
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Bebidas');

INSERT INTO categorias (nombre, descripcion, activa)
SELECT 'Snacks', 'Galletas, papas y aperitivos', 1
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Snacks');

INSERT INTO categorias (nombre, descripcion, activa)
SELECT 'Abarrotes', 'Productos de consumo diario', 1
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Abarrotes');

INSERT INTO proveedores (nombre, ruc, telefono, correo, direccion, activo)
SELECT 'Proveedor de prueba', '20123456789', '999999999', 'proveedor@example.com', 'Arequipa, Perú', 1
WHERE NOT EXISTS (SELECT 1 FROM proveedores WHERE nombre = 'Proveedor de prueba');

-- Lista blanca de DNI. El administrador debe agregar los DNI autorizados antes del registro.
CREATE TABLE IF NOT EXISTS dni_autorizados (dni VARCHAR(8) PRIMARY KEY, utilizado BOOLEAN NOT NULL DEFAULT FALSE, CONSTRAINT chk_dni_formato CHECK (dni REGEXP '^[0-9]{8}$'));
-- Ejemplo (reemplazar por DNI reales autorizados): INSERT INTO dni_autorizados (dni) VALUES ('12345678');
-- La tabla usuarios_cuenta es creada por Hibernate; dni y username tienen restricciones UNIQUE.

-- Si usuarios_cuenta ya existe, agrega el campo rol para los permisos.
-- Ejecutar solo si la columna rol todavía no existe:
-- ALTER TABLE usuarios_cuenta ADD COLUMN rol VARCHAR(20) NOT NULL DEFAULT 'CLIENTE';
-- El encargado de inventario usa las credenciales de TAMBO_USER/TAMBO_PASSWORD (por defecto admin/Cambiar123!).
