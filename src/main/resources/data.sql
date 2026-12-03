INSERT IGNORE INTO categoria_producto (id_categoria, nombre, codigo, descripcion) VALUES
  (1, 'Aseo', 'aseo', 'Productos para el baño y cuidado del pelaje.'),
  (2, 'Higiene', 'higiene', 'Productos de limpieza e higiene para mascotas.'),
  (3, 'Juguetes', 'juguetes', 'Artículos de juego y entretenimiento.'),
  (4, 'Accesorios', 'accesorios', 'Correas, arneses y otros accesorios.');

INSERT IGNORE INTO producto (id_producto, id_categoria, nombre, descripcion, precio, stock, imagen, estado) VALUES
  (1, 1, 'Shampoo Bexter', 'Shampoo recomendado para perros mayores a 1 año con sensibilidad en la dermis.', 25.00, 0, '/img/bexter.jpg', 'ACTIVO'),
  (2, 1, 'Kit de aseo 6 piezas', 'Guantes de lavado para perros, cepillo de baño para perros.', 34.00, 0, '/img/augwind.jpg', 'ACTIVO'),
  (3, 2, 'Toallitas humedas (400 unidades)', 'Hipoalergénicas, limpiadoras y desodorizantes.', 52.00, 0, '/img/immhabi.jpg', 'ACTIVO'),
  (4, 3, 'Juguetes para perros', 'Juguetes interactivos para perros de tira y afloja.', 41.00, 0, '/img/ALLRIER.jpg', 'ACTIVO'),
  (5, 2, 'Bolsas de basura', '100% a prueba de fugas y extra gruesas, paquete de 540 bolsas.', 58.00, 0, '/img/Greener.jpg', 'ACTIVO'),
  (6, 4, 'Arnés táctico', 'Resistente para perros grandes, ajustable, antitirones y reflectante.', 99.00, 0, '/img/beebiepet.jpg', 'ACTIVO'),
  (7, 4, 'Correa', 'Transpirable, diseño cómodo para todo tipo de mascota.', 34.00, 0, '/img/Matilor.jpg', 'ACTIVO'),
  (8, 1, 'Cepillo de aseo 3 en 1', 'Cepillo de champú y estropajo con mango ajustable.', 30.00, 0, '/img/comotech.jpg', 'ACTIVO'),
  (9, 1, 'Removedor de pelo', 'Rodillo reutilizable para retirar pelos de perros y gatos.', 85.00, 0, '/img/Chomchom.jpg', 'ACTIVO'),
  (10, 3, 'Pelota chirriante', 'Juguete interactivo para perros masticadores fuertes.', 23.00, 0, '/img/dissknic.jpg', 'ACTIVO');

INSERT IGNORE INTO servicio (id_servicio, nombre, descripcion, precio, imagen, tipo, destacado, estado) VALUES
  (1, 'Baño Básico', '2 lavados con shampoo hipoalergénico; corte higiénico; corte y limado de uñas; limpieza y depilación de oídos; despejado de ojos y almohadillas; perfume y lazo decorativo.', 26.00, '/img/basico.jpg', 'PLAN', FALSE, 'ACTIVO'),
  (2, 'Baño Premium', '2 lavados con shampoo hipoalergénico o antipulgas; acondicionador; corte higiénico; corte y limado de uñas; limpieza e hidratación de almohadillas; retoque de carita; cepillado de dientes; limpieza de glándulas perianales; perfume y lazo decorativo.', 37.00, '/img/premium.png', 'PLAN', TRUE, 'ACTIVO'),
  (3, 'Baño y Corte', 'Baño básico o premium; corte de raza o adaptado; corte según estructura física y pelaje; corte con máquina, tijera o ambas técnicas; perfume y lazo decorativo.', 22.00, '/img/corte.jpg', 'PLAN', FALSE, 'ACTIVO'),
  (4, 'Cepillado de dientes', NULL, NULL, '/img/cepillado.jpg', 'ADICIONAL', FALSE, 'ACTIVO'),
  (5, 'Limpieza de oídos', NULL, NULL, '/img/oidos.png', 'ADICIONAL', FALSE, 'ACTIVO'),
  (6, 'Limpieza de glándulas perianales', NULL, NULL, '/img/glandulas.png', 'ADICIONAL', FALSE, 'ACTIVO'),
  (7, 'Corte y limado de uñas', NULL, NULL, '/img/unas.jpg', 'ADICIONAL', FALSE, 'ACTIVO');

INSERT IGNORE INTO usuario (id_usuario, nombre, correo, password_hash, rol, activo, fecha_registro) VALUES
  (1, 'Administrador', 'admin@pelucascaninas.example', NULL, 'ADMIN', FALSE, NOW());
