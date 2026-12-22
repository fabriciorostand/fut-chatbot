CREATE TABLE bidding_team_roles (
    id UUID PRIMARY KEY,
    uploaded_file_id UUID NOT NULL REFERENCES uploaded_files(id) ON DELETE CASCADE,
    role VARCHAR(200) NOT NULL,
    quantity VARCHAR(200),
    qualifications TEXT NOT NULL,
    proof_moment VARCHAR(20) NOT NULL CHECK (proof_moment IN ('HABILITATION', 'CONTRACT', 'NOT_INFORMED')),
    page INTEGER NOT NULL,
    position INTEGER NOT NULL
);

CREATE INDEX idx_bidding_team_roles_uploaded_file_id ON bidding_team_roles (uploaded_file_id);

UPDATE uploaded_files
SET requirements_read_at = NULL;
