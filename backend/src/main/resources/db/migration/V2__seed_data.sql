-- Flyway V2: Datos semilla ficticios para SuperAndes (F0-06)
-- Credenciales demo (solo entorno académico):
--   admin@superandes.co   / Admin123!
--   gerente@superandes.co / Gerente123!

-- 1. Usuarios semilla y asignación de roles
INSERT INTO usuario (email, password_hash) VALUES
    ('admin@superandes.co', '$2a$10$ORFcnByocDqtzGUaQQSMx.QTqiSixXfqk9ysXhPHGrvEh.rbHVe8K'),
    ('gerente@superandes.co', '$2a$10$vI8aKDo1dFIrOSQdILO.y..U/cGPxpFuYnYWHECxUVoS2RYd.5iuq');

INSERT INTO usuario_roles (usuario_id, rol_id)
SELECT u.id, r.id
FROM usuario u
JOIN roles r ON (u.email = 'admin@superandes.co' AND r.nombre = 'ADMIN')
             OR (u.email = 'gerente@superandes.co' AND r.nombre = 'GERENTE');

-- 2. Sucursales (3)
INSERT INTO sucursal (nombre, ciudad) VALUES
    ('Sede Centro', 'Bogotá'),
    ('Sede Norte', 'Bogotá'),
    ('Sede Poblado', 'Medellín');

-- 3. Proveedores (5)
INSERT INTO proveedor (nombre, contacto, activo) VALUES
    ('Alimentos del Valle S.A.S.', 'compras@alimentosvalle.example', TRUE),
    ('Lácteos de la Sabana Ltda.', 'pedidos@lacteossabana.example', TRUE),
    ('Aseo y Hogar Andino S.A.', 'ventas@aseoandino.example', TRUE),
    ('Bebidas y Jugos del Sur S.A.S.', 'distribucion@bebidassur.example', TRUE),
    ('Panadería y Snacks El Trigo', 'contacto@eltrigo.example', TRUE);

