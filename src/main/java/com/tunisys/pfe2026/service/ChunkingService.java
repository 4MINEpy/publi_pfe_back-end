package com.tunisys.pfe2026.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class ChunkingService {

    private static final int MIN_CHUNK_LENGTH = 100;
    private static final int MAX_CHUNK_LENGTH = 2000;

    public List<String> chunk(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        // Split on double-newline (paragraph boundaries)
        String[] rawParagraphs = text.split("\\n\\s*\\n");
        List<String> paragraphs = new ArrayList<>();
        for (String p : rawParagraphs) {
            String trimmed = p.trim();
            if (!trimmed.isEmpty()) {
                paragraphs.add(trimmed);
            }
        }

        // Merge small paragraphs and split oversized ones
        List<String> chunks = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();

        for (String paragraph : paragraphs) {
            if (paragraph.length() > MAX_CHUNK_LENGTH) {
                // Flush buffer first
                if (!buffer.isEmpty()) {
                    chunks.add(buffer.toString().trim());
                    buffer.setLength(0);
                }
                // Split large paragraph at sentence boundaries
                chunks.addAll(splitAtSentences(paragraph));
            } else if (buffer.length() + paragraph.length() + 1 > MAX_CHUNK_LENGTH) {
                // Buffer would exceed max — flush it
                chunks.add(buffer.toString().trim());
                buffer.setLength(0);
                buffer.append(paragraph);
            } else {
                // Append to buffer
                if (!buffer.isEmpty()) {
                    buffer.append("\n\n");
                }
                buffer.append(paragraph);
            }
        }

        // Flush remaining buffer
        if (!buffer.isEmpty()) {
            chunks.add(buffer.toString().trim());
        }

        // Merge any trailing small chunks with the previous one
        List<String> result = new ArrayList<>();
        for (String chunk : chunks) {
            if (!result.isEmpty() && chunk.length() < MIN_CHUNK_LENGTH) {
                result.set(result.size() - 1, result.getLast() + "\n\n" + chunk);
            } else {
                result.add(chunk);
            }
        }

        return result;
    }

    private List<String> splitAtSentences(String text) {
        List<String> chunks = new ArrayList<>();
        // Split at sentence-ending punctuation followed by whitespace
        String[] sentences = text.split("(?<=[.!?])\\s+");
        StringBuilder buffer = new StringBuilder();

        for (String sentence : sentences) {
            if (buffer.length() + sentence.length() + 1 > MAX_CHUNK_LENGTH && !buffer.isEmpty()) {
                chunks.add(buffer.toString().trim());
                buffer.setLength(0);
            }
            if (!buffer.isEmpty()) {
                buffer.append(" ");
            }
            buffer.append(sentence);
        }

        if (!buffer.isEmpty()) {
            chunks.add(buffer.toString().trim());
        }

        return chunks;
    }
}
