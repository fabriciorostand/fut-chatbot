ALTER TABLE uploaded_files
    DROP CONSTRAINT uploaded_files_type_check,
    ADD CONSTRAINT uploaded_files_type_check CHECK (type IN ('NOTICE', 'TERMS_OF_REFERENCE', 'NOTICE_WITH_TERMS', 'COST_SHEET'));

CREATE TABLE cost_sheets (
    id UUID PRIMARY KEY,
    uploaded_file_id UUID NOT NULL UNIQUE REFERENCES uploaded_files(id) ON DELETE CASCADE,
    contract_months INTEGER NOT NULL,
    estimated_value NUMERIC(15, 2),
    administrative_rate NUMERIC(12, 10) NOT NULL,
    profit_rate NUMERIC(12, 10) NOT NULL,
    collective_agreement VARCHAR(255),
    tax_regime VARCHAR(60),
    base_date DATE
);

CREATE TABLE cost_sheet_roles (
    cost_sheet_id UUID NOT NULL REFERENCES cost_sheets(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    name VARCHAR(255) NOT NULL,
    quantity INTEGER NOT NULL,
    salary NUMERIC(19, 6) NOT NULL,
    allowances NUMERIC(19, 6) NOT NULL,
    charges_rate NUMERIC(12, 10) NOT NULL,
    benefits NUMERIC(19, 6) NOT NULL,
    severance_rate NUMERIC(12, 10) NOT NULL,
    replacement_rate NUMERIC(12, 10) NOT NULL,
    PRIMARY KEY (cost_sheet_id, position)
);

CREATE TABLE cost_sheet_items (
    cost_sheet_id UUID NOT NULL REFERENCES cost_sheets(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    description VARCHAR(255) NOT NULL,
    quantity NUMERIC(19, 6) NOT NULL,
    unit_value NUMERIC(19, 6) NOT NULL,
    recurrence VARCHAR(10) NOT NULL CHECK (recurrence IN ('MONTHLY', 'ONE_TIME')),
    PRIMARY KEY (cost_sheet_id, position)
);

CREATE TABLE cost_sheet_taxes (
    cost_sheet_id UUID NOT NULL REFERENCES cost_sheets(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    name VARCHAR(60) NOT NULL,
    rate NUMERIC(12, 10) NOT NULL,
    PRIMARY KEY (cost_sheet_id, position)
);
