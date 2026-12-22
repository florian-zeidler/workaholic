package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.Aufloesung;
import de.florianzeidler.workaholic.domain.MarkdownZeilen;
import de.florianzeidler.workaholic.domain.MarkdownZeilen.Stil;
import de.florianzeidler.workaholic.domain.MarkdownZeilen.ZeilenArt;
import de.florianzeidler.workaholic.domain.Wikilinks;
import de.florianzeidler.workaholic.domain.ZeilenAnzeige;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.fxmisc.richtext.StyleClassedTextArea;
import org.fxmisc.richtext.util.UndoUtils;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;
import org.fxmisc.richtext.model.TwoDimensional.Bias;


/**
 * Editor mit Live-Vorschau: Markdown wird formatiert angezeigt, nur die Zeile der Schreibmarke
 * (bei Auswahl alle Zeilen der Auswahl, in Code-Blöcken der ganze Block) zeigt den rohen Text.
 *
 * <p>Der Markdown-Text liegt zeilenweise im Modell ({@link #getMarkdown()}). Die Fläche zeigt für
 * formatierte Zeilen einen daraus abgeleiteten Anzeigetext ohne Markierungen. Bearbeitet werden
 * kann nur, wo die Zeile roh ist; die Anzeige verändert den Inhalt nie.
 */
public final class MarkdownEditor extends StyleClassedTextArea {

    private static final int MAX_SCHNAPPSCHUESSE = 100;
    private static final long ZUSAMMENFASSEN_MS = 1000;

    private record Schnappschuss(String markdown, int zeile, int spalte) {}

    private List<String> quelle = new ArrayList<>(List.of(""));
    private List<ZeilenArt> artStil = new ArrayList<>(Collections.singletonList(null));
    private ZeilenArt[] arten = {ZeilenArt.NORMAL};
    private final TreeSet<Integer> schmutzig = new TreeSet<>();
    private int rohVon;
    private int rohBis;
    private int zusatz = -1;
    private boolean intern;
    private boolean geplant;
    private Consumer<String> linkHandler = t -> {};
    private Function<String, Aufloesung> aufloeser = t -> new Aufloesung(null, 1);

    private final Deque<Schnappschuss> rueckgaengig = new ArrayDeque<>();
    private final Deque<Schnappschuss> wiederholen = new ArrayDeque<>();
    private long letzterSchnappschuss;

    public MarkdownEditor() {
        getStylesheets().add(MarkdownEditor.class.getResource("markdown-editor.css").toExternalForm());
        setWrapText(true);
        // Eigener Verlauf: der eingebaute würde die Umschaltung roh/formatiert mit zurücknehmen.
        setUndoManager(UndoUtils.noOpUndoManager());
        plainTextChanges().subscribe(this::beiAenderung);
        caretPositionProperty().addListener((o, a, b) -> planen());
        anchorProperty().addListener((o, a, b) -> planen());
        addEventFilter(MouseEvent.MOUSE_PRESSED, this::beiMaus);
        addEventFilter(KeyEvent.KEY_PRESSED, this::beiTaste);
        setMarkdown("");
    }

    // ---------------------------------------------------------------- API

    /** Der unveränderte Markdown-Text. */
    public String getMarkdown() {
        return String.join("\n", quelle);
    }

    /** Ersetzt den Inhalt; die Schreibmarke steht danach am Anfang. */
    public void setMarkdown(String text) {
        rueckgaengig.clear();
        wiederholen.clear();
        laden(text);
    }

    /** Wird mit dem Titel aufgerufen, wenn ein formatierter Wikilink angeklickt wird. */
    public void setLinkHandler(Consumer<String> handler) {
        this.linkHandler = handler;
    }

    /** Löst Wikilink-Ziele für die Einfärbung (fehlend/mehrdeutig) auf. */
    public void setAufloeser(Function<String, Aufloesung> aufloeser) {
        this.aufloeser = aufloeser;
        neuStilen();
    }

    /** Zeichnet alle Zeilen neu, z. B. wenn sich Notizen geändert haben. */
    public void neuStilen() {
        for (int i = 0; i < artStil.size(); i++) {
            artStil.set(i, null);
        }
        abgleichen();
    }

    /** Ob die Zeile gerade roh angezeigt wird. */
    public boolean istRoh(int zeile) {
        return zeile >= rohVon && zeile <= rohBis;
    }

    /** Angezeigter Text der Zeile (roh oder formatiert). */
    public String anzeigeText(int zeile) {
        return getParagraph(zeile).getText();
    }

