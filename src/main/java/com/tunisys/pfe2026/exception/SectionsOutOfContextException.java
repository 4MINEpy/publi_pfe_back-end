package com.tunisys.pfe2026.exception;

import java.util.List;

/**
 * Thrown when a RAG generation request falls outside the project's knowledge
 * scope — either because the project's topic as a whole is unrelated to Tunisys'
 * delivery scope, or because specific section titles have no support in the KB.
 * The controller surfaces the {@link Reason} so the UI can render the right copy
 * for each case.
 */
public class SectionsOutOfContextException extends RuntimeException {

    /**
     * Why the request was rejected. The two cases need different UI messaging:
     * {@link #PROJECT_OUT_OF_SCOPE} blames the study topic, {@link #SECTIONS_OUT_OF_SCOPE}
     * blames specific sections.
     */
    public enum Reason {
        PROJECT_OUT_OF_SCOPE,
        SECTIONS_OUT_OF_SCOPE
    }

    private final Reason reason;
    private final List<String> outOfContextSections;
    private final double threshold;

    public SectionsOutOfContextException(Reason reason, List<String> outOfContextSections, double threshold) {
        super(reason == Reason.PROJECT_OUT_OF_SCOPE
                ? "Project topic is outside the knowledge base scope."
                : "Some sections are not related to the project's knowledge base: " + outOfContextSections);
        this.reason = reason;
        this.outOfContextSections = List.copyOf(outOfContextSections);
        this.threshold = threshold;
    }

    public Reason getReason() {
        return reason;
    }

    public List<String> getOutOfContextSections() {
        return outOfContextSections;
    }

    public double getThreshold() {
        return threshold;
    }
}
