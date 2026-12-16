-- Clientes ficticios. Los UUID son fijos porque payment-service los usa en sus facturas de prueba.
INSERT INTO cliente (id, nombres, apellidos, correo, telefono, ciudad, estado) VALUES
('c0000000-0000-4000-8000-000000000001', 'María Fernanda', 'Zambrano Vera',   'maria.zambrano@example.com',  '0990000001', 'Guayaquil', 'ACTIVO'),
('c0000000-0000-4000-8000-000000000002', 'Carlos Andrés',  'Mendoza Loor',    'carlos.mendoza@example.com',  '0990000002', 'Guayaquil', 'ACTIVO'),
('c0000000-0000-4000-8000-000000000003', 'Gabriela',       'Cedeño Ponce',    'gabriela.cedeno@example.com', NULL,         'Guayaquil', 'ACTIVO'),
('c0000000-0000-4000-8000-000000000004', 'Jorge Luis',     'Macías Alvarado', 'jorge.macias@example.com',    '0990000004', 'Quevedo',   'ACTIVO'),
('c0000000-0000-4000-8000-000000000005', 'Andrea',         'Villacís Mora',   'andrea.villacis@example.com', '0990000005', 'Quevedo',   'ACTIVO'),
('c0000000-0000-4000-8000-000000000006', 'Kevin',          'Moreira Briones', 'kevin.moreira@example.com',   '0990000006', 'Quevedo',   'INACTIVO'),
('c0000000-0000-4000-8000-000000000007', 'Daniela',        'Coello Sánchez',  'daniela.coello@example.com',  '0990000007', 'Quevedo',   'ACTIVO'),
('c0000000-0000-4000-8000-000000000008', 'Santiago',       'Guamán Pérez',    'santiago.guaman@example.com', '0990000008', 'Quito',     'ACTIVO'),
('c0000000-0000-4000-8000-000000000009', 'Paola',          'Quishpe Torres',  'paola.quishpe@example.com',   NULL,         'Quito',     'ACTIVO'),
('c0000000-0000-4000-8000-000000000010', 'Esteban',        'Andrade Ruiz',    'esteban.andrade@example.com', '0990000010', 'Quito',     'ACTIVO');
