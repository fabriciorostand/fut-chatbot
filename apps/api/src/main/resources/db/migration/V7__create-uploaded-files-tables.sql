CREATE TABLE uploaded_files (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    content_hash VARCHAR(64) NOT NULL UNIQUE,
    uploaded_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE uploaded_file_pages (
    id UUID PRIMARY KEY,
    uploaded_file_id UUID NOT NULL REFERENCES uploaded_files(id) ON DELETE CASCADE,
    page_number INTEGER NOT NULL,
    content TEXT NOT NULL,
    UNIQUE (uploaded_file_id, page_number)
);
