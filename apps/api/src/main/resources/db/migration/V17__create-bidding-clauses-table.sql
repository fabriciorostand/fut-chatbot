ALTER TABLE uploaded_files
    ADD COLUMN clauses_read_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE bidding_clauses (
    id UUID PRIMARY KEY,
    uploaded_file_id UUID NOT NULL REFERENCES uploaded_files(id) ON DELETE CASCADE,
    topic VARCHAR(30) NOT NULL CHECK (topic IN ('PENALTIES', 'SERVICE_LEVELS', 'PAYMENT', 'ADJUSTMENT',
                                                'CONTRACT_GUARANTEE', 'TERMINATION', 'DEADLINES', 'OBLIGATIONS')),
    description TEXT NOT NULL,
    page INTEGER NOT NULL,
    position INTEGER NOT NULL,
    risk_level VARCHAR(20) CHECK (risk_level IN ('ILLEGAL_SIGN', 'HEAVY', 'NORMAL')),
    risk_reason TEXT,
    legal_basis TEXT
);

CREATE INDEX idx_bidding_clauses_uploaded_file_id ON bidding_clauses (uploaded_file_id);