-- 4. Productos (40 en 5 categorías)
WITH seed_productos(seq, nombre, categoria, costo, precio, stock_minimo, proveedor_nombre) AS (
    VALUES
        -- Granos y Despensa (P01..P08)
        (1, 'Arroz Blanco Premium 1kg', 'Granos y Despensa', 3200.00, 4500.00, 25, 'Alimentos del Valle S.A.S.'),
        (2, 'Aceite Vegetal Girasol 1L', 'Granos y Despensa', 8500.00, 11900.00, 20, 'Alimentos del Valle S.A.S.'),
        (3, 'Frijol Bola Roja 500g', 'Granos y Despensa', 4100.00, 5800.00, 18, 'Alimentos del Valle S.A.S.'),
        (4, 'Lenteja Seleccionada 500g', 'Granos y Despensa', 2800.00, 4000.00, 18, 'Alimentos del Valle S.A.S.'),
        (5, 'Azúcar Refinada 1kg', 'Granos y Despensa', 3400.00, 4800.00, 20, 'Alimentos del Valle S.A.S.'),
        (6, 'Café Molido Tradicional 500g', 'Granos y Despensa', 11200.00, 15900.00, 15, 'Alimentos del Valle S.A.S.'),
        (7, 'Pasta Espagueti 500g', 'Granos y Despensa', 2100.00, 3100.00, 22, 'Alimentos del Valle S.A.S.'),
        (8, 'Sal Marina Gourmet 500g', 'Granos y Despensa', 4500.00, 6900.00, 10, 'Alimentos del Valle S.A.S.'),

        -- Lácteos y Huevos (P09..P16)
        (9, 'Leche Entera UHT 1L', 'Lácteos y Huevos', 3100.00, 4400.00, 35, 'Lácteos de la Sabana Ltda.'),
        (10, 'Leche Deslactosada UHT 1L', 'Lácteos y Huevos', 3400.00, 4800.00, 30, 'Lácteos de la Sabana Ltda.'),
        (11, 'Huevos Rojos AA x12', 'Lácteos y Huevos', 6200.00, 8500.00, 25, 'Lácteos de la Sabana Ltda.'),
        (12, 'Queso Campesino 400g', 'Lácteos y Huevos', 7500.00, 10500.00, 15, 'Lácteos de la Sabana Ltda.'),
        (13, 'Yogurt Natural 1000g', 'Lácteos y Huevos', 6800.00, 9600.00, 14, 'Lácteos de la Sabana Ltda.'),
        (14, 'Mantequilla con Sal 250g', 'Lácteos y Huevos', 5400.00, 7800.00, 12, 'Lácteos de la Sabana Ltda.'),
        (15, 'Kumis Artesanal 1L', 'Lácteos y Huevos', 5200.00, 7400.00, 12, 'Lácteos de la Sabana Ltda.'),
        (16, 'Queso Azul Importado 200g', 'Lácteos y Huevos', 14500.00, 21900.00, 6, 'Lácteos de la Sabana Ltda.'),

        -- Aseo y Hogar (P17..P24)
        (17, 'Detergente Líquido 2L', 'Aseo y Hogar', 14200.00, 19900.00, 15, 'Aseo y Hogar Andino S.A.'),
        (18, 'Jabón de Tocador Pack x3', 'Aseo y Hogar', 5900.00, 8400.00, 20, 'Aseo y Hogar Andino S.A.'),
        (19, 'Papel Higiénico Triple Hoja x12', 'Aseo y Hogar', 13500.00, 18900.00, 20, 'Aseo y Hogar Andino S.A.'),
        (20, 'Limpiador Multiusos Lavanda 1L', 'Aseo y Hogar', 4800.00, 7200.00, 16, 'Aseo y Hogar Andino S.A.'),
        (21, 'Lavaloza Líquido Limón 750ml', 'Aseo y Hogar', 4300.00, 6400.00, 18, 'Aseo y Hogar Andino S.A.'),
        (22, 'Suavizante de Ropa 1.8L', 'Aseo y Hogar', 9800.00, 13900.00, 14, 'Aseo y Hogar Andino S.A.'),
        (23, 'Bolsas de Basura Resistentes x20', 'Aseo y Hogar', 4100.00, 6000.00, 15, 'Aseo y Hogar Andino S.A.'),
        (24, 'Cera Autobrillante Madera 900ml', 'Aseo y Hogar', 11000.00, 16500.00, 8, 'Aseo y Hogar Andino S.A.'),

        -- Bebidas (P25..P32)
        (25, 'Agua Mineral Sin Gas 1.5L', 'Bebidas', 1400.00, 2400.00, 35, 'Bebidas y Jugos del Sur S.A.S.'),
        (26, 'Jugo de Naranja Natural 1L', 'Bebidas', 4900.00, 7200.00, 20, 'Bebidas y Jugos del Sur S.A.S.'),
        (27, 'Gaseosa Cola 1.5L', 'Bebidas', 3200.00, 4900.00, 28, 'Bebidas y Jugos del Sur S.A.S.'),
        (28, 'Té Helado Limón 500ml', 'Bebidas', 1900.00, 3100.00, 24, 'Bebidas y Jugos del Sur S.A.S.'),
        (29, 'Bebida Hidratante Tropical 500ml', 'Bebidas', 2400.00, 3800.00, 20, 'Bebidas y Jugos del Sur S.A.S.'),
        (30, 'Avena Líquida Canela 1L', 'Bebidas', 4200.00, 6200.00, 15, 'Bebidas y Jugos del Sur S.A.S.'),
        (31, 'Agua con Gas Lima 600ml', 'Bebidas', 1500.00, 2500.00, 18, 'Bebidas y Jugos del Sur S.A.S.'),
        (32, 'Té Matcha Orgánico 350ml', 'Bebidas', 6800.00, 10900.00, 8, 'Bebidas y Jugos del Sur S.A.S.'),

        -- Panadería y Snacks (P33..P40)
        (33, 'Pan Tajado Integral 500g', 'Panadería y Snacks', 4100.00, 6200.00, 20, 'Panadería y Snacks El Trigo'),
        (34, 'Pan Tajado Blanco 500g', 'Panadería y Snacks', 3600.00, 5400.00, 22, 'Panadería y Snacks El Trigo'),
        (35, 'Galletas Integrales Miel 300g', 'Panadería y Snacks', 3900.00, 5900.00, 15, 'Panadería y Snacks El Trigo'),
        (36, 'Papas Fritas Sal Marina 150g', 'Panadería y Snacks', 3200.00, 4900.00, 20, 'Panadería y Snacks El Trigo'),
        (37, 'Ponqué Casero Vainilla 400g', 'Panadería y Snacks', 5800.00, 8500.00, 12, 'Panadería y Snacks El Trigo'),
        (38, 'Tostadas de Ajo 200g', 'Panadería y Snacks', 2900.00, 4500.00, 12, 'Panadería y Snacks El Trigo'),
        (39, 'Frutos Secos Mix 150g', 'Panadería y Snacks', 8900.00, 13500.00, 10, 'Panadería y Snacks El Trigo'),
        (40, 'Barra de Granola Almendra x6', 'Panadería y Snacks', 7600.00, 11500.00, 10, 'Panadería y Snacks El Trigo')
)
INSERT INTO producto (nombre, categoria, costo, precio, stock_minimo, proveedor_id, activo)
SELECT sp.nombre, sp.categoria, sp.costo, sp.precio, sp.stock_minimo, pr.id, TRUE
FROM seed_productos sp
JOIN proveedor pr ON pr.nombre = sp.proveedor_nombre
ORDER BY sp.seq;

