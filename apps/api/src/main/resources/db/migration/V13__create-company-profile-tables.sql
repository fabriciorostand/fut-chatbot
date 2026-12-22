CREATE TABLE company_profile (
    id UUID PRIMARY KEY,
    legal_name VARCHAR(255) NOT NULL,
    cnpj VARCHAR(14) NOT NULL,
    city VARCHAR(100) NOT NULL,
    state VARCHAR(2) NOT NULL,
    employees INTEGER NOT NULL,
    annual_revenue NUMERIC(15, 2) NOT NULL,
    tax_regime VARCHAR(60) NOT NULL,
    small_business BOOLEAN NOT NULL,
    balance_year INTEGER NOT NULL,
    general_liquidity NUMERIC(5, 2) NOT NULL,
    solvency NUMERIC(5, 2) NOT NULL,
    current_liquidity NUMERIC(5, 2) NOT NULL,
    equity NUMERIC(15, 2) NOT NULL
);

CREATE TABLE company_cnaes (
    id UUID PRIMARY KEY,
    code VARCHAR(9) NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL,
    main BOOLEAN NOT NULL
);

CREATE TABLE company_certificates (
    id UUID PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    issuer VARCHAR(150) NOT NULL,
    expires_on DATE NOT NULL
);

CREATE TABLE company_attestations (
    id UUID PRIMARY KEY,
    client_name VARCHAR(255) NOT NULL,
    service TEXT NOT NULL,
    quantity INTEGER NOT NULL,
    unit VARCHAR(60) NOT NULL,
    months INTEGER NOT NULL
);
