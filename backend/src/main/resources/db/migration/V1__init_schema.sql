-- Flyway V1: Esquema inicial de SuperAndes (F0-05)

CREATE TABLE roles (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(30) NOT NULL UNIQUE,
    CONSTRAINT chk_roles_nombre CHECK (nombre IN ('ADMIN', 'GERENTE'))
);

CREATE TABLE usuario (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL
);

CREATE TABLE usuario_roles (
    usuario_id BIGINT NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    rol_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE RESTRICT,
    PRIMARY KEY (usuario_id, rol_id)
);

CREATE TABLE sucursal (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL UNIQUE,
    ciudad VARCHAR(100) NOT NULL
);

CREATE TABLE proveedor (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    contacto VARCHAR(200) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE producto (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    categoria VARCHAR(100) NOT NULL,
    costo NUMERIC(12, 2) NOT NULL,
    precio NUMERIC(12, 2) NOT NULL,
    stock_minimo INTEGER NOT NULL,
    proveedor_id BIGINT NOT NULL REFERENCES proveedor(id),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_producto_costo CHECK (costo >= 0),
    CONSTRAINT chk_producto_precio CHECK (precio > 0),
    CONSTRAINT chk_producto_stock_minimo CHECK (stock_minimo >= 0)
);

CREATE TABLE inventario (
    id BIGSERIAL PRIMARY KEY,
    producto_id BIGINT NOT NULL REFERENCES producto(id),
    sucursal_id BIGINT NOT NULL REFERENCES sucursal(id),
    cantidad INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uq_inventario_producto_sucursal UNIQUE (producto_id, sucursal_id),
    CONSTRAINT chk_inventario_cantidad CHECK (cantidad >= 0)
);

CREATE TABLE ajuste_inventario (
    id BIGSERIAL PRIMARY KEY,
    producto_id BIGINT NOT NULL REFERENCES producto(id),
    sucursal_id BIGINT NOT NULL REFERENCES sucursal(id),
    delta INTEGER NOT NULL,
    motivo VARCHAR(255) NOT NULL,
    usuario_id BIGINT NOT NULL REFERENCES usuario(id),
    fecha TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ajuste_inventario_delta CHECK (delta <> 0)
);

CREATE TABLE pedido_compra (
    id BIGSERIAL PRIMARY KEY,
    proveedor_id BIGINT NOT NULL REFERENCES proveedor(id),
    sucursal_id BIGINT NOT NULL REFERENCES sucursal(id),
    usuario_id BIGINT NOT NULL REFERENCES usuario(id),
    estado VARCHAR(20) NOT NULL,
    fecha_creacion TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    fecha_prometida DATE NOT NULL,
    fecha_entrega DATE,
    CONSTRAINT chk_pedido_compra_estado CHECK (estado IN ('PENDIENTE', 'APROBADO', 'RECIBIDO', 'CANCELADO'))
);

CREATE TABLE detalle_pedido (
    id BIGSERIAL PRIMARY KEY,
    pedido_id BIGINT NOT NULL REFERENCES pedido_compra(id) ON DELETE CASCADE,
    producto_id BIGINT NOT NULL REFERENCES producto(id),
    cantidad INTEGER NOT NULL,
    CONSTRAINT uq_detalle_pedido_pedido_producto UNIQUE (pedido_id, producto_id),
    CONSTRAINT chk_detalle_pedido_cantidad CHECK (cantidad > 0)
);

CREATE TABLE cliente (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    documento VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(150) NOT NULL,
    fecha_registro TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE venta (
    id BIGSERIAL PRIMARY KEY,
    sucursal_id BIGINT NOT NULL REFERENCES sucursal(id),
    cliente_id BIGINT REFERENCES cliente(id),
    usuario_id BIGINT NOT NULL REFERENCES usuario(id),
    fecha TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    total NUMERIC(12, 2) NOT NULL,
    CONSTRAINT chk_venta_total CHECK (total >= 0)
);

CREATE TABLE detalle_venta (
    id BIGSERIAL PRIMARY KEY,
    venta_id BIGINT NOT NULL REFERENCES venta(id) ON DELETE CASCADE,
    producto_id BIGINT NOT NULL REFERENCES producto(id),
    cantidad INTEGER NOT NULL,
    precio_unitario NUMERIC(12, 2) NOT NULL,
    costo_unitario NUMERIC(12, 2) NOT NULL,
    CONSTRAINT chk_detalle_venta_cantidad CHECK (cantidad > 0),
    CONSTRAINT chk_detalle_venta_precio_unitario CHECK (precio_unitario >= 0),
    CONSTRAINT chk_detalle_venta_costo_unitario CHECK (costo_unitario >= 0)
);

CREATE TABLE agent_log (
    id BIGSERIAL PRIMARY KEY,
    agente VARCHAR(50) NOT NULL,
    accion VARCHAR(100) NOT NULL,
    entrada TEXT,
    salida TEXT,
    fecha TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE chat_log (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuario(id),
    pregunta TEXT NOT NULL,
    respuesta TEXT NOT NULL,
    herramientas_usadas TEXT,
    fecha TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Índices para claves foráneas y consultas frecuentes (POS, SCM, Dashboard, IA)
CREATE INDEX idx_usuario_roles_rol_id ON usuario_roles (rol_id);
CREATE INDEX idx_producto_proveedor_id ON producto (proveedor_id);
CREATE INDEX idx_producto_categoria ON producto (categoria);
CREATE INDEX idx_inventario_sucursal_id ON inventario (sucursal_id);
CREATE INDEX idx_ajuste_inventario_prod_suc ON ajuste_inventario (producto_id, sucursal_id);
CREATE INDEX idx_ajuste_inventario_fecha ON ajuste_inventario (fecha);
CREATE INDEX idx_pedido_compra_proveedor_id ON pedido_compra (proveedor_id);
CREATE INDEX idx_pedido_compra_sucursal_id ON pedido_compra (sucursal_id);
CREATE INDEX idx_pedido_compra_usuario_id ON pedido_compra (usuario_id);
CREATE INDEX idx_pedido_compra_estado ON pedido_compra (estado);
CREATE INDEX idx_detalle_pedido_producto_id ON detalle_pedido (producto_id);
CREATE INDEX idx_venta_sucursal_id ON venta (sucursal_id);
CREATE INDEX idx_venta_cliente_id ON venta (cliente_id);
CREATE INDEX idx_venta_usuario_id ON venta (usuario_id);
CREATE INDEX idx_venta_fecha ON venta (fecha);
CREATE INDEX idx_detalle_venta_venta_id ON detalle_venta (venta_id);
CREATE INDEX idx_detalle_venta_producto_id ON detalle_venta (producto_id);
CREATE INDEX idx_agent_log_fecha ON agent_log (fecha);
CREATE INDEX idx_chat_log_usuario_id ON chat_log (usuario_id);
CREATE INDEX idx_chat_log_fecha ON chat_log (fecha);

-- Roles fijos del MVP
INSERT INTO roles (nombre) VALUES ('ADMIN'), ('GERENTE');
