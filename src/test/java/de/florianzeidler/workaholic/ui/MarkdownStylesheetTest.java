package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.MarkdownLines.Style;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Der Editor bildet CSS-Klassen aus den Namen der Stil-Werte ("md-" + Name in Kleinbuchstaben,
 * "_" wird "-"). Fehlt die Regel in der CSS-Datei, bleibt die Formatierung ohne Fehler aus.
 */
class MarkdownStylesheetTest {

    /** Stile ohne eigene Regel in markdown-editor.css. */
    private static final Set<Style> WITHOUT_RULE =
            EnumSet.of(Style.NUMBERED, Style.CHECKBOX_OPEN, Style.CHECKBOX_DONE);

    private static String css() throws IOException {
        try (InputStream in = MarkdownEditor.class.getResourceAsStream("markdown-editor.css")) {
            assertThat(in).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void everyStyleHasCssRuleOrIsListedAsException() throws IOException {
        String css = css();
        for (Style style : Style.values()) {
            String styleClass = ".md-" + style.name().toLowerCase(Locale.ROOT).replace('_', '-');
            if (WITHOUT_RULE.contains(style)) {
                assertThat(css).as("%s hat keine Regel", styleClass).doesNotContain(styleClass + " ");
            } else {
                assertThat(css).as("Regel für %s", styleClass).containsPattern(
                        java.util.regex.Pattern.quote(styleClass) + "\\s*\\{");
            }
        }
    }
}
