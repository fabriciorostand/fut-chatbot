ALTER TABLE uploaded_files
    ADD COLUMN published_on DATE,
    ADD COLUMN pdf_created_at TIMESTAMP WITH TIME ZONE;
