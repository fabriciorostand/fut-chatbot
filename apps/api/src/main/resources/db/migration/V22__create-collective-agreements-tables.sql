CREATE TABLE collective_agreements (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    state VARCHAR(2) NOT NULL,
    registration VARCHAR(30) NOT NULL UNIQUE,
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL
);

CREATE TABLE collective_agreement_floors (
    id UUID PRIMARY KEY,
    collective_agreement_id UUID NOT NULL REFERENCES collective_agreements(id) ON DELETE CASCADE,
    role VARCHAR(150) NOT NULL,
    monthly_salary NUMERIC(15, 2) NOT NULL,
    weekly_hours INTEGER NOT NULL,
    effective_from DATE NOT NULL,
    UNIQUE (collective_agreement_id, role, effective_from)
);

CREATE TABLE collective_agreement_benefits (
    id UUID PRIMARY KEY,
    collective_agreement_id UUID NOT NULL REFERENCES collective_agreements(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    amount NUMERIC(15, 2) NOT NULL,
    unit VARCHAR(150) NOT NULL,
    effective_from DATE NOT NULL,
    UNIQUE (collective_agreement_id, name, effective_from)
);

INSERT INTO collective_agreements (id, name, state, registration, starts_on, ends_on)
VALUES (gen_random_uuid(), 'Sindpd-SP/Seprosp 2026/2027', 'SP', 'SP002635/2026', '2026-01-01', '2027-12-31');

INSERT INTO collective_agreement_floors (id, collective_agreement_id, role, monthly_salary, weekly_hours, effective_from)
SELECT gen_random_uuid(), agreement.id, floor.role, floor.monthly_salary, floor.weekly_hours, DATE '2026-01-01'
FROM collective_agreements agreement
CROSS JOIN (VALUES ('Digitador', 2250.00, 30),
                   ('Menor função ou atividade administrativa', 1800.00, 40),
                   ('Menor função ou atividade técnica de informática', 2500.00, 40),
                   ('Atividade técnica de suporte de help desk', 2500.00, 40)) AS floor (role, monthly_salary, weekly_hours);

INSERT INTO collective_agreement_benefits (id, collective_agreement_id, name, amount, unit, effective_from)
SELECT gen_random_uuid(), agreement.id, benefit.name, benefit.amount, benefit.unit, benefit.effective_from
FROM collective_agreements agreement
CROSS JOIN (VALUES ('Vale-refeição ou alimentação', 32.00, 'por dia, 22 dias por mês (R$ 704,00 por mês), para jornada de 8 horas por dia', DATE '2026-01-01'),
                   ('Vale-refeição ou alimentação', 34.00, 'por dia, 22 dias por mês (R$ 748,00 por mês), para jornada de 8 horas por dia', DATE '2027-01-01'),
                   ('Auxílio-creche, filho de até 24 meses', 720.00, 'por filho, limitado à despesa comprovada', DATE '2026-01-01'),
                   ('Auxílio-creche, filho de 24 a 71 meses', 630.00, 'por filho, limitado à despesa comprovada', DATE '2026-01-01'),
                   ('Auxílio para filho ou dependente com deficiência', 900.00, 'por mês, com laudo médico', DATE '2026-01-01')) AS benefit (name, amount, unit, effective_from);
