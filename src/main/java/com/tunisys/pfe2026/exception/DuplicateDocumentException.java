package com.tunisys.pfe2026.exception;

/**
 * Raised when an upload's content matches a document already in the
 * corpus (active or archived). Surfaces as HTTP 409 Conflict via
 * GlobalExceptionHandler. The payload carries the existing document's
 * id, title and archive flag so the UI can tell the admin which doc
 * collided and offer to restore an archived original instead of
 * re-uploading.
 */
public class DuplicateDocumentException extends RuntimeException {

    private final Long existingDocumentId;
    private final String existingDocumentTitle;
    private final boolean existingIsArchived;

    public DuplicateDocumentException(Long existingDocumentId,
                                      String existingDocumentTitle,
                                      boolean existingIsArchived) {
        super(buildMessage(existingDocumentTitle, existingIsArchived));
        this.existingDocumentId = existingDocumentId;
        this.existingDocumentTitle = existingDocumentTitle;
        this.existingIsArchived = existingIsArchived;
    }

    public Long getExistingDocumentId() { return existingDocumentId; }
    public String getExistingDocumentTitle() { return existingDocumentTitle; }
    public boolean isExistingIsArchived() { return existingIsArchived; }

    private static String buildMessage(String title, boolean archived) {
        return archived
                ? "A document with identical content was previously archived: '" + title +
                  "'. Restore it from the archive instead of re-uploading."
                : "A document with identical content already exists: '" + title + "'.";
    }
}
