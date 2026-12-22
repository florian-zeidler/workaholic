package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.LinkResolution;
import de.florianzeidler.workaholic.domain.MarkdownLines;
import de.florianzeidler.workaholic.domain.MarkdownLines.Style;
import de.florianzeidler.workaholic.domain.MarkdownLines.LineKind;
import de.florianzeidler.workaholic.domain.Wikilinks;
import de.florianzeidler.workaholic.domain.LineDisplay;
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

    private static final int MAX_SNAPSHOTS = 100;
    private static final long MERGE_WINDOW_MS = 1000;

    private record Snapshot(String markdown, int line, int column) {}

    private List<String> source = new ArrayList<>(List.of(""));
    private List<LineKind> styledKinds = new ArrayList<>(Collections.singletonList(null));
    private LineKind[] kinds = {LineKind.NORMAL};
    private final TreeSet<Integer> dirty = new TreeSet<>();
    private int rawFrom;
    private int rawTo;
    private int extraLine = -1;
    private boolean internal;
    private boolean scheduled;
    private Consumer<String> linkHandler = t -> {};
    private Function<String, LinkResolution> resolver = t -> new LinkResolution(null, 1);

    private final Deque<Snapshot> undoStack = new ArrayDeque<>();
    private final Deque<Snapshot> redoStack = new ArrayDeque<>();
    private long lastSnapshot;

    public MarkdownEditor() {
        getStylesheets().add(MarkdownEditor.class.getResource("markdown-editor.css").toExternalForm());
        setWrapText(true);
        // Eigener Verlauf: der eingebaute würde die Umschaltung roh/formatiert mit zurücknehmen.
        setUndoManager(UndoUtils.noOpUndoManager());
        plainTextChanges().subscribe(this::onChange);
        caretPositionProperty().addListener((o, a, b) -> scheduleSync());
        anchorProperty().addListener((o, a, b) -> scheduleSync());
        addEventFilter(MouseEvent.MOUSE_PRESSED, this::onMouse);
        addEventFilter(KeyEvent.KEY_PRESSED, this::onKey);
        setMarkdown("");
    }

    // ---------------------------------------------------------------- API

    /** Der unveränderte Markdown-Text. */
    public String getMarkdown() {
        return String.join("\n", source);
    }

    /** Ersetzt den Inhalt; die Schreibmarke steht danach am Anfang. */
    public void setMarkdown(String text) {
        undoStack.clear();
        redoStack.clear();
        load(text);
    }

    /** Wird mit dem Titel aufgerufen, wenn ein formatierter Wikilink angeklickt wird. */
    public void setLinkHandler(Consumer<String> handler) {
        this.linkHandler = handler;
    }

    /** Löst Wikilink-Ziele für die Einfärbung (fehlend/mehrdeutig) auf. */
    public void setResolver(Function<String, LinkResolution> resolver) {
        this.resolver = resolver;
        restyle();
    }

    /** Zeichnet alle Zeilen neu, z. B. wenn sich Notizen geändert haben. */
    public void restyle() {
        for (int i = 0; i < styledKinds.size(); i++) {
            styledKinds.set(i, null);
        }
        reconcile();
    }

    /** Ob die Zeile gerade roh angezeigt wird. */
    public boolean isRaw(int line) {
        return line >= rawFrom && line <= rawTo;
    }

    /** Angezeigter Text der Zeile (roh oder formatiert). */
    public String displayText(int line) {
        return getParagraph(line).getText();
    }

    // ---------------------------------------------------------------- Laden

    private void load(String text) {
        internal = true;
        try {
            source = MarkdownLines.lines(text);
            styledKinds = new ArrayList<>(Collections.nCopies(source.size(), (LineKind) null));
            kinds = MarkdownLines.kinds(source);
            replaceText(0, getLength(), String.join("\n", source));
            moveTo(0);
            rawFrom = 0;
            rawTo = source.size() - 1;
            dirty.clear();
        } finally {
            internal = false;
        }
        reconcile();
    }

    // ---------------------------------------------------------------- Änderungen

    private void onChange(org.fxmisc.richtext.model.PlainTextChange ch) {
        if (internal) {
            return;
        }
        int pos = ch.getPosition();
        int removed = countNewlines(ch.getRemoved());
        int delta = countNewlines(ch.getInserted()) - removed;
        int start = offsetToPosition(pos, Bias.Forward).getMajor();
        if (start < rawFrom || start + removed > rawTo) {
            // Sollte nicht vorkommen: Änderung außerhalb der rohen Zeilen verwerfen.
            Platform.runLater(() -> load(getMarkdown()));
            return;
        }
        recordSnapshot(ch, start, pos);
        int newTo = rawTo + delta;
        List<String> fresh = new ArrayList<>();
        for (int i = rawFrom; i <= newTo; i++) {
            fresh.add(getParagraph(i).getText());
        }
        source.subList(rawFrom, rawTo + 1).clear();
        source.addAll(rawFrom, fresh);
        styledKinds.subList(rawFrom, rawTo + 1).clear();
        styledKinds.addAll(rawFrom, Collections.nCopies(fresh.size(), (LineKind) null));
        for (int i = rawFrom; i <= newTo; i++) {
            dirty.add(i);
        }
        rawTo = newTo;
        scheduleSync();
    }

    private static int countNewlines(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '\n') {
                n++;
            }
        }
        return n;
    }

    private void recordSnapshot(org.fxmisc.richtext.model.PlainTextChange ch, int line, int pos) {
        long now = System.currentTimeMillis();
        boolean newLine = ch.getInserted().indexOf('\n') >= 0 || ch.getRemoved().indexOf('\n') >= 0;
        redoStack.clear();
        if (undoStack.isEmpty() || newLine || now - lastSnapshot > MERGE_WINDOW_MS) {
            int column = pos - position(line, 0).toOffset();
            undoStack.push(new Snapshot(getMarkdown(), line, column));
            while (undoStack.size() > MAX_SNAPSHOTS) {
                undoStack.removeLast();
            }
        }
        lastSnapshot = now;
    }

    private void restore(Deque<Snapshot> from, Deque<Snapshot> to) {
        if (from.isEmpty()) {
            return;
        }
        reconcile();
        int line = getCurrentParagraph();
        Snapshot now = new Snapshot(getMarkdown(), line, getCaretColumn());
        Snapshot s = from.pop();
        to.push(now);
        load(s.markdown());
        int z = Math.min(s.line(), source.size() - 1);
        moveTo(z, Math.min(s.column(), source.get(z).length()));
        reconcile();
    }

    // ---------------------------------------------------------------- Abgleich Anzeige <-> Modell

    private void scheduleSync() {
        if (internal || scheduled) {
            return;
        }
        scheduled = true;
        Platform.runLater(this::reconcile);
    }

    private LineDisplay render(int i, boolean raw) {
        String z = source.get(i);
        var segments = MarkdownLines.split(z, kinds[i]);
        return raw ? LineDisplay.raw(z, segments) : LineDisplay.from(z, segments);
    }

    /** Bringt die Anzeige in Einklang mit Schreibmarke, Auswahl und Modell. */
    void reconcile() {
        scheduled = false;
        if (internal || getParagraphs().size() != source.size()) {
            return;
        }
        internal = true;
        try {
            kinds = MarkdownLines.kinds(source);
            int n = source.size();
            int anchorPara = offsetToPosition(getAnchor(), Bias.Forward).getMajor();
            int anchorCol = offsetToPosition(getAnchor(), Bias.Forward).getMinor();
            int caretPara = getCurrentParagraph();
            int caretCol = getCaretColumn();
            int from = Math.min(anchorPara, caretPara);
            int to = Math.max(anchorPara, caretPara);
            if (extraLine >= 0) {
                from = Math.min(from, extraLine);
                to = Math.max(to, extraLine);
            }
            from = MarkdownLines.blockBounds(kinds, from)[0];
            to = MarkdownLines.blockBounds(kinds, to)[1];

            TreeSet<Integer> lines = new TreeSet<>(dirty);
            for (int i = 0; i < n; i++) {
                boolean old = i >= rawFrom && i <= rawTo;
                boolean fresh = i >= from && i <= to;
                if (old != fresh || styledKinds.get(i) != kinds[i]) {
                    lines.add(i);
                }
            }
            if (lines.isEmpty()) {
                rawFrom = from;
                rawTo = to;
                return;
            }
            int newAnchorCol = anchorCol;
            int newCaretCol = caretCol;
            // Schreibmarke über die Umschaltung roh <-> formatiert retten
            if (lines.contains(anchorPara)) {
                newAnchorCol = convertColumn(anchorPara, anchorCol, from, to);
            }
            if (lines.contains(caretPara)) {
                newCaretCol = convertColumn(caretPara, caretCol, from, to);
            }
            // Zusammenhängende Läufe von hinten nach vorn ersetzen
            List<int[]> runs = new ArrayList<>();
            for (int i : lines) {
                int[] last = runs.isEmpty() ? null : runs.get(runs.size() - 1);
                if (last != null && last[1] == i - 1) {
                    last[1] = i;
                } else {
                    runs.add(new int[] {i, i});
                }
            }
            for (int k = runs.size() - 1; k >= 0; k--) {
                replaceRun(runs.get(k)[0], runs.get(k)[1], from, to);
            }
            for (int i : lines) {
                styledKinds.set(i, kinds[i]);
            }
            dirty.clear();
            rawFrom = from;
            rawTo = to;
            // Das Ersetzen von Text kann die Schreibmarke verschieben: immer wiederherstellen.
            int a = position(anchorPara, newAnchorCol).toOffset();
            int c = position(caretPara, newCaretCol).toOffset();
            if (a != getAnchor() || c != getCaretPosition()) {
                if (a == c) {
                    moveTo(c);
                } else {
                    selectRange(a, c);
                }
            }
        } finally {
            internal = false;
        }
    }

    /** Spalte einer Zeile nach dem Umschalten (alter Zustand: rohVon..rohBis). */
    private int convertColumn(int line, int column, int newFrom, int newTo) {
        boolean wasRaw = line >= rawFrom && line <= rawTo;
        boolean isRaw = line >= newFrom && line <= newTo;
        if (wasRaw == isRaw) {
            return column;
        }
        String z = source.get(line);
        if (wasRaw) {
            return render(line, false).displayOffset(Math.min(column, z.length()));
        }
        LineKind old = styledKinds.get(line);
        LineKind remembered = kinds[line];
        kinds[line] = old == null ? remembered : old;
        try {
            return render(line, false).sourceOffset(column);
        } finally {
            kinds[line] = remembered;
        }
    }

    private void replaceRun(int a, int b, int newFrom, int newTo) {
        StringBuilder text = new StringBuilder();
        StyleSpansBuilder<Collection<String>> spans = new StyleSpansBuilder<>();
        boolean empty = true;
        for (int i = a; i <= b; i++) {
            boolean raw = i >= newFrom && i <= newTo;
            LineDisplay z = render(i, raw);
            if (i > a) {
                text.append('\n');
                spans.add(List.of(), 1);
                empty = false;
            }
            text.append(z.text());
            List<Wikilinks.Link> links = z.runs().stream().anyMatch(l -> l.styles().contains(Style.WIKILINK))
                    ? Wikilinks.find(source.get(i)) : List.of();
            int pos = 0;
            for (LineDisplay.Run l : z.runs()) {
                if (l.end() > l.start()) {
                    spans.add(styleClasses(z, l, links), l.end() - l.start());
                    pos = l.end();
                    empty = false;
                }
            }
            if (pos < z.text().length()) {
                spans.add(List.of(), z.text().length() - pos);
                empty = false;
            }
        }
        int start = position(a, 0).toOffset();
        int end = start;
        for (int i = a; i <= b; i++) {
            end += getParagraph(i).length();
        }
        end += b - a;
        String fresh = text.toString();
        if (!getText(start, end).equals(fresh)) {
            replaceText(start, end, fresh);
        }
        if (!empty) {
            setStyleSpans(start, spans.create());
        }
    }

    private List<String> styleClasses(LineDisplay z, LineDisplay.Run l, List<Wikilinks.Link> links) {
        List<String> k = new ArrayList<>();
        for (Style s : l.styles()) {
            k.add("md-" + s.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
        }
        if (l.markup()) {
            k.add("md-markup");
        }
        if (l.styles().contains(Style.WIKILINK)) {
            int q = z.sourceOffset(l.start());
            for (Wikilinks.Link w : links) {
                if (q >= w.start() && q < w.end()) {
                    k.add("wikilink");
                    LinkResolution a = resolver.apply(w.target());
                    if (a.missing()) {
                        k.add("wikilink-missing");
                    } else if (a.ambiguous()) {
                        k.add("wikilink-ambiguous");
                    }
                    break;
                }
            }
        }
        return k;
    }

    // ---------------------------------------------------------------- Maus

    private void onMouse(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY || e.getClickCount() != 1 || e.isShiftDown()) {
            return;
        }
        var hitResult = hit(e.getX(), e.getY()).getCharacterIndex();
        if (hitResult.isEmpty()) {
            return;
        }
        var p = offsetToPosition(hitResult.getAsInt(), Bias.Forward);
        if (click(p.getMajor(), p.getMinor())) {
            e.consume();
        }
    }

    /** Klick auf Zeichen {@code spalte} der Anzeigezeile; true, wenn er einen Link oder eine Checkbox traf. */
    boolean click(int line, int column) {
        reconcile();
        if (line < 0 || line >= source.size() || isRaw(line)) {
            return false;
        }
        LineDisplay z = render(line, false);
        var styles = z.stylesAt(column);
        if (styles.contains(Style.CHECKBOX_OPEN) || styles.contains(Style.CHECKBOX_DONE)) {
            toggleCheckbox(line, z.checkboxSourceIndex());
            return true;
        }
        if (styles.contains(Style.WIKILINK)) {
            int q = z.sourceOffset(column);
            for (Wikilinks.Link w : Wikilinks.find(source.get(line))) {
                if (q >= w.start() && q < w.end()) {
                    linkHandler.accept(w.target());
                    return true;
                }
            }
        }
        return false;
    }

    private void toggleCheckbox(int line, int index) {
        if (index < 0) {
            return;
        }
        StringBuilder sb = new StringBuilder(source.get(line));
        sb.setCharAt(index, sb.charAt(index) == ' ' ? 'x' : ' ');
        source.set(line, sb.toString());
        dirty.add(line);
        reconcile();
    }

    // ---------------------------------------------------------------- Tasten

    private void onKey(KeyEvent e) {
        if (new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN).match(e)) {
            restore(undoStack, redoStack);
            e.consume();
            return;
        }
        if (new KeyCodeCombination(KeyCode.Y, KeyCombination.SHORTCUT_DOWN).match(e)
                || new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN)
                        .match(e)) {
            restore(redoStack, undoStack);
            e.consume();
            return;
        }
        if (getSelection().getLength() != 0) {
            return;
        }
        int line = getCurrentParagraph();
        if (e.getCode() == KeyCode.BACK_SPACE && getCaretColumn() == 0 && line > 0) {
            // Zeilenumbruch löschen: die Vorzeile muss dazu roh sein
            reconcile();
            extraLine = line - 1;
            reconcile();
            extraLine = -1;
            int p = position(line, 0).toOffset();
            deleteText(p - 1, p);
            e.consume();
        } else if (e.getCode() == KeyCode.DELETE && line < source.size() - 1
                && getCaretColumn() == getParagraph(line).length()) {
            reconcile();
            extraLine = line + 1;
            reconcile();
            extraLine = -1;
            int p = position(line, getParagraph(line).length()).toOffset();
            deleteText(p, p + 1);
            e.consume();
        }
    }
}