-- 5. Inventario por producto y sucursal (120 registros: incluye stock 0, bajo mínimo y exceso)
INSERT INTO inventario (producto_id, sucursal_id, cantidad)
SELECT
    p.id,
    s.id,
    CASE
        -- Agotados en las 3 sucursales (KPI nivel de agotamiento)
        WHEN p.nombre IN ('Detergente Líquido 2L', 'Pan Tajado Integral 500g') THEN 0
        -- Agotados o bajo mínimo selectivos por sucursal
        WHEN p.nombre = 'Arroz Blanco Premium 1kg' AND s.nombre = 'Sede Norte' THEN 0
        WHEN p.nombre = 'Arroz Blanco Premium 1kg' THEN 10
        WHEN p.nombre = 'Aceite Vegetal Girasol 1L' THEN 8
        WHEN p.nombre = 'Café Molido Tradicional 500g' AND s.nombre IN ('Sede Centro', 'Sede Norte') THEN 0
        WHEN p.nombre = 'Café Molido Tradicional 500g' THEN 12
        WHEN p.nombre = 'Leche Entera UHT 1L' AND s.nombre = 'Sede Poblado' THEN 0
        WHEN p.nombre = 'Leche Entera UHT 1L' THEN 14
        WHEN p.nombre = 'Huevos Rojos AA x12' AND s.nombre IN ('Sede Centro', 'Sede Norte') THEN 9
        WHEN p.nombre = 'Huevos Rojos AA x12' THEN 40
        WHEN p.nombre = 'Mantequilla con Sal 250g' AND s.nombre = 'Sede Poblado' THEN 4
        WHEN p.nombre = 'Papel Higiénico Triple Hoja x12' AND s.nombre = 'Sede Centro' THEN 6
        WHEN p.nombre = 'Agua Mineral Sin Gas 1.5L' THEN 12
        WHEN p.nombre = 'Bebida Hidratante Tropical 500ml' AND s.nombre = 'Sede Norte' THEN 0
        -- Exceso de inventario en productos de baja rotación
        WHEN p.nombre IN (
            'Sal Marina Gourmet 500g',
            'Queso Azul Importado 200g',
            'Cera Autobrillante Madera 900ml',
            'Té Matcha Orgánico 350ml',
            'Frutos Secos Mix 150g',
            'Barra de Granola Almendra x6'
        ) THEN 95
        -- Stock saludable en el resto
        ELSE p.stock_minimo + 35
    END
FROM producto p
CROSS JOIN sucursal s;

-- 6. Clientes ficticios (30)
INSERT INTO cliente (nombre, documento, email, fecha_registro)
SELECT
    n.nombre,
    'CC-100000' || LPAD(n.idx::text, 2, '0'),
    'cliente' || LPAD(n.idx::text, 2, '0') || '@clientes.example',
    NOW() - make_interval(days => 65 + n.idx)
FROM (
    VALUES
        (1, 'Camila Restrepo'), (2, 'Mateo Vargas'), (3, 'Valentina Gómez'),
        (4, 'Sebastián Rojas'), (5, 'Mariana Castro'), (6, 'Santiago Morales'),
        (7, 'Lucía Herrera'), (8, 'Daniela Suárez'), (9, 'Andrés Mendoza'),
        (10, 'Paula Ortega'), (11, 'Nicolás Ramírez'), (12, 'Sofía Navarro'),
        (13, 'Alejandro Silva'), (14, 'Isabella Pardo'), (15, 'Tomás Mejía'),
        (16, 'Valeria León'), (17, 'Felipe Cárdenas'), (18, 'Laura Pineda'),
        (19, 'Julián Ospina'), (20, 'Gabriela Cortés'), (21, 'Samuel Arias'),
        (22, 'Antonia Lozano'), (23, 'David Quintero'), (24, 'Manuela Ríos'),
        (25, 'Emilio Salazar'), (26, 'Sara Bermúdez'), (27, 'Juanita Acosta'),
        (28, 'Simón Montoya'), (29, 'Elena Serrano'), (30, 'Martín Castaño')
) AS n(idx, nombre)
ORDER BY n.idx;

