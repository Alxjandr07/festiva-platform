CREATE TABLE factura (
    id             UUID         PRIMARY KEY,
    cliente_id     UUID         NOT NULL,   -- vive en identity_db: por eso no hay clave foránea
    numero         VARCHAR(17)  NOT NULL UNIQUE
                   CHECK (numero ~ '^[0-9]{3}-[0-9]{3}-[0-9]{9}$'),
    concepto       VARCHAR(150) NOT NULL,
    total_centavos BIGINT       NOT NULL CHECK (total_centavos > 0),
    moneda         CHAR(3)      NOT NULL DEFAULT 'USD' CHECK (moneda = 'USD'),
    estado         VARCHAR(15)  NOT NULL DEFAULT 'EMITIDA'
                   CHECK (estado IN ('EMITIDA', 'PAGADA_PARCIAL', 'PAGADA', 'ANULADA')),
    emitida_en     DATE         NOT NULL,
    vence_en       DATE         NOT NULL,
    CHECK (vence_en >= emitida_en)
);

CREATE INDEX idx_factura_cliente ON factura (cliente_id);

CREATE TABLE pago (
    id                 UUID        PRIMARY KEY,
    factura_id         UUID        NOT NULL REFERENCES factura (id),
    monto_centavos     BIGINT      NOT NULL CHECK (monto_centavos > 0),
    metodo             VARCHAR(15) NOT NULL
                       CHECK (metodo IN ('TARJETA', 'TRANSFERENCIA', 'ALCANCIA')),
    clave_idempotencia VARCHAR(64) NOT NULL UNIQUE,   -- un doble clic no paga dos veces
    pagado_en          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_pago_factura ON pago (factura_id);
