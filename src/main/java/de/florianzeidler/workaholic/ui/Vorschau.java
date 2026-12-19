package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.Aufloesung;
import de.florianzeidler.workaholic.domain.Wikilinks;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.ListItem;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;

/** Zeigt Markdown formatiert an; Wikilinks sind anklickbar. */
public final class Vorschau extends ScrollPane {

    private static final Parser PARSER = Parser.builder().build();
    private static final String MONO = "Monospaced";

    private final VBox inhalt = new VBox(8);
    private Function<String, Aufloesung> aufloeser = t -> new Aufloesung(null, 0);
    private Consumer<String> beiKlick = t -> {};

    public Vorschau() {
        inhalt.setPadding(new Insets(8));
        setContent(inhalt);
        setFitToWidth(true);
        VBox.setVgrow(this, Priority.ALWAYS);
    }

    public void zeigen(String markdown, Function<String, Aufloesung> aufloeser, Consumer<String> beiKlick) {
        this.aufloeser = aufloeser;
        this.beiKlick = beiKlick;
        inhalt.getChildren().clear();
        bloecke(PARSER.parse(markdown.replace("\r\n", "\n")), inhalt, 0);
    }

    private void bloecke(org.commonmark.node.Node eltern, VBox ziel, int ebene) {
        for (org.commonmark.node.Node n = eltern.getFirstChild(); n != null; n = n.getNext()) {
            Node k = block(n, ebene);
            if (k != null) {
                ziel.getChildren().add(k);
            }
        }
    }

    private Node block(org.commonmark.node.Node n, int ebene) {
        if (n instanceof Heading h) {
            double groesse = Math.max(14, 28 - 3 * h.getLevel());
            return fliesstext(n, Font.font(Font.getDefault().getFamily(), FontWeight.BOLD, groesse));
        }
        if (n instanceof Paragraph) {
            return fliesstext(n, Font.getDefault());
        }
        if (n instanceof FencedCodeBlock f) {
            return codeBlock(f.getLiteral());
        }
        if (n instanceof IndentedCodeBlock c) {
            return codeBlock(c.getLiteral());
        }
        if (n instanceof BulletList || n instanceof OrderedList) {
            VBox liste = new VBox(4);
            int nr = n instanceof OrderedList o && o.getMarkerStartNumber() != null ? o.getMarkerStartNumber() : 1;
            for (org.commonmark.node.Node i = n.getFirstChild(); i != null; i = i.getNext()) {
                VBox teil = new VBox(4);
                bloecke(i, teil, ebene + 1);
                Text marke = new Text(n instanceof OrderedList ? (nr++) + "." : "•");
                HBox zeile = new HBox(6, marke, teil);
                HBox.setHgrow(teil, Priority.ALWAYS);
                liste.getChildren().add(zeile);
            }
            liste.setPadding(new Insets(0, 0, 0, 12));
            return liste;
        }
        if (n instanceof BlockQuote) {
            VBox zitat = new VBox(4);
            bloecke(n, zitat, ebene + 1);
            zitat.setPadding(new Insets(0, 0, 0, 10));
            zitat.setStyle("-fx-border-color: #aaaaaa; -fx-border-width: 0 0 0 3;");
            return zitat;
        }
        if (n instanceof ThematicBreak) {
            return new Separator();
        }
        if (n instanceof ListItem) {
            VBox teil = new VBox(4);
            bloecke(n, teil, ebene);
            return teil;
        }
        return null;
    }

    private Node codeBlock(String literal) {
        Text t = new Text(literal.stripTrailing());
        t.setFont(Font.font(MONO));
        VBox box = new VBox(t);
        box.setPadding(new Insets(6));
        box.setStyle("-fx-background-color: #eeeeee;");
        return box;
    }

    private TextFlow fliesstext(org.commonmark.node.Node block, Font basis) {
        TextFlow flow = new TextFlow();
        inline(block, flow, basis);
        return flow;
    }

    private void inline(org.commonmark.node.Node eltern, TextFlow flow, Font font) {
        for (org.commonmark.node.Node n = eltern.getFirstChild(); n != null; n = n.getNext()) {
            if (n instanceof org.commonmark.node.Text t) {
                text(t.getLiteral(), flow, font);
            } else if (n instanceof Code c) {
                Text t = new Text(c.getLiteral());
                t.setFont(Font.font(MONO, font.getSize()));
                flow.getChildren().add(t);
            } else if (n instanceof Emphasis) {
                inline(n, flow, Font.font(font.getFamily(), weight(font), FontPosture.ITALIC, font.getSize()));
            } else if (n instanceof StrongEmphasis) {
                inline(n, flow, Font.font(font.getFamily(), FontWeight.BOLD, posture(font), font.getSize()));
            } else if (n instanceof SoftLineBreak) {
                flow.getChildren().add(new Text(" "));
            } else if (n instanceof HardLineBreak) {
                flow.getChildren().add(new Text("\n"));
            } else {
                inline(n, flow, font);
            }
        }
    }

    private static FontWeight weight(Font f) {
        return f.getStyle().toLowerCase().contains("bold") ? FontWeight.BOLD : FontWeight.NORMAL;
    }

    private static FontPosture posture(Font f) {
        return f.getStyle().toLowerCase().contains("italic") ? FontPosture.ITALIC : FontPosture.REGULAR;
    }

    /** Zerlegt Text in normale Stücke und Wikilinks. */
    private void text(String s, TextFlow flow, Font font) {
        List<Wikilinks.Link> links = Wikilinks.finden(s);
        int pos = 0;
        for (Wikilinks.Link l : links) {
            roh(s.substring(pos, l.start()), flow, font);
            flow.getChildren().add(linkKnoten(l));
            pos = l.ende();
        }
        roh(s.substring(pos), flow, font);
    }

    private static void roh(String s, TextFlow flow, Font font) {
        if (!s.isEmpty()) {
            Text t = new Text(s);
            t.setFont(font);
            flow.getChildren().add(t);
        }
    }

    private Node linkKnoten(Wikilinks.Link l) {
        Aufloesung a = aufloeser.apply(l.ziel());
        Hyperlink h = new Hyperlink(l.anzeige());
        h.setPadding(Insets.EMPTY);
        h.getStyleClass().add("wikilink");
        if (a.fehlt()) {
            h.getStyleClass().add("wikilink-fehlt");
            h.setStyle("-fx-text-fill: #c0392b; -fx-font-style: italic;");
            h.setTooltip(new Tooltip("Keine Notiz „" + l.ziel() + "“ – Klick legt sie an"));
        } else if (a.mehrdeutig()) {
            h.getStyleClass().add("wikilink-mehrdeutig");
            h.setStyle("-fx-text-fill: #b9770e;");
            h.setTooltip(new Tooltip(hinweisMehrdeutig(l.ziel(), a.treffer())));
        }
        h.setOnAction(e -> beiKlick.accept(l.ziel()));
        return h;
    }

    static String hinweisMehrdeutig(String titel, int treffer) {
        return treffer + " Notizen heißen „" + titel + "“ – geöffnet wird die zuletzt geänderte.";
    }
}