-- 7. Ajustes de inventario de ejemplo (3)
INSERT INTO ajuste_inventario (producto_id, sucursal_id, delta, motivo, usuario_id, fecha)
SELECT
    p.id,
    s.id,
    a.delta,
    a.motivo,
    u.id,
    NOW() - make_interval(days => a.dias_atras)
FROM (
    VALUES
        ('Leche Entera UHT 1L', 'Sede Poblado', -4, 'Merma por cadena de frío', 8),
        ('Queso Campesino 400g', 'Sede Centro', -2, 'Producto próximo a vencer', 5),
        ('Frijol Bola Roja 500g', 'Sede Norte', 6, 'Corrección por conteo físico', 3)
) AS a(prod_nombre, suc_nombre, delta, motivo, dias_atras)
JOIN producto p ON p.nombre = a.prod_nombre
JOIN sucursal s ON s.nombre = a.suc_nombre
JOIN usuario u ON u.email = 'admin@superandes.co';

-- 8. Pedidos de compra (10: 4 RECIBIDO a tiempo, 2 RECIBIDO tarde, 2 APROBADO, 2 PENDIENTE)
WITH seed_pedidos(ref_code, prov_nombre, suc_nombre, usr_email, estado, dias_creacion, dias_prometida_rel, dias_entrega_rel, prod_nombre, cantidad) AS (
    VALUES
        -- 4 recibidos a tiempo (fecha_entrega <= fecha_prometida)
        ('PO-01', 'Alimentos del Valle S.A.S.', 'Sede Centro', 'admin@superandes.co', 'RECIBIDO', 42, -35, -36, 'Frijol Bola Roja 500g', 40),
        ('PO-02', 'Lácteos de la Sabana Ltda.', 'Sede Norte', 'gerente@superandes.co', 'RECIBIDO', 35, -28, -28, 'Leche Deslactosada UHT 1L', 60),
        ('PO-03', 'Aseo y Hogar Andino S.A.', 'Sede Poblado', 'admin@superandes.co', 'RECIBIDO', 27, -20, -21, 'Jabón de Tocador Pack x3', 50),
        ('PO-04', 'Bebidas y Jugos del Sur S.A.S.', 'Sede Centro', 'gerente@superandes.co', 'RECIBIDO', 19, -12, -13, 'Gaseosa Cola 1.5L', 70),
        -- 2 recibidos tarde (fecha_entrega > fecha_prometida)
        ('PO-05', 'Alimentos del Valle S.A.S.', 'Sede Norte', 'admin@superandes.co', 'RECIBIDO', 30, -24, -20, 'Pasta Espagueti 500g', 45),
        ('PO-06', 'Panadería y Snacks El Trigo', 'Sede Poblado', 'gerente@superandes.co', 'RECIBIDO', 16, -11, -8, 'Pan Tajado Blanco 500g', 50),
        -- 2 aprobados en tránsito
        ('PO-07', 'Lácteos de la Sabana Ltda.', 'Sede Centro', 'gerente@superandes.co', 'APROBADO', 4, 2, NULL::integer, 'Leche Entera UHT 1L', 80),
        ('PO-08', 'Bebidas y Jugos del Sur S.A.S.', 'Sede Norte', 'admin@superandes.co', 'APROBADO', 3, 3, NULL::integer, 'Bebida Hidratante Tropical 500ml', 45),
        -- 2 pendientes
        ('PO-09', 'Aseo y Hogar Andino S.A.', 'Sede Centro', 'gerente@superandes.co', 'PENDIENTE', 1, 5, NULL::integer, 'Detergente Líquido 2L', 60),
        ('PO-10', 'Panadería y Snacks El Trigo', 'Sede Poblado', 'admin@superandes.co', 'PENDIENTE', 1, 4, NULL::integer, 'Pan Tajado Integral 500g', 55)
),
inserted_pedidos AS (
    INSERT INTO pedido_compra (proveedor_id, sucursal_id, usuario_id, estado, fecha_creacion, fecha_prometida, fecha_entrega)
    SELECT
        pr.id,
        s.id,
        u.id,
        sp.estado,
        NOW() - make_interval(days => sp.dias_creacion),
        (NOW() AT TIME ZONE 'UTC')::date + sp.dias_prometida_rel,
        CASE WHEN sp.dias_entrega_rel IS NOT NULL THEN (NOW() AT TIME ZONE 'UTC')::date + sp.dias_entrega_rel ELSE NULL END
    FROM seed_pedidos sp
    JOIN proveedor pr ON pr.nombre = sp.prov_nombre
    JOIN sucursal s ON s.nombre = sp.suc_nombre
    JOIN usuario u ON u.email = sp.usr_email
    ORDER BY sp.ref_code
    RETURNING id, proveedor_id, sucursal_id, estado, fecha_prometida
)
INSERT INTO detalle_pedido (pedido_id, producto_id, cantidad)
SELECT ip.id, p.id, sp.cantidad
FROM seed_pedidos sp
JOIN proveedor pr ON pr.nombre = sp.prov_nombre
JOIN sucursal s ON s.nombre = sp.suc_nombre
JOIN producto p ON p.nombre = sp.prod_nombre
JOIN inserted_pedidos ip
  ON ip.proveedor_id = pr.id
 AND ip.sucursal_id = s.id
 AND ip.estado = sp.estado
 AND ip.fecha_prometida = ((NOW() AT TIME ZONE 'UTC')::date + sp.dias_prometida_rel);

