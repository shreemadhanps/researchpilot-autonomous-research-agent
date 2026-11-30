package com.shreemadhan.researchassistant.integration;

import com.shreemadhan.researchassistant.exception.ExternalApiException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ArxivAtomParserTest {

    static final String FEED = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom" xmlns:arxiv="http://arxiv.org/schemas/atom">
              <title>arXiv Query</title>
              <entry>
                <id>http://arxiv.org/abs/2401.01234v2</id>
                <published>2024-01-02T18:00:00Z</published>
                <title>A Study of
                   Retrieval Augmented Generation</title>
                <summary>  We study retrieval augmented generation for question answering and show strong results.  </summary>
                <author><name>Ada Lovelace</name></author>
                <author><name>Alan Turing</name></author>
                <link href="http://arxiv.org/abs/2401.01234v2" rel="alternate" type="text/html"/>
                <link title="pdf" href="http://arxiv.org/pdf/2401.01234v2" rel="related" type="application/pdf"/>
                <arxiv:primary_category term="cs.CL" scheme="http://arxiv.org/schemas/atom"/>
              </entry>
            </feed>
            """;

    @Test
    void parsesEntry() {
        List<ArxivPaper> papers = ArxivAtomParser.parse(FEED);
        assertEquals(1, papers.size());
        ArxivPaper p = papers.get(0);
        assertEquals("2401.01234", p.externalId());
        assertEquals("A Study of Retrieval Augmented Generation", p.title());
        assertEquals(List.of("Ada Lovelace", "Alan Turing"), p.authors());
        assertEquals(LocalDate.of(2024, 1, 2), p.publishedDate());
        assertEquals("http://arxiv.org/pdf/2401.01234v2", p.pdfUrl());
        assertEquals("cs.CL", p.primaryCategory());
        assertTrue(p.isValid());
    }

    @Test
    void rejectsNonFeed() {
        assertThrows(ExternalApiException.class, () -> ArxivAtomParser.parse("<html><body>oops</body></html>"));
    }

    @Test
    void rejectsDoctypeToPreventXxe() {
        String evil = "<?xml version=\"1.0\"?><!DOCTYPE foo [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>"
                + "<feed xmlns=\"http://www.w3.org/2005/Atom\"><entry><title>&xxe;</title></entry></feed>";
        assertThrows(ExternalApiException.class, () -> ArxivAtomParser.parse(evil));
    }

    @Test
    void normalisesIds() {
        assertEquals("hep-th/9901001", ArxivAtomParser.normaliseId("http://arxiv.org/abs/hep-th/9901001v3"));
    }
}
