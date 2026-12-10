-- ============================================================
-- Esquema: reportes — única tabla persistente, inmutable (append-only)
-- ============================================================
CREATE TABLE reportes.monthly_stats (
    id                      BIGSERIAL PRIMARY KEY,
    year                    INT           NOT NULL,
    month                   INT           NOT NULL CHECK (month BETWEEN 1 AND 12),
    total_patients          INT           NOT NULL,
    total_packages_sold     INT           NOT NULL,
    total_income            NUMERIC(14,2) NOT NULL,
    total_igv               NUMERIC(14,2) NOT NULL,
    total_discounts         NUMERIC(14,2) NOT NULL,
    total_commissions_paid  NUMERIC(14,2) NOT NULL,
    total_fixed_expenses    NUMERIC(14,2) NOT NULL,
    net_income              NUMERIC(14,2) NOT NULL,
    peak_day                INT,
    generated_at            TIMESTAMP     NOT NULL DEFAULT now(),
    generated_by            VARCHAR(60),
    CONSTRAINT ux_monthly_period UNIQUE (year, month)
);

-- Inmutabilidad garantizada por la propia base de datos: sin UPDATE ni DELETE.
CREATE OR REPLACE FUNCTION reportes.forbid_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'reportes.monthly_stats es inmutable (solo INSERT)';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_monthly_stats_immutable
    BEFORE UPDATE OR DELETE ON reportes.monthly_stats
    FOR EACH ROW EXECUTE FUNCTION reportes.forbid_mutation();

-- Vistas de lectura transversal (Read-Only) usadas por SqlCrossSchemaReadAdp
CREATE VIEW reportes.v_sales AS
    SELECT id, sede_id, patient_id, sale_date, total, igv_amount, discount_amount
      FROM pagos.package_sale WHERE status <> 'ANNULLED';

CREATE VIEW reportes.v_cash AS
    SELECT id, sede_id, type, amount, payment_method, category, transaction_date
      FROM pagos.cash_transaction WHERE status = 'ACTIVE';

CREATE VIEW reportes.v_commissions_paid AS
    SELECT c.id, c.sede_id, c.amount, t.transaction_date AS paid_date
      FROM pagos.commission_record c
      JOIN pagos.cash_transaction t ON t.id = c.cash_transaction_id AND t.status = 'ACTIVE'
     WHERE c.status = 'PAID';

CREATE VIEW reportes.v_fixed_paid AS
    SELECT id, sede_id, amount, period, paid_at
      FROM pagos.fixed_expense WHERE status = 'ACTIVE' AND is_paid;

CREATE VIEW reportes.v_new_patients AS
    SELECT id, branch_id AS sede_id, created_at::date AS created_date FROM clinico.paciente;

CREATE VIEW reportes.v_debt AS
    SELECT s.id, s.sede_id, s.total - COALESCE(SUM(i.paid_amount), 0) AS balance
      FROM pagos.package_sale s
      JOIN pagos.installment i ON i.sale_id = s.id AND i.status <> 'ANNULLED'
     WHERE s.status = 'PENDING'
     GROUP BY s.id, s.sede_id, s.total;
