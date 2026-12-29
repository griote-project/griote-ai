package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.domain.ExtractedText;
import com.grioteproject.ai.knowledge.port.TextExtractor;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.core.io.ByteArrayResource;

/**
 * PDF text through the Spring AI page reader (PDFBox), one part per page, so that a citation
 * names its page. When the PDF has an outline (the bookmarks of most theses), each page also
 * carries the heading of the section it falls in. The PDF is parsed once for both.
 *
 * <p>A PDF without a text layer, a scan, is refused: OCR is not part of the ingestion yet.
 */
public class PdfTextExtractor implements TextExtractor {

    static final String PDF = "application/pdf";
    private static final Pattern RUNS_OF_SPACES = Pattern.compile("[ \\t\\u00A0]{2,}");
    private static final Pattern HYPHENATED_LINE_END = Pattern.compile("(\\p{L})-\\n(\\p{Ll})");
    private static final Pattern LINE_INSIDE_PARAGRAPH = Pattern.compile("(?<!\\n)\\n(?!\\n)");

    @Override
    public boolean supports(String mediaType) {
        return PDF.equals(mediaType);
    }

    @Override
    public ExtractedText extract(String mediaType, byte[] content) {
        OutlinedPageReader reader = new OutlinedPageReader(content);
        try {
            NavigableMap<Integer, String> headings = reader.headingsByPage();
            List<ExtractedText.Part> parts = new ArrayList<>();
            for (Document page : reader.get()) {
                Object number = page.getMetadata().get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER);
                int pageNumber = number instanceof Number value ? value.intValue() : parts.size() + 1;
                Map.Entry<Integer, String> heading = headings.floorEntry(pageNumber);
                parts.add(new ExtractedText.Part(heading == null ? null : heading.getValue(), pageNumber, clean(page.getText())));
            }
            ExtractedText text = new ExtractedText(parts);
            if (text.isBlank()) {
                throw new IllegalStateException("the PDF has no text layer (a scan): OCR is not available");
            }
            return text;
        } finally {
            reader.close();
        }
    }

    /**
     * The layout reader keeps columns with spaces and breaks every line: paragraphs are joined
     * back, words cut at a line end are mended, and runs of spaces become one.
     */
    static String clean(String text) {
        if (text == null) {
            return "";
        }
        String lines = text.replace("\r\n", "\n").lines().map(String::strip).reduce((a, b) -> a + "\n" + b).orElse("");
        lines = HYPHENATED_LINE_END.matcher(lines).replaceAll("$1$2");
        lines = LINE_INSIDE_PARAGRAPH.matcher(lines).replaceAll(" ");
        return RUNS_OF_SPACES.matcher(lines).replaceAll(" ").replaceAll("\\n{3,}", "\n\n").strip();
    }

    /** The Spring AI reader, with access to the parsed document for its outline. */
    private static final class OutlinedPageReader extends PagePdfDocumentReader {

        OutlinedPageReader(byte[] content) {
            super(new ByteArrayResource(content), PdfDocumentReaderConfig.builder()
                    .withPageExtractedTextFormatter(new ExtractedTextFormatter.Builder().withLeftAlignment(true).build())
                    .withPagesPerDocument(1)
                    .build());
        }

        /** The first page of each outline entry, deepest entry winning on a shared page. */
        NavigableMap<Integer, String> headingsByPage() {
            NavigableMap<Integer, String> headings = new TreeMap<>();
            if (document.getDocumentCatalog().getDocumentOutline() != null) {
                walk(document, document.getDocumentCatalog().getDocumentOutline(), headings);
            }
            return headings;
        }

        private static void walk(PDDocument document, PDOutlineNode node, NavigableMap<Integer, String> headings) {
            for (PDOutlineItem item : node.children()) {
                try {
                    var target = item.findDestinationPage(document);
                    int page = target == null ? 0 : document.getPages().indexOf(target) + 1;
                    if (page > 0 && item.getTitle() != null && !item.getTitle().isBlank()) {
                        // Children are walked after their parent: a deeper entry on the same page wins.
                        headings.put(page, item.getTitle().strip());
                    }
                } catch (IOException ignored) {
                    // An outline entry that points nowhere names no page; the text is still read.
                }
                walk(document, item, headings);
            }
        }

        void close() {
            try {
                document.close();
            } catch (IOException ignored) {
                // Nothing is written: closing only frees memory.
            }
        }
    }
}
