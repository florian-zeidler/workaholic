package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.LinkResolution;
import de.florianzeidler.workaholic.domain.LinkSuggestions;
import de.florianzeidler.workaholic.domain.Note;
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
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.stage.Popup;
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
 * Editor with live preview: Markdown is shown formatted, only the line of the caret
 * (with a selection all selected lines, in code blocks the whole block) shows the raw text.
 *
 * <p>The Markdown text is held line by line in the model ({@link #getMarkdown()}). For formatted
 * lines the area shows a display text derived from it, without markup. Editing is only possible
 * where the line is raw; the display never changes the content.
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

    private Supplier<? extends Collection<Note>> suggestionSource = List::of;
    private final ListView<LinkSuggestions.Suggestion> suggestionList = new ListView<>();
    private final Popup suggestionPopup = new Popup();
    private boolean suggestScheduled;
    private boolean suggestTyped;
    private int dismissedStart = -1;
    private boolean swallowKey;

    private final Deque<Snapshot> undoStack = new ArrayDeque<>();
    private final Deque<Snapshot> redoStack = new ArrayDeque<>();
    private long lastSnapshot;
    private Runnable changeListener = () -> { };

    public MarkdownEditor() {
        getStylesheets().add(MarkdownEditor.class.getResource("markdown-editor.css").toExternalForm());
        setWrapText(true);
        // Own history: the built-in one would also undo the switch between raw and formatted.
        setUndoManager(UndoUtils.noOpUndoManager());
        plainTextChanges().subscribe(this::onChange);
        caretPositionProperty().addListener((o, a, b) -> {
            scheduleSync();
            if (suggestionPopup.isShowing() && !internal) {
                scheduleSuggest(false);
            }
        });
        disabledProperty().addListener((o, a, b) -> hideSuggestions());
        initSuggestionPopup();
        anchorProperty().addListener((o, a, b) -> scheduleSync());
        addEventFilter(MouseEvent.MOUSE_PRESSED, this::onMouse);
        addEventFilter(KeyEvent.KEY_PRESSED, this::onKey);
        addEventFilter(KeyEvent.KEY_TYPED, e -> {
            if (swallowKey) {
                e.consume();
            }
        });
        addEventFilter(KeyEvent.KEY_RELEASED, e -> swallowKey = false);
        setMarkdown("");
    }

    // ---------------------------------------------------------------- API

    /** The unchanged Markdown text. */
    public String getMarkdown() {
        return String.join("\n", source);
    }

    /** Replaces the content; the caret is at the start afterwards. */
    public void setMarkdown(String text) {
        undoStack.clear();
        redoStack.clear();
        hideSuggestions();
        dismissedStart = -1;
        load(text);
    }

    /** Called after every change made by the user: typing, checkbox click, undo and redo. Not for {@link #setMarkdown}. */
    public void setChangeListener(Runnable listener) {
        this.changeListener = listener;
    }

    /** Called with the title when a formatted wikilink is clicked. */
    public void setLinkHandler(Consumer<String> handler) {
        this.linkHandler = handler;
    }

    /** Resolves wikilink targets for coloring (missing/ambiguous). */
    public void setResolver(Function<String, LinkResolution> resolver) {
        this.resolver = resolver;
        restyle();
    }

    /** Source of the note titles for the suggestions after {@code [[}; read on every keystroke, so keep it in memory. */
    public void setSuggestionSource(Supplier<? extends Collection<Note>> source) {
        this.suggestionSource = source;
    }

    /** Redraws all lines, e.g. when notes have changed. */
    public void restyle() {
        for (int i = 0; i < styledKinds.size(); i++) {
            styledKinds.set(i, null);
        }
        reconcile();
    }

    /** Whether the line is currently shown raw. */
    public boolean isRaw(int line) {
        return line >= rawFrom && line <= rawTo;
    }

    /** Displayed text of the line (raw or formatted). */
    public String displayText(int line) {
        return getParagraph(line).getText();
    }

    // ---------------------------------------------------------------- Loading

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

    // ---------------------------------------------------------------- Changes

    private void onChange(org.fxmisc.richtext.model.PlainTextChange ch) {
        if (internal) {
            return;
        }
        int pos = ch.getPosition();
        int removed = countNewlines(ch.getRemoved());
        int delta = countNewlines(ch.getInserted()) - removed;
        int start = offsetToPosition(pos, Bias.Forward).getMajor();
        if (start < rawFrom || start + removed > rawTo) {
            // Should not happen: discard a change outside the raw lines.
            Platform.runLater(() -> load(getMarkdown()));
            return;
        }
        recordSnapshot(ch, start, pos);
        changeListener.run();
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
        scheduleSuggest(true);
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
        changeListener.run();
    }

    // ---------------------------------------------------------------- Reconciling display <-> model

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

    /** Brings the display in line with caret, selection and model. */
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
            // Preserve the caret across the switch raw <-> formatted
            if (lines.contains(anchorPara)) {
                newAnchorCol = convertColumn(anchorPara, anchorCol, from, to);
            }
            if (lines.contains(caretPara)) {
                newCaretCol = convertColumn(caretPara, caretCol, from, to);
            }
            // Replace contiguous runs from back to front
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
            // Replacing text can move the caret: always restore it.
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

    /** Column of a line after switching (old state: rawFrom..rawTo). */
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

    // ---------------------------------------------------------------- Mouse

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

    /** Click on character {@code column} of the display line; true if it hit a link or a checkbox. */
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
        changeListener.run();
    }

    // ---------------------------------------------------------------- Keys

    private void onKey(KeyEvent e) {
        if (suggestionPopup.isShowing() && onSuggestionKey(e)) {
            return;
        }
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
            // Deleting a line break: the previous line must be raw for that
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

    // ---------------------------------------------------------------- Link suggestions

    private void initSuggestionPopup() {
        suggestionList.setId("linkSuggestions");
        suggestionList.setFocusTraversable(false);
        suggestionList.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(LinkSuggestions.Suggestion s, boolean empty) {
                super.updateItem(s, empty);
                setText(empty || s == null ? null
                        : s.create() ? Messages.get("link.suggest.new", s.title()) : s.title());
            }
        });
        suggestionList.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                e.consume();
                acceptSuggestion();
                requestFocus();
            }
        });
        suggestionPopup.getContent().add(suggestionList);
        suggestionPopup.setAutoHide(false);
        // Escape is handled here (see onSuggestionKey), also if the popup has the key focus.
        suggestionPopup.setHideOnEscape(false);
        suggestionList.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (suggestionPopup.isShowing()) {
                onSuggestionKey(e);
            }
        });
        focusedProperty().addListener((o, a, focused) -> {
            if (!focused) {
                Platform.runLater(() -> {
                    if (!isFocused() && !suggestionPopup.isFocused()) {
                        hideSuggestions();
                    }
                });
            }
        });
    }

    private void scheduleSuggest(boolean typed) {
        suggestTyped |= typed;
        if (!suggestScheduled) {
            suggestScheduled = true;
            Platform.runLater(this::refreshSuggestions);
        }
    }

    /** The unfinished link at the caret, if the list may be shown there. */
    private java.util.Optional<LinkSuggestions.Typing> currentTyping() {
        int line = getCurrentParagraph();
        if (getSelection().getLength() != 0 || line >= source.size()) {
            return java.util.Optional.empty();
        }
        var typing = LinkSuggestions.typing(source.get(line), getCaretColumn());
        if (typing.isPresent() && MarkdownLines.kinds(source)[line] != LineKind.NORMAL) {
            return java.util.Optional.empty();
        }
        return typing;
    }

    private void refreshSuggestions() {
        suggestScheduled = false;
        boolean typed = suggestTyped;
        suggestTyped = false;
        if (internal || getScene() == null || getScene().getWindow() == null) {
            return;
        }
        var typing = currentTyping();
        if (typing.isEmpty()) {
            dismissedStart = -1;
            hideSuggestions();
            return;
        }
        if (position(getCurrentParagraph(), typing.get().start()).toOffset() == dismissedStart) {
            hideSuggestions();
            return;
        }
        if (!typed && !suggestionPopup.isShowing()) {
            return; // moving the caret into an existing link does not open the list
        }
        var entries = LinkSuggestions.suggest(suggestionSource.get(), typing.get().text());
        if (entries.isEmpty()) {
            hideSuggestions();
            return;
        }
        suggestionList.getItems().setAll(entries);
        suggestionList.getSelectionModel().selectFirst();
        suggestionList.setPrefHeight(entries.size() * 24 + 4);
        suggestionList.setPrefWidth(280);
        getCaretBounds().ifPresent(this::placeSuggestions);
    }

    private void placeSuggestions(Bounds caret) {
        if (suggestionPopup.isShowing()) {
            suggestionPopup.setAnchorX(caret.getMinX());
            suggestionPopup.setAnchorY(caret.getMaxY());
        } else {
            suggestionPopup.show(this, caret.getMinX(), caret.getMaxY());
        }
    }

    private void hideSuggestions() {
        if (suggestionPopup.isShowing()) {
            suggestionPopup.hide();
        }
    }

    /** Handles the keys of the open list; true if the event was used. */
    private boolean onSuggestionKey(KeyEvent e) {
        var model = suggestionList.getSelectionModel();
        int size = suggestionList.getItems().size();
        switch (e.getCode()) {
            case DOWN -> model.select(Math.min(size - 1, model.getSelectedIndex() + 1));
            case UP -> model.select(Math.max(0, model.getSelectedIndex() - 1));
            case ENTER, TAB -> {
                swallowKey = true;
                acceptSuggestion();
            }
            case ESCAPE -> currentTyping().ifPresent(t ->
                    dismissedStart = position(getCurrentParagraph(), t.start()).toOffset());
            default -> {
                return false;
            }
        }
        if (e.getCode() == KeyCode.ESCAPE) {
            hideSuggestions();
        } else {
            suggestionList.scrollTo(model.getSelectedIndex());
        }
        e.consume();
        return true;
    }

    private void acceptSuggestion() {
        LinkSuggestions.Suggestion s = suggestionList.getSelectionModel().getSelectedItem();
        var typing = currentTyping();
        hideSuggestions();
        if (s == null || typing.isEmpty()) {
            return;
        }
        int line = getCurrentParagraph();
        String old = source.get(line);
        var result = LinkSuggestions.insert(old, typing.get().start(), getCaretColumn(), s.title());
        int from = position(line, 0).toOffset();
        replaceText(from, from + old.length(), result.line());
        moveTo(line, result.caret());
    }
}
