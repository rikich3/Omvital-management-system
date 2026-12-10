-- ============================================================
-- Esquema: clinico (pacientes, evaluaciones, citas, bloqueos de agenda)
-- ============================================================
CREATE TABLE clinico.paciente (
    id           BIGSERIAL PRIMARY KEY,
    dni          VARCHAR(8)   NOT NULL UNIQUE,
    first_name   VARCHAR(80)  NOT NULL,
    last_name    VARCHAR(80)  NOT NULL,
    phone        VARCHAR(9),
    birth_date   DATE,
    diagnosis    VARCHAR(300),
    branch_id    BIGINT       NOT NULL REFERENCES personal.branch(id),
    -- Habilitación clínica que controla el módulo de Pagos (in-process)
    enabled_for_treatment  BOOLEAN NOT NULL DEFAULT FALSE,
    has_debt_block         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE clinico.cita_evaluacion (
    id             BIGSERIAL PRIMARY KEY,
    paciente_id    BIGINT       NOT NULL REFERENCES clinico.paciente(id),
    branch_id      BIGINT       NOT NULL REFERENCES personal.branch(id),
    therapist_id   BIGINT       REFERENCES personal.employee(id),
    eval_date      DATE         NOT NULL,
    notes          VARCHAR(1000),
    created_at     TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX ix_eval_paciente_date ON clinico.cita_evaluacion (paciente_id, eval_date);

CREATE TABLE clinico.cita (
    id             BIGSERIAL PRIMARY KEY,
    paciente_id    BIGINT      NOT NULL REFERENCES clinico.paciente(id),
    branch_id      BIGINT      NOT NULL REFERENCES personal.branch(id),
    therapist_id   BIGINT      REFERENCES personal.employee(id),
    starts_at      TIMESTAMP   NOT NULL,
    duration_min   INT         NOT NULL DEFAULT 45,
    status         VARCHAR(20) NOT NULL DEFAULT 'PROGRAMADA', -- PROGRAMADA | BLOQUEADA | ATENDIDA | CANCELADA
    block_reason   VARCHAR(200),
    notes          VARCHAR(600)
);
CREATE INDEX ix_cita_branch_starts ON clinico.cita (branch_id, starts_at);

CREATE TABLE clinico.tratamiento_sesion (
    id             BIGSERIAL PRIMARY KEY,
    paciente_id    BIGINT       NOT NULL REFERENCES clinico.paciente(id),
    cita_id        BIGINT       REFERENCES clinico.cita(id),
    therapist_id   BIGINT       REFERENCES personal.employee(id),
    session_date   DATE         NOT NULL,
    pain_level     INT,           -- EVA 0..10
    evolution      VARCHAR(1000),
    created_at     TIMESTAMP    NOT NULL DEFAULT now()
);

-- Bloqueos de disponibilidad de terapeutas (originados en Personal: permisos, faltas, vacaciones)
CREATE TABLE clinico.therapist_block (
    id            BIGSERIAL PRIMARY KEY,
    therapist_id  BIGINT      NOT NULL REFERENCES personal.employee(id),
    source_ref    VARCHAR(40) NOT NULL,   -- p.ej. EXC-15
    start_date    DATE        NOT NULL,
    end_date      DATE        NOT NULL,
    reason        VARCHAR(200),
    active        BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE INDEX ix_block_therapist ON clinico.therapist_block (therapist_id, start_date) WHERE active;
