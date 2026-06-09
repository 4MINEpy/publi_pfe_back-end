package com.tunisys.pfe2026.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tunisys.pfe2026.dto.SuggestedSection;

import dev.langchain4j.model.openai.OpenAiChatModel;

@Service
public class AiService {

    @Autowired
    private OpenAiChatModel chatModel;

    private final ObjectMapper mapper = new ObjectMapper();

    public String ask(String prompt) {
        return chatModel.chat(prompt);
    }

    public List<SuggestedSection> suggestTemplateSections(String name, String description, List<String> existing) {
        if (name == null || name.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String existingBlock = (existing == null || existing.isEmpty())
                ? "(none yet)"
                : String.join(", ", existing);

        String prompt = """
                You are helping a Tunisian engineering team draft a reusable technical-study template.
                Suggest the ONE best next section title (with a one-sentence description) that would
                most strengthen the current structure based on the following:

                Template name: %s
                Template description: %s
                Sections to AVOID — already added OR previously rejected (do NOT repeat them or anything
                semantically similar): %s

                Constraints:
                - Output ONLY valid JSON, no prose, no markdown fences.
                - JSON shape: {"sections":[{"title":"...","description":"..."}]}
                - Return EXACTLY ONE entry in the sections array — the single best next section.
                - Pick whichever section would most improve the template right now, considering what's missing.
                - Title must be concise (2 to 5 words), Title Case, no numbering.
                - Description must be a single sentence (max 20 words).
                - Adapt to the template name; do not give a generic answer.
                """.formatted(
                        name.trim(),
                        description == null || description.isBlank() ? "(not provided)" : description.trim(),
                        existingBlock);

        String raw;
        try {
            raw = chatModel.chat(prompt);
        } catch (Exception e) {
            return Collections.emptyList();
        }
        return parseSuggestions(raw, existing);
    }

    private List<SuggestedSection> parseSuggestions(String raw, List<String> existing) {
        if (raw == null) return Collections.emptyList();
        String cleaned = stripFences(raw).trim();
        int braceStart = cleaned.indexOf('{');
        int braceEnd = cleaned.lastIndexOf('}');
        if (braceStart < 0 || braceEnd < braceStart) return Collections.emptyList();
        String json = cleaned.substring(braceStart, braceEnd + 1);

        List<SuggestedSection> out = new ArrayList<>();
        try {
            JsonNode root = mapper.readTree(json);
            JsonNode sections = root.path("sections");
            if (!sections.isArray()) return Collections.emptyList();

            List<String> existingLower = new ArrayList<>();
            if (existing != null) {
                for (String e : existing) {
                    if (e != null) existingLower.add(e.trim().toLowerCase(Locale.ROOT));
                }
            }
            for (JsonNode node : sections) {
                String title = node.path("title").asText("").trim();
                String desc = node.path("description").asText("").trim();
                if (title.isEmpty()) continue;
                if (existingLower.contains(title.toLowerCase(Locale.ROOT))) continue;
                out.add(new SuggestedSection(title, desc));
                if (out.size() >= 1) break;
            }
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
        return out;
    }

    private String stripFences(String s) {
        String t = s.trim();
        if (t.startsWith("```")) {
            int firstNl = t.indexOf('\n');
            if (firstNl > 0) t = t.substring(firstNl + 1);
            if (t.endsWith("```")) t = t.substring(0, t.length() - 3);
        }
        return t;
    }
}