    // ---------------------------------------------------------------- Laden

    private void laden(String text) {
        intern = true;
        try {
            quelle = MarkdownZeilen.zeilen(text);
            artStil = new ArrayList<>(Collections.nCopies(quelle.size(), (ZeilenArt) null));
            arten = MarkdownZeilen.arten(quelle);
            replaceText(0, getLength(), String.join("\n", quelle));
            moveTo(0);
            rohVon = 0;
            rohBis = quelle.size() - 1;
            schmutzig.clear();
        } finally {
            intern = false;
        }
        abgleichen();
    }

    // ---------------------------------------------------------------- Änderungen

    private void beiAenderung(org.fxmisc.richtext.model.PlainTextChange ch) {
        if (intern) {
            return;
        }
        int pos = ch.getPosition();
        int entfernt = zaehlen(ch.getRemoved());
        int delta = zaehlen(ch.getInserted()) - entfernt;
        int start = offsetToPosition(pos, Bias.Forward).getMajor();
        if (start < rohVon || start + entfernt > rohBis) {
            // Sollte nicht vorkommen: Änderung außerhalb der rohen Zeilen verwerfen.
            Platform.runLater(() -> laden(getMarkdown()));
            return;
        }
        schnappschussMerken(ch, start, pos);
        int neuBis = rohBis + delta;
        List<String> neu = new ArrayList<>();
        for (int i = rohVon; i <= neuBis; i++) {
            neu.add(getParagraph(i).getText());
        }
        quelle.subList(rohVon, rohBis + 1).clear();
        quelle.addAll(rohVon, neu);
        artStil.subList(rohVon, rohBis + 1).clear();
        artStil.addAll(rohVon, Collections.nCopies(neu.size(), (ZeilenArt) null));
        for (int i = rohVon; i <= neuBis; i++) {
            schmutzig.add(i);
        }
        rohBis = neuBis;
        planen();
    }

