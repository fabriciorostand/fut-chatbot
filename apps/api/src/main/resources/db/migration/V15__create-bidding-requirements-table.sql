ALTER TABLE uploaded_files
    ADD COLUMN requirements_read_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE bidding_requirements (
    id UUID PRIMARY KEY,
    uploaded_file_id UUID NOT NULL REFERENCES uploaded_files(id) ON DELETE CASCADE,
    category VARCHAR(40) NOT NULL CHECK (category IN ('PARTICIPATION', 'LEGAL_QUALIFICATION', 'TAX_AND_LABOR',
                                                      'ECONOMIC_FINANCIAL', 'TECHNICAL', 'DECLARATIONS')),
    description TEXT NOT NULL,
    page INTEGER NOT NULL,
    position INTEGER NOT NULL
);

CREATE INDEX idx_bidding_requirements_uploaded_file_id ON bidding_requirements (uploaded_file_id);
