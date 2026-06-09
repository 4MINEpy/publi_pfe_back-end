package com.tunisys.pfe2026.dto;

import java.util.List;

import lombok.Data;

@Data
public class RagRequest {
    private String question;
    private String category;

    /**
     * Optional list of section titles the caller is asking the AI to generate.
     * When provided, the RAG service validates each one against the knowledge
     * base and rejects the request if any section falls outside the project's
     * scope. Left null/empty for free-form questions.
     */
    private List<String> sections;

    /**
     * Optional project context — typically the study title + objectives + tech
     * stack. Prepended to each section title before the in-context check so
     * generic titles like "Introduction" or "Examples" can still match the KB
     * via the surrounding topic. Without this, generic section labels would
     * always be flagged as out-of-context.
     */
    private String projectContext;
}
