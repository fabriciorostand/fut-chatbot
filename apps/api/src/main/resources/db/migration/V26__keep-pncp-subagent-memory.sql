ALTER TABLE spring_ai_chat_memory
    ALTER COLUMN conversation_id TYPE VARCHAR(41);

CREATE OR REPLACE FUNCTION delete_chat_memory() RETURNS TRIGGER AS $$
BEGIN
    DELETE FROM spring_ai_chat_memory m
    USING deleted_chats d
    WHERE m.conversation_id IN (d.id::text, 'pncp-' || d.id::text);

    RETURN NULL;
END;
$$ LANGUAGE plpgsql;
