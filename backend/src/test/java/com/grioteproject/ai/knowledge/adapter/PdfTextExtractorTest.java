package com.grioteproject.ai.knowledge.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.grioteproject.ai.knowledge.domain.ExtractedText;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PdfTextExtractorTest {

    private final PdfTextExtractor extractor = new PdfTextExtractor();

    @Test
    @DisplayName("reads one part per page, with the outline entry covering it")
    void pagesAndOutline() throws IOException {
        byte[] pdf = pdf(List.of(
                        List.of("Introduction generale du memoire."),
                        List.of("Le protocole regroupe les messages."),
                        List.of("Il reduit la consom-", "mation de moitie.")),
                List.of(new Heading("1 Introduction", 0), new Heading("2 Methode", 1)));

        ExtractedText text = extractor.extract("application/pdf", pdf);

        assertThat(text.parts()).extracting(ExtractedText.Part::page).containsExactly(1, 2, 3);
        assertThat(text.parts()).extracting(ExtractedText.Part::heading).containsExactly("1 Introduction", "2 Methode", "2 Methode");
        assertThat(text.parts().getLast().text()).isEqualTo("Il reduit la consommation de moitie.");
    }

    @Test
    @DisplayName("refuses a PDF without a text layer, such as a scan")
    void refusesScan() throws IOException {
        byte[] blank = pdf(List.of(List.of(), List.of()), List.of());

        assertThatThrownBy(() -> extractor.extract("application/pdf", blank))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OCR");
    }

    @Test
    @DisplayName("joins the lines of a paragraph, keeps paragraphs apart and mends cut words")
    void cleansLayout() {
        assertThat(PdfTextExtractor.clean("Un   texte sur\ndeux lignes.\n\n\n\nUn autre para-\ngraphe."))
                .isEqualTo("Un texte sur deux lignes.\n\nUn autre paragraphe.");
        assertThat(extractor.supports("application/pdf")).isTrue();
        assertThat(extractor.supports("text/markdown")).isFalse();
    }

    private record Heading(String title, int pageIndex) {
    }

    private static byte[] pdf(List<List<String>> pages, List<Heading> headings) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (List<String> lines : pages) {
                PDPage page = new PDPage();
                document.addPage(page);
                if (lines.isEmpty()) {
                    continue;
                }
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(font, 12);
                    content.setLeading(14);
                    content.newLineAtOffset(72, 700);
                    for (String line : lines) {
                        content.showText(line);
                        content.newLine();
                    }
                    content.endText();
                }
            }
            if (!headings.isEmpty()) {
                PDDocumentOutline outline = new PDDocumentOutline();
                for (Heading heading : headings) {
                    PDPageFitDestination destination = new PDPageFitDestination();
                    destination.setPage(document.getPage(heading.pageIndex()));
                    PDOutlineItem item = new PDOutlineItem();
                    item.setTitle(heading.title());
                    item.setDestination(destination);
                    outline.addLast(item);
                }
                document.getDocumentCatalog().setDocumentOutline(outline);
            }
            document.save(out);
            return out.toByteArray();
        }
    }
}
