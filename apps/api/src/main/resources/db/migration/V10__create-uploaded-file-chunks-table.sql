CREATE TABLE uploaded_file_chunks (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    uploaded_file_page_id UUID NOT NULL REFERENCES uploaded_file_pages(id) ON DELETE CASCADE,
    content TEXT NOT NULL,
    embedding VECTOR(1024) NOT NULL
);

CREATE INDEX idx_uploaded_file_chunks_uploaded_file_page_id ON uploaded_file_chunks (uploaded_file_page_id);
