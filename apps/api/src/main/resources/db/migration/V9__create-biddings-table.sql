CREATE TABLE biddings (
    id UUID PRIMARY KEY,
    agency_name VARCHAR(255) NOT NULL,
    agency_cnpj VARCHAR(14),
    modality VARCHAR(60),
    number VARCHAR(20),
    year INTEGER,
    process_number VARCHAR(50),
    object TEXT,
    estimated_value NUMERIC(15, 2),
    session_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

ALTER TABLE uploaded_files
    ADD COLUMN bidding_id UUID REFERENCES biddings(id),
    ADD COLUMN type VARCHAR(30) CHECK (type IN ('NOTICE', 'TERMS_OF_REFERENCE', 'NOTICE_WITH_TERMS')),
    ADD COLUMN terms_start_page INTEGER;

CREATE INDEX idx_uploaded_files_bidding_id ON uploaded_files (bidding_id);
