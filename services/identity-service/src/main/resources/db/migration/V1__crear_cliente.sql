CREATE TABLE cliente (
    id             UUID         PRIMARY KEY,
    nombres        VARCHAR(80)  NOT NULL,
    apellidos      VARCHAR(80)  NOT NULL,
    correo         VARCHAR(120) NOT NULL UNIQUE,
    telefono       VARCHAR(20),
    ciudad         VARCHAR(60)  NOT NULL,
    estado         VARCHAR(10)  NOT NULL DEFAULT 'ACTIVO'
                   CHECK (estado IN ('ACTIVO', 'INACTIVO')),
    creado_en      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    actualizado_en TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- El filtro por ciudad no distingue mayúsculas de minúsculas
CREATE INDEX idx_cliente_ciudad ON cliente (lower(ciudad));
