package com.chatbot.licita.domains.uploadedfile.chunk;

import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFilePageEntity;
import com.pgvector.PGvector;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class FileChunkIndex {

    private static final String HAS_CHUNKS = """
            SELECT EXISTS (
                SELECT 1
                FROM uploaded_file_chunks chunk
                JOIN uploaded_file_pages page ON page.id = chunk.uploaded_file_page_id
                WHERE page.uploaded_file_id = ?
            )
            """;

    private static final String INSERT_CHUNK = """
            INSERT INTO uploaded_file_chunks (uploaded_file_page_id, content, embedding)
            VALUES (?, ?, ?)
            """;

    private static final String CLOSEST_CHUNKS = """
            SELECT chunk.id, chunk.content, page.page_number, file.name, file.type
            FROM uploaded_file_chunks chunk
            JOIN uploaded_file_pages page ON page.id = chunk.uploaded_file_page_id
            JOIN uploaded_files file ON file.id = page.uploaded_file_id
            WHERE file.id = ANY (?)
            ORDER BY chunk.embedding <=> ?
            LIMIT ?
            """;

    private final PageSplitter pageSplitter;
    private final EmbeddingModel embeddingModel;
    private final JdbcTemplate jdbcTemplate;

    public void addIfMissing(UploadedFileEntity uploadedFile) {
        if (!contains(uploadedFile.getId())) {
            add(uploadedFile);
        }
    }

    public List<Document> search(String text, List<UUID> fileIds, int limit) {
        PGvector embedding = new PGvector(embeddingModel.embed(text));

        return jdbcTemplate.query(CLOSEST_CHUNKS, this::chunk, fileIds.toArray(UUID[]::new), embedding, limit);
    }

    private boolean contains(UUID uploadedFileId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(HAS_CHUNKS, Boolean.class, uploadedFileId));
    }

    private void add(UploadedFileEntity uploadedFile) {
        List<PageChunk> chunks = uploadedFile.getPages()
                .stream()
                .flatMap(this::chunksOf)
                .toList();

        List<float[]> embeddings = embeddingModel.embed(chunks.stream()
                .map(PageChunk::content)
                .toList());

        jdbcTemplate.batchUpdate(INSERT_CHUNK, IntStream.range(0, chunks.size())
                .mapToObj(position -> rowOf(chunks.get(position), embeddings.get(position)))
                .toList());
    }

    private Stream<PageChunk> chunksOf(UploadedFilePageEntity page) {
        return pageSplitter.split(page.getContent())
                .stream()
                .map(content -> new PageChunk(page.getId(), content));
    }

    private Object[] rowOf(PageChunk chunk, float[] embedding) {
        return new Object[]{chunk.pageId(), chunk.content(), new PGvector(embedding)};
    }

    private Document chunk(ResultSet row, int number) throws SQLException {
        PageReference reference = PageReference.of(row.getString("name"), row.getString("type"), row.getInt("page_number"));

        return Document.builder()
                .id(row.getString("id"))
                .text(row.getString("content"))
                .metadata(reference.toMetadata())
                .build();
    }

}
