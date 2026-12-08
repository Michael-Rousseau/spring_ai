package fr.epita.seance1.converter;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownConverterTest {

    private final MarkdownConverter converter = new MarkdownConverter();

    @Test
    void rendersMarkdownFormatting() {
        String html = converter.toHtml("# Title\n\nSome **bold** text.");

        assertThat(html).contains("<h1>Title</h1>").contains("<strong>bold</strong>");
    }

    @Test
    void rendersGfmTables() {
        String html = converter.toHtml("| a | b |\n|---|---|\n| 1 | 2 |");

        assertThat(html).contains("<table>").contains("<td>1</td>");
    }

    @Test
    void escapesRawHtmlFromModelOutput() {
        String html = converter.toHtml("<script>alert('x')</script>");

        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;");
    }

    @Test
    void stripsJavascriptLinks() {
        String html = converter.toHtml("[click](javascript:alert(1))");

        assertThat(html).doesNotContain("javascript:");
    }
}
