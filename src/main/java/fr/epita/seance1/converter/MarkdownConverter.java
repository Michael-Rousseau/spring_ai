package fr.epita.seance1.converter;

import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.Extension;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MarkdownConverter {

    private final List<Extension> extensions =
            List.of(TablesExtension.create());

    private final Parser parser = Parser.builder()
            .extensions(extensions)
            .build();

    private final HtmlRenderer renderer = HtmlRenderer.builder()
            .extensions(extensions)
            .escapeHtml(true)
            .sanitizeUrls(true)
            .build();

    public String toHtml(String markdown) {
        return renderer.render(parser.parse(markdown));
    }
}
