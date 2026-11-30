package com.shreemadhan.researchassistant.integration;

import java.time.LocalDate;
import java.util.List;

/** One paper as parsed from the arXiv Atom feed. */
public record ArxivPaper(
        String externalId,
        String title,
        List<String> authors,
        String summary,
        LocalDate publishedDate,
        String pdfUrl,
        String absUrl,
        String primaryCategory) {

    /** Result verification: a usable record needs an id, a title and an abstract. */
    public boolean isValid() {
        return externalId != null && !externalId.isBlank()
                && title != null && title.length() >= 3
                && summary != null && summary.length() >= 20;
    }

    public String authorsAsText() {
        return authors == null ? "" : String.join(", ", authors);
    }
}
