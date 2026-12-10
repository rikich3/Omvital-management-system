-- ============================================================
-- Esquema: pagos v02 — separación entre deuda (installment) y cobro real
-- (installment_payment / cash_transaction). Borrado exclusivamente lógico.
-- ============================================================
CREATE TABLE pagos.patient (
    id                   BIGSERIAL PRIMARY KEY,
    external_patient_id  BIGINT      NOT NULL UNIQUE REFERENCES clinico.paciente(id),
    id_number            VARCHAR(8)  NOT NULL,
    full_name            VARCHAR(170) NOT NULL,
    status               VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
);

CREATE TABLE pagos.cash_transaction (
    id                BIGSERIAL PRIMARY KEY,
    sede_id           BIGINT        NOT NULL REFERENCES personal.branch(id),
    type              VARCHAR(10)   NOT NULL,   -- INFLOW | OUTFLOW
    amount            NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    payment_method    VARCHAR(20)   NOT NULL,   -- CASH | YAPE | PLIN | TRANSFER
    category          VARCHAR(40)   NOT NULL,
    description       VARCHAR(300),
    transaction_date  DATE          NOT NULL,
    created_at        TIMESTAMP     NOT NULL DEFAULT now(),
    created_by        VARCHAR(60),
    status            VARCHAR(12)   NOT NULL DEFAULT 'ACTIVE'  -- ACTIVE | ANNULLED
);
CREATE INDEX ix_cash_sede_date ON pagos.cash_transaction (sede_id, transaction_date);

CREATE TABLE pagos.referrer (
    id                         BIGSERIAL PRIMARY KEY,
    name                       VARCHAR(120) NOT NULL,
    type                       VARCHAR(20)  NOT NULL,  -- PROMOTOR | MEDICO
    payment_info               VARCHAR(120),           -- Yape / CCI
    default_commission_amount  NUMERIC(10,2) NOT NULL DEFAULT 25,
    active                     BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE pagos.package_sale (
    id                       BIGSERIAL PRIMARY KEY,
    patient_id               BIGINT        NOT NULL REFERENCES pagos.patient(id),
    sede_id                  BIGINT        NOT NULL REFERENCES personal.branch(id),
    referrer_id              BIGINT        REFERENCES pagos.referrer(id),
    package_name             VARCHAR(120)  NOT NULL,
    sessions                 INT           NOT NULL DEFAULT 10,
    sale_date                DATE          NOT NULL,
    base_price               NUMERIC(12,2) NOT NULL,
    igv_amount               NUMERIC(12,2) NOT NULL DEFAULT 0,
    discount_amount          NUMERIC(12,2) NOT NULL DEFAULT 0,
    total                    NUMERIC(12,2) NOT NULL,
    informed_consent_signed  BOOLEAN       NOT NULL,
    status                   VARCHAR(12)   NOT NULL DEFAULT 'PENDING', -- PENDING | PAID | ANNULLED
    created_by               VARCHAR(60),
    created_at               TIMESTAMP     NOT NULL DEFAULT now()
);
CREATE INDEX ix_sale_sede_date ON pagos.package_sale (sede_id, sale_date);

CREATE TABLE pagos.installment (
    id                  BIGSERIAL PRIMARY KEY,
    sale_id             BIGINT        NOT NULL REFERENCES pagos.package_sale(id),
    number              INT           NOT NULL,
    amount              NUMERIC(12,2) NOT NULL,
    paid_amount         NUMERIC(12,2) NOT NULL DEFAULT 0,
    due_date            DATE          NOT NULL,
    is_initial_payment  BOOLEAN       NOT NULL DEFAULT FALSE,
    status              VARCHAR(12)   NOT NULL DEFAULT 'PENDING'  -- PENDING | PAID | ANNULLED
);

CREATE TABLE pagos.installment_payment (
    id                   BIGSERIAL PRIMARY KEY,
    installment_id       BIGINT        NOT NULL REFERENCES pagos.installment(id),
    cash_transaction_id  BIGINT        NOT NULL REFERENCES pagos.cash_transaction(id),
    amount               NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    payment_date         DATE          NOT NULL,
    payment_method       VARCHAR(20)   NOT NULL
);

CREATE TABLE pagos.commission_record (
    id                   BIGSERIAL PRIMARY KEY,
    referrer_id          BIGINT        NOT NULL REFERENCES pagos.referrer(id),
    sale_id              BIGINT        REFERENCES pagos.package_sale(id),
    cash_transaction_id  BIGINT        REFERENCES pagos.cash_transaction(id),
    sede_id              BIGINT        NOT NULL REFERENCES personal.branch(id),
    amount               NUMERIC(10,2) NOT NULL CHECK (amount > 0),
    commission_date      DATE          NOT NULL,
    status               VARCHAR(12)   NOT NULL DEFAULT 'PENDING'  -- PENDING | PAID | ANNULLED
);

CREATE TABLE pagos.fixed_expense (
    id                   BIGSERIAL PRIMARY KEY,
    sede_id              BIGINT        NOT NULL REFERENCES personal.branch(id),
    cash_transaction_id  BIGINT        REFERENCES pagos.cash_transaction(id),
    category             VARCHAR(30)   NOT NULL,  -- ALQUILER | SUELDOS | HONORARIOS | SERVICIOS | OTROS
    description          VARCHAR(200),
    amount               NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    period               DATE          NOT NULL,  -- primer día del mes
    is_paid              BOOLEAN       NOT NULL DEFAULT FALSE,
    paid_at              DATE,
    status               VARCHAR(12)   NOT NULL DEFAULT 'ACTIVE'  -- ACTIVE | ANNULLED
);
CREATE INDEX ix_fixed_period ON pagos.fixed_expense (period);
