ALTER TABLE uploaded_files
    ADD COLUMN inconsistencies_read_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE bidding_inconsistencies (
    id UUID PRIMARY KEY,
    uploaded_file_id UUID NOT NULL REFERENCES uploaded_files(id) ON DELETE CASCADE,
    page INTEGER NOT NULL,
    excerpt TEXT NOT NULL,
    other_uploaded_file_id UUID REFERENCES uploaded_files(id) ON DELETE CASCADE,
    other_page INTEGER,
    other_excerpt TEXT,
    description TEXT NOT NULL,
    proposal_effect TEXT NOT NULL,
    position INTEGER NOT NULL
);

CREATE INDEX idx_bidding_inconsistencies_uploaded_file_id ON bidding_inconsistencies (uploaded_file_id);
CREATE INDEX idx_bidding_inconsistencies_other_uploaded_file_id ON bidding_inconsistencies (other_uploaded_file_id);
