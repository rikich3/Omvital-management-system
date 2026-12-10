-- ============================================================
-- OMS · ADR-0002: una sola instancia PostgreSQL con esquemas lógicos
-- Esquema: personal (sedes, roles, empleados, turnos, asistencia, incidencias)
-- ============================================================
CREATE SCHEMA IF NOT EXISTS personal;
CREATE SCHEMA IF NOT EXISTS clinico;
CREATE SCHEMA IF NOT EXISTS pagos;
CREATE SCHEMA IF NOT EXISTS reportes;

CREATE TABLE personal.branch (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(80)  NOT NULL,
    address             VARCHAR(200) NOT NULL,
    hours_of_operation  VARCHAR(120),
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_branch_name_address ON personal.branch (lower(name), lower(address));

CREATE TABLE personal.role (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(60) NOT NULL,
    permissions   TEXT        NOT NULL DEFAULT '',   -- lista separada por comas (CHK-0001..0010)
    all_branches  BOOLEAN     NOT NULL DEFAULT FALSE, -- alcance multi-sede (Gerencia)
    system_role   BOOLEAN     NOT NULL DEFAULT FALSE,
    active        BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX ux_role_name ON personal.role (lower(name)) WHERE active;

CREATE TABLE personal.specialization (
    id    BIGSERIAL PRIMARY KEY,
    name  VARCHAR(80) NOT NULL UNIQUE
);

CREATE TABLE personal.employee (
    id                  BIGSERIAL PRIMARY KEY,
    id_number           VARCHAR(8)   NOT NULL UNIQUE,   -- DNI
    first_name          VARCHAR(80)  NOT NULL,
    last_name           VARCHAR(80)  NOT NULL,
    phone               VARCHAR(9),
    email               VARCHAR(120),
    address             VARCHAR(200),
    contract_type       VARCHAR(30)  NOT NULL,          -- PLANILLA | RECIBO_HONORARIOS | PRACTICAS
    employee_type       VARCHAR(30)  NOT NULL,          -- FISIOTERAPEUTA | TECNICO | RECEPCIONISTA | ...
    schedule_label      VARCHAR(30),                    -- MANANA | TARDE | COMPLETO
    role_id             BIGINT       NOT NULL REFERENCES personal.role(id),
    branch_id           BIGINT       NOT NULL REFERENCES personal.branch(id),
    satisfaction_level  REAL,
    certificate_file    VARCHAR(255),
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE personal.employee_specialization (
    employee_id        BIGINT NOT NULL REFERENCES personal.employee(id),
    specialization_id  BIGINT NOT NULL REFERENCES personal.specialization(id),
    PRIMARY KEY (employee_id, specialization_id)
);

CREATE TABLE personal.app_user (
    id             BIGSERIAL PRIMARY KEY,
    username       VARCHAR(60)  NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    display_name   VARCHAR(120) NOT NULL,
    employee_id    BIGINT REFERENCES personal.employee(id),
    role_id        BIGINT NOT NULL REFERENCES personal.role(id),
    branch_id      BIGINT NOT NULL REFERENCES personal.branch(id),
    active         BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE personal.shift_assignment (
    id            BIGSERIAL PRIMARY KEY,
    employee_id   BIGINT      NOT NULL REFERENCES personal.employee(id),
    branch_id     BIGINT      NOT NULL REFERENCES personal.branch(id),
    days_of_week  VARCHAR(40) NOT NULL,   -- MON,TUE,WED...
    start_time    TIME        NOT NULL,
    end_time      TIME        NOT NULL,
    active        BOOLEAN     NOT NULL DEFAULT TRUE,
    CHECK (start_time < end_time)
);
CREATE INDEX ix_shift_employee ON personal.shift_assignment (employee_id) WHERE active;

-- Marcas crudas (idempotencia RNF-0012: clave natural employee_id + marked_at + branch_id)
CREATE TABLE personal.attendance_mark (
    id           BIGSERIAL PRIMARY KEY,
    employee_id  BIGINT      NOT NULL REFERENCES personal.employee(id),
    branch_id    BIGINT      NOT NULL REFERENCES personal.branch(id),
    marked_at    TIMESTAMP   NOT NULL,
    source       VARCHAR(20) NOT NULL,  -- BIOMETRICO | LOTE_OFFLINE | MANUAL
    received_at  TIMESTAMP   NOT NULL DEFAULT now(),
    CONSTRAINT ux_mark_natural_key UNIQUE (employee_id, marked_at, branch_id)
);

CREATE TABLE personal.attendance (
    id                    BIGSERIAL PRIMARY KEY,
    employee_id           BIGINT      NOT NULL REFERENCES personal.employee(id),
    branch_id             BIGINT      NOT NULL REFERENCES personal.branch(id),
    work_date             DATE        NOT NULL,
    clock_in              TIMESTAMP,
    clock_out             TIMESTAMP,
    tardiness_minutes     INT         NOT NULL DEFAULT 0,
    is_absent             BOOLEAN     NOT NULL DEFAULT FALSE,
    registration_method   VARCHAR(20) NOT NULL,
    justification         VARCHAR(400),
    compensation_minutes  INT         NOT NULL DEFAULT 0,
    CONSTRAINT ux_attendance_day UNIQUE (employee_id, work_date)
);
CREATE INDEX ix_attendance_branch_date ON personal.attendance (branch_id, work_date);

CREATE TABLE personal.hour_bank (
    employee_id      BIGINT PRIMARY KEY REFERENCES personal.employee(id),
    balance_minutes  INT NOT NULL DEFAULT 0,   -- minutos adeudados por el practicante
    updated_at       TIMESTAMP NOT NULL DEFAULT now()
);

-- Incidencias: PERMISO | FALTA | VACACIONES (EDU-0019 / EDU-0023 / EDU-0024)
CREATE TABLE personal.exception (
    id               BIGSERIAL PRIMARY KEY,
    employee_id      BIGINT       NOT NULL REFERENCES personal.employee(id),
    kind             VARCHAR(20)  NOT NULL,
    reason           VARCHAR(200) NOT NULL,
    start_date       DATE         NOT NULL,
    end_date         DATE         NOT NULL,
    committed_hours  INT,
    observations     VARCHAR(400),
    approval_status  VARCHAR(20)  NOT NULL DEFAULT 'PENDIENTE',
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMP    NOT NULL DEFAULT now(),
    CHECK (start_date <= end_date)
);
CREATE INDEX ix_exception_employee ON personal.exception (employee_id, start_date) WHERE active;

-- Relojes ZKTeco por sede (BiometricTokenGuard)
CREATE TABLE personal.biometric_device (
    id         BIGSERIAL PRIMARY KEY,
    code       VARCHAR(20) NOT NULL UNIQUE,   -- DVC-0030...
    branch_id  BIGINT      NOT NULL REFERENCES personal.branch(id),
    api_key    VARCHAR(80) NOT NULL UNIQUE,
    active     BOOLEAN     NOT NULL DEFAULT TRUE
);