-- 9. Ventas (400 ventas en los últimos 59 días) y detalle_venta determinista
DO $$
DECLARE
    v_admin_id BIGINT;
    v_gerente_id BIGINT;
    v_branch_ids BIGINT[];
    v_customer_ids BIGINT[];
    v_prod_ids BIGINT[];
    v_prod_prices NUMERIC(12, 2)[];
    v_prod_costs NUMERIC(12, 2)[];

    -- Índices (1-based) de productos activos según tendencia esperada
    v_trending_up INT[] := ARRAY[1, 2, 9, 10, 11, 17, 25, 26, 33, 34];
    v_trending_down INT[] := ARRAY[3, 6, 12, 14, 19, 20];
    v_steady INT[] := ARRAY[4, 5, 7, 13, 15, 18, 21, 22, 23, 27, 28, 29, 30, 31, 35, 36, 37, 38];

    v_sale_id BIGINT;
    v_branch_id BIGINT;
    v_customer_id BIGINT;
    v_user_id BIGINT;
    v_days_ago INT;
    v_utc_today_start TIMESTAMPTZ;
    v_sale_date TIMESTAMPTZ;

    v_up_seq INT := 0;
    v_down_seq INT := 0;
    v_idx1 INT;
    v_idx2 INT;
    v_qty1 INT;
    v_qty2 INT;
    v_low_idx INT;
    v_low_qty INT;