    private static int zaehlen(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '\n') {
                n++;
            }
        }
        return n;
    }

    private void schnappschussMerken(org.fxmisc.richtext.model.PlainTextChange ch, int zeile, int pos) {
        long jetzt = System.currentTimeMillis();
        boolean neueZeile = ch.getInserted().indexOf('\n') >= 0 || ch.getRemoved().indexOf('\n') >= 0;
        wiederholen.clear();
        if (rueckgaengig.isEmpty() || neueZeile || jetzt - letzterSchnappschuss > ZUSAMMENFASSEN_MS) {
            int spalte = pos - position(zeile, 0).toOffset();
            rueckgaengig.push(new Schnappschuss(getMarkdown(), zeile, spalte));
            while (rueckgaengig.size() > MAX_SCHNAPPSCHUESSE) {
                rueckgaengig.removeLast();
            }
        }
        letzterSchnappschuss = jetzt;
    }

    private void zuruecksetzen(Deque<Schnappschuss> von, Deque<Schnappschuss> nach) {
        if (von.isEmpty()) {
            return;
        }
        abgleichen();
        int zeile = getCurrentParagraph();
        Schnappschuss jetzt = new Schnappschuss(getMarkdown(), zeile, getCaretColumn());
        Schnappschuss s = von.pop();
        nach.push(jetzt);
        laden(s.markdown());
        int z = Math.min(s.zeile(), quelle.size() - 1);
        moveTo(z, Math.min(s.spalte(), quelle.get(z).length()));
        abgleichen();
    }

    // ---------------------------------------------------------------- Abgleich Anzeige <-> Modell

    private void planen() {
        if (intern || geplant) {
            return;
        }
        geplant = true;
        Platform.runLater(this::abgleichen);
    }

    private ZeilenAnzeige darstellen(int i, boolean roh) {
        String z = quelle.get(i);
        var bereiche = MarkdownZeilen.zerlegen(z, arten[i]);
        return roh ? ZeilenAnzeige.roh(z, bereiche) : ZeilenAnzeige.von(z, bereiche);
    }

    /** Bringt die Anzeige in Einklang mit Schreibmarke, Auswahl und Modell. */
    void abgleichen() {
        geplant = false;
        if (intern || getParagraphs().size() != quelle.size()) {
            return;
        }
        intern = true;
        try {
            arten = MarkdownZeilen.arten(quelle);
            int n = quelle.size();
            int ap = offsetToPosition(getAnchor(), Bias.Forward).getMajor();
            int acol = offsetToPosition(getAnchor(), Bias.Forward).getMinor();
            int cp = getCurrentParagraph();
            int ccol = getCaretColumn();
            int von = Math.min(ap, cp);
            int bis = Math.max(ap, cp);
            if (zusatz >= 0) {
                von = Math.min(von, zusatz);
                bis = Math.max(bis, zusatz);
            }
            von = MarkdownZeilen.blockGrenzen(arten, von)[0];
            bis = MarkdownZeilen.blockGrenzen(arten, bis)[1];

            TreeSet<Integer> zeilen = new TreeSet<>(schmutzig);
            for (int i = 0; i < n; i++) {
                boolean alt = i >= rohVon && i <= rohBis;
                boolean neu = i >= von && i <= bis;
                if (alt != neu || artStil.get(i) != arten[i]) {
                    zeilen.add(i);
                }
            }
            if (zeilen.isEmpty()) {
                rohVon = von;
                rohBis = bis;
                return;
            }
            int acolNeu = acol;
            int ccolNeu = ccol;
            // Schreibmarke über die Umschaltung roh <-> formatiert retten
            if (zeilen.contains(ap)) {
                acolNeu = umrechnen(ap, acol, von, bis);
            }
            if (zeilen.contains(cp)) {
                ccolNeu = umrechnen(cp, ccol, von, bis);
            }
            // Zusammenhängende Läufe von hinten nach vorn ersetzen
            List<int[]> laeufe = new ArrayList<>();
            for (int i : zeilen) {
                int[] letzter = laeufe.isEmpty() ? null : laeufe.get(laeufe.size() - 1);
                if (letzter != null && letzter[1] == i - 1) {
                    letzter[1] = i;
                } else {
                    laeufe.add(new int[] {i, i});
                }
            }
            for (int k = laeufe.size() - 1; k >= 0; k--) {
                laufErsetzen(laeufe.get(k)[0], laeufe.get(k)[1], von, bis);
            }
            for (int i : zeilen) {
                artStil.set(i, arten[i]);
            }
            schmutzig.clear();
            rohVon = von;
            rohBis = bis;
            // Das Ersetzen von Text kann die Schreibmarke verschieben: immer wiederherstellen.
            int a = position(ap, acolNeu).toOffset();
            int c = position(cp, ccolNeu).toOffset();
            if (a != getAnchor() || c != getCaretPosition()) {
                if (a == c) {
                    moveTo(c);
                } else {
                    selectRange(a, c);
                }
            }
        } finally {
            intern = false;
        }
    }

    /** Spalte einer Zeile nach dem Umschalten (alter Zustand: rohVon..rohBis). */
    private int umrechnen(int zeile, int spalte, int neuVon, int neuBis) {
        boolean warRoh = zeile >= rohVon && zeile <= rohBis;
        boolean istRoh = zeile >= neuVon && zeile <= neuBis;
        if (warRoh == istRoh) {
            return spalte;
        }
        String z = quelle.get(zeile);
        if (warRoh) {
            return darstellen(zeile, false).anzeigeVersatz(Math.min(spalte, z.length()));
        }
        ZeilenArt alt = artStil.get(zeile);
        ZeilenArt merk = arten[zeile];
        arten[zeile] = alt == null ? merk : alt;
        try {
            return darstellen(zeile, false).quellVersatz(spalte);
        } finally {
            arten[zeile] = merk;
        }
    }

    private void laufErsetzen(int a, int b, int neuVon, int neuBis) {
        StringBuilder text = new StringBuilder();
        StyleSpansBuilder<Collection<String>> spans = new StyleSpansBuilder<>();
        boolean leer = true;
        for (int i = a; i <= b; i++) {
            boolean roh = i >= neuVon && i <= neuBis;
            ZeilenAnzeige z = darstellen(i, roh);
            if (i > a) {
                text.append('\n');
                spans.add(List.of(), 1);
                leer = false;
            }
            text.append(z.text());
            List<Wikilinks.Link> links = z.laeufe().stream().anyMatch(l -> l.stile().contains(Stil.WIKILINK))
                    ? Wikilinks.finden(quelle.get(i)) : List.of();
            int pos = 0;
            for (ZeilenAnzeige.Lauf l : z.laeufe()) {
                if (l.ende() > l.start()) {
                    spans.add(klassen(z, l, links), l.ende() - l.start());
                    pos = l.ende();
                    leer = false;
                }
            }
            if (pos < z.text().length()) {
                spans.add(List.of(), z.text().length() - pos);
                leer = false;
            }
        }
        int start = position(a, 0).toOffset();
        int ende = start;
        for (int i = a; i <= b; i++) {
            ende += getParagraph(i).length();
        }
        ende += b - a;
        String neu = text.toString();
        if (!getText(start, ende).equals(neu)) {
            replaceText(start, ende, neu);
        }
        if (!leer) {
            setStyleSpans(start, spans.create());
        }
    }

    private List<String> klassen(ZeilenAnzeige z, ZeilenAnzeige.Lauf l, List<Wikilinks.Link> links) {
        List<String> k = new ArrayList<>();
        for (Stil s : l.stile()) {
            k.add("md-" + s.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
        }
        if (l.markierung()) {
            k.add("md-markierung");
        }
        if (l.stile().contains(Stil.WIKILINK)) {
            int q = z.quellVersatz(l.start());
            for (Wikilinks.Link w : links) {
                if (q >= w.start() && q < w.ende()) {
                    k.add("wikilink");
                    Aufloesung a = aufloeser.apply(w.ziel());
                    if (a.fehlt()) {
                        k.add("wikilink-fehlt");
                    } else if (a.mehrdeutig()) {
                        k.add("wikilink-mehrdeutig");
                    }
                    break;
                }
            }
        }
        return k;
    }

    // ---------------------------------------------------------------- Maus

    private void beiMaus(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY || e.getClickCount() != 1 || e.isShiftDown()) {
            return;
        }
        var treffer = hit(e.getX(), e.getY()).getCharacterIndex();
        if (treffer.isEmpty()) {
            return;
        }
        var p = offsetToPosition(treffer.getAsInt(), Bias.Forward);
        if (klick(p.getMajor(), p.getMinor())) {
            e.consume();
        }
    }

    /** Klick auf Zeichen {@code spalte} der Anzeigezeile; true, wenn er einen Link oder eine Checkbox traf. */
    boolean klick(int zeile, int spalte) {
        abgleichen();
        if (zeile < 0 || zeile >= quelle.size() || istRoh(zeile)) {
            return false;
        }
        ZeilenAnzeige z = darstellen(zeile, false);
        var stile = z.stileAn(spalte);
        if (stile.contains(Stil.CHECKBOX_OFFEN) || stile.contains(Stil.CHECKBOX_ERLEDIGT)) {
            checkboxUmschalten(zeile, z.checkboxQuellIndex());
            return true;
        }
        if (stile.contains(Stil.WIKILINK)) {
            int q = z.quellVersatz(spalte);
            for (Wikilinks.Link w : Wikilinks.finden(quelle.get(zeile))) {
                if (q >= w.start() && q < w.ende()) {
                    linkHandler.accept(w.ziel());
                    return true;
                }
            }
        }
        return false;
    }

    private void checkboxUmschalten(int zeile, int index) {
        if (index < 0) {
            return;
        }
        StringBuilder sb = new StringBuilder(quelle.get(zeile));
        sb.setCharAt(index, sb.charAt(index) == ' ' ? 'x' : ' ');
        quelle.set(zeile, sb.toString());
        schmutzig.add(zeile);
        abgleichen();
    }

    // ---------------------------------------------------------------- Tasten

    private void beiTaste(KeyEvent e) {
        if (new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN).match(e)) {
            zuruecksetzen(rueckgaengig, wiederholen);
            e.consume();
            return;
        }
        if (new KeyCodeCombination(KeyCode.Y, KeyCombination.SHORTCUT_DOWN).match(e)
                || new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN)
                        .match(e)) {
            zuruecksetzen(wiederholen, rueckgaengig);
            e.consume();
            return;
        }
        if (getSelection().getLength() != 0) {
            return;
        }
        int zeile = getCurrentParagraph();
        if (e.getCode() == KeyCode.BACK_SPACE && getCaretColumn() == 0 && zeile > 0) {
            // Zeilenumbruch löschen: die Vorzeile muss dazu roh sein
            abgleichen();
            zusatz = zeile - 1;
            abgleichen();
            zusatz = -1;
            int p = position(zeile, 0).toOffset();
            deleteText(p - 1, p);
            e.consume();
        } else if (e.getCode() == KeyCode.DELETE && zeile < quelle.size() - 1
                && getCaretColumn() == getParagraph(zeile).length()) {
            abgleichen();
            zusatz = zeile + 1;
            abgleichen();
            zusatz = -1;
            int p = position(zeile, getParagraph(zeile).length()).toOffset();
            deleteText(p, p + 1);
            e.consume();
        }
    }
}
