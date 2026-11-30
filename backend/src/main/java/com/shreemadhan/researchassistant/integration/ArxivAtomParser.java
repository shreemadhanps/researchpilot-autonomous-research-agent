package com.shreemadhan.researchassistant.integration;

import com.shreemadhan.researchassistant.exception.ExternalApiException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses the Atom XML returned by the arXiv API and VALIDATES it.
 * The XML parser is configured securely: DOCTYPE / external entities are forbidden (prevents XXE attacks).
 */
public final class ArxivAtomParser {

    private static final String ATOM = "http://www.w3.org/2005/Atom";
    private static final String ARXIV = "http://arxiv.org/schemas/atom";

    private ArxivAtomParser() {
    }

    public static List<ArxivPaper> parse(String xml) {
        if (xml == null || xml.isBlank()) {
            throw new ExternalApiException("arXiv returned an empty response", true, 200);
        }
        Document doc = parseSecurely(xml);
        Element root = doc.getDocumentElement();
        if (root == null || !"feed".equals(root.getLocalName()) || !ATOM.equals(root.getNamespaceURI())) {
            throw new ExternalApiException("arXiv response is not an Atom feed", false, 200);
        }

        List<ArxivPaper> papers = new ArrayList<>();
        NodeList entries = root.getElementsByTagNameNS(ATOM, "entry");
        for (int i = 0; i < entries.getLength(); i++) {
            Element entry = (Element) entries.item(i);
            String rawId = text(entry, ATOM, "id");

            // arXiv reports query errors as a special entry
            if (rawId.contains("/api/errors")) {
                throw new ExternalApiException("arXiv rejected the query: " + text(entry, ATOM, "summary"), false, 400);
            }

            String title = clean(text(entry, ATOM, "title"), 1000);
            String summary = clean(text(entry, ATOM, "summary"), 20000);

            List<String> authors = new ArrayList<>();
            NodeList authorNodes = entry.getElementsByTagNameNS(ATOM, "author");
            for (int a = 0; a < authorNodes.getLength() && a < 50; a++) {
                String name = clean(text((Element) authorNodes.item(a), ATOM, "name"), 200);
                if (!name.isEmpty()) authors.add(name);
            }

            String pdfUrl = null;
            String absUrl = null;
            NodeList links = entry.getElementsByTagNameNS(ATOM, "link");
            for (int l = 0; l < links.getLength(); l++) {
                Element link = (Element) links.item(l);
                String href = link.getAttribute("href");
                if (!isHttpUrl(href)) continue;
                if ("pdf".equals(link.getAttribute("title"))) pdfUrl = href;
                else if ("alternate".equals(link.getAttribute("rel"))) absUrl = href;
            }

            String category = null;
            NodeList cats = entry.getElementsByTagNameNS(ARXIV, "primary_category");
            if (cats.getLength() > 0) category = clean(((Element) cats.item(0)).getAttribute("term"), 100);

            papers.add(new ArxivPaper(normaliseId(rawId), title, authors, summary,
                    parseDate(text(entry, ATOM, "published")), pdfUrl, absUrl, category));
        }
        return papers;
    }

    /** "http://arxiv.org/abs/2401.01234v2" -> "2401.01234" */
    public static String normaliseId(String rawId) {
        if (rawId == null) return "";
        String id = rawId.trim();
        int idx = id.indexOf("/abs/");
        if (idx >= 0) id = id.substring(idx + 5);
        id = id.replaceAll("v\\d+$", "");
        return id.length() > 100 ? id.substring(0, 100) : id;
    }

    private static Document parseSecurely(String xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature("http://xml.org/sax/features/external-general-entities", false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            DocumentBuilder builder = f.newDocumentBuilder();
            builder.setErrorHandler(null);
            return builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new ExternalApiException("arXiv returned invalid XML: " + e.getMessage(), false, 200, e);
        }
    }

    private static String text(Element parent, String ns, String tag) {
        NodeList list = parent.getElementsByTagNameNS(ns, tag);
        for (int i = 0; i < list.getLength(); i++) {
            Node n = list.item(i);
            if (n.getParentNode() == parent) return n.getTextContent() == null ? "" : n.getTextContent();
        }
        return "";
    }

    /** Collapses whitespace and limits the length. */
    static String clean(String s, int max) {
        if (s == null) return "";
        String c = s.replaceAll("\\s+", " ").trim();
        return c.length() > max ? c.substring(0, max) : c;
    }

    private static boolean isHttpUrl(String s) {
        return s != null && (s.startsWith("https://") || s.startsWith("http://")) && s.length() < 500;
    }

    private static LocalDate parseDate(String s) {
        try {
            return OffsetDateTime.parse(s.trim()).toLocalDate();
        } catch (Exception e) {
            return null;
        }
    }
}