BEGIN
    SELECT id INTO v_admin_id FROM usuario WHERE email = 'admin@superandes.co';
    SELECT id INTO v_gerente_id FROM usuario WHERE email = 'gerente@superandes.co';

    SELECT ARRAY(SELECT id FROM sucursal ORDER BY id) INTO v_branch_ids;
    SELECT ARRAY(SELECT id FROM cliente ORDER BY id) INTO v_customer_ids;
    SELECT
        ARRAY(SELECT id FROM producto ORDER BY id),
        ARRAY(SELECT precio FROM producto ORDER BY id),
        ARRAY(SELECT costo FROM producto ORDER BY id)
    INTO v_prod_ids, v_prod_prices, v_prod_costs;

    v_utc_today_start := date_trunc('day', NOW() AT TIME ZONE 'UTC') AT TIME ZONE 'UTC';

    FOR i IN 1..400 LOOP
        v_days_ago := (i - 1) % 59;
        v_sale_date := v_utc_today_start - make_interval(days => v_days_ago) + make_interval(seconds => i);
        v_branch_id := v_branch_ids[((i - 1) % 3) + 1];

        -- 75% de las ventas asociadas a los primeros 25 clientes (clientes recurrentes)
        IF (i % 4) <> 0 THEN
            v_customer_id := v_customer_ids[((i - 1) % 25) + 1];
        ELSE
            v_customer_id := NULL;
        END IF;

        IF (i % 3) = 0 THEN
            v_user_id := v_admin_id;
        ELSE
            v_user_id := v_gerente_id;
        END IF;

        INSERT INTO venta (sucursal_id, cliente_id, usuario_id, fecha, total)
        VALUES (v_branch_id, v_customer_id, v_user_id, v_sale_date, 0.00)
        RETURNING id INTO v_sale_id;

        -- Selección de ítem principal según ventana temporal para generar tendencias verificables
        IF v_days_ago < 15 THEN
            IF (i % 10) <> 0 THEN
                v_up_seq := v_up_seq + 1;
                v_idx1 := v_trending_up[((v_up_seq - 1) % array_length(v_trending_up, 1)) + 1];
                v_qty1 := 2 + (i % 3);
            ELSE
                v_down_seq := v_down_seq + 1;
                v_idx1 := v_trending_down[((v_down_seq - 1) % array_length(v_trending_down, 1)) + 1];
                v_qty1 := 1;
            END IF;
        ELSIF v_days_ago < 30 THEN
            IF (i % 5) <> 0 THEN
                v_down_seq := v_down_seq + 1;
                v_idx1 := v_trending_down[((v_down_seq - 1) % array_length(v_trending_down, 1)) + 1];
                v_qty1 := 2 + (i % 3);
            ELSE
                v_up_seq := v_up_seq + 1;
                v_idx1 := v_trending_up[((v_up_seq - 1) % array_length(v_trending_up, 1)) + 1];
                v_qty1 := 1;
            END IF;
        ELSE
            IF (i % 2) = 0 THEN
                v_down_seq := v_down_seq + 1;
                v_idx1 := v_trending_down[((v_down_seq - 1) % array_length(v_trending_down, 1)) + 1];
                v_qty1 := 2 + (i % 2);
            ELSE
                v_up_seq := v_up_seq + 1;
                v_idx1 := v_trending_up[((v_up_seq - 1) % array_length(v_trending_up, 1)) + 1];
                v_qty1 := 1;
            END IF;
        END IF;

        INSERT INTO detalle_venta (venta_id, producto_id, cantidad, precio_unitario, costo_unitario)
        VALUES (v_sale_id, v_prod_ids[v_idx1], v_qty1, v_prod_prices[v_idx1], v_prod_costs[v_idx1]);

        -- Segundo ítem del catálogo de rotación estable (distinto del primero)
        v_idx2 := v_steady[((i - 1) % array_length(v_steady, 1)) + 1];
        IF v_idx2 = v_idx1 THEN
            v_idx2 := v_steady[((i) % array_length(v_steady, 1)) + 1];
        END IF;
        v_qty2 := 1 + (i % 3);

        INSERT INTO detalle_venta (venta_id, producto_id, cantidad, precio_unitario, costo_unitario)
        VALUES (v_sale_id, v_prod_ids[v_idx2], v_qty2, v_prod_prices[v_idx2], v_prod_costs[v_idx2]);

        -- Casos puntuales de baja rotación (< 5 unidades en los últimos 30 días)
        v_low_idx := NULL;
        IF i = 7 THEN v_low_idx := 8; v_low_qty := 2;       -- Sal Marina Gourmet (últimos 30d: 2)
        ELSIF i = 13 THEN v_low_idx := 16; v_low_qty := 1; -- Queso Azul Importado (últimos 30d: 1)
        ELSIF i = 19 THEN v_low_idx := 24; v_low_qty := 3; -- Cera Autobrillante (últimos 30d: 3)
        ELSIF i = 25 THEN v_low_idx := 32; v_low_qty := 2; -- Té Matcha Orgánico (últimos 30d: 2)
        ELSIF i = 35 THEN v_low_idx := 39; v_low_qty := 2; -- Frutos Secos Mix (hace >30d; últimos 30d: 0)
        ELSIF i = 41 THEN v_low_idx := 40; v_low_qty := 1; -- Barra de Granola (hace >30d; últimos 30d: 0)
        END IF;

        IF v_low_idx IS NOT NULL THEN
            INSERT INTO detalle_venta (venta_id, producto_id, cantidad, precio_unitario, costo_unitario)
            VALUES (v_sale_id, v_prod_ids[v_low_idx], v_low_qty, v_prod_prices[v_low_idx], v_prod_costs[v_low_idx]);
        END IF;
    END LOOP;

    -- Recalcula el total exacto de cada venta a partir de su detalle
    UPDATE venta v
    SET total = sub.total_calc
    FROM (
        SELECT venta_id, SUM(cantidad * precio_unitario) AS total_calc
        FROM detalle_venta
        GROUP BY venta_id
    ) sub
    WHERE v.id = sub.venta_id;
END $$;
