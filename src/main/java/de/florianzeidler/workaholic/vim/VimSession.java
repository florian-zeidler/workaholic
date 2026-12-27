package de.florianzeidler.workaholic.vim;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.sourceforge.vrapper.keymap.KeyStroke;
import net.sourceforge.vrapper.platform.CommandLineUI;
import net.sourceforge.vrapper.platform.CursorService;
import net.sourceforge.vrapper.platform.FileService;
import net.sourceforge.vrapper.platform.HighlightingService;
import net.sourceforge.vrapper.platform.HistoryService;
import net.sourceforge.vrapper.platform.Platform;
import net.sourceforge.vrapper.platform.PlatformSpecificStateProvider;
import net.sourceforge.vrapper.platform.SearchAndReplaceService;
import net.sourceforge.vrapper.platform.SelectionService;
import net.sourceforge.vrapper.platform.TextContent;
import net.sourceforge.vrapper.platform.UnderlyingEditorSettings;
import net.sourceforge.vrapper.platform.UserInterfaceService;
import net.sourceforge.vrapper.platform.ViewportService;
import net.sourceforge.vrapper.utils.AbstractPosition;
import net.sourceforge.vrapper.utils.CaretType;
import net.sourceforge.vrapper.utils.DefaultKeyMapProvider;
import net.sourceforge.vrapper.utils.LineInformation;
import net.sourceforge.vrapper.utils.Position;
import net.sourceforge.vrapper.utils.Search;
import net.sourceforge.vrapper.utils.SearchResult;
import net.sourceforge.vrapper.utils.Space;
import net.sourceforge.vrapper.utils.StartEndTextRange;
import net.sourceforge.vrapper.utils.TextRange;
import net.sourceforge.vrapper.utils.ViewPortInformation;
import net.sourceforge.vrapper.vim.DefaultEditorAdaptor;
import net.sourceforge.vrapper.vim.SimpleGlobalConfiguration;
import net.sourceforge.vrapper.vim.SimpleLocalConfiguration;
import net.sourceforge.vrapper.vim.commands.LineWiseSelection;
import net.sourceforge.vrapper.vim.commands.Selection;
import net.sourceforge.vrapper.vim.commands.SimpleSelection;
import net.sourceforge.vrapper.vim.commands.motions.StickyColumnPolicy;
import net.sourceforge.vrapper.vim.modes.InsertMode;
import net.sourceforge.vrapper.vim.modes.NormalMode;
import net.sourceforge.vrapper.vim.register.DefaultRegisterManager;

/**
 * Modal editing on a plain text, without JavaFX: runs the core of Vrapper, the Vim plugin for Eclipse.
 *
 * <p>For every key the host hands over its text and caret ({@link #load}), runs the key
 * ({@link #handle}) and takes over text, caret and selection. All offsets count from the start of
 * the text; lines end with a line feed. The host keeps the history (see {@link History}).
 */
public final class VimSession {

    /** Undo and redo of the host; they call {@link #load} with the restored text. */
    public interface History {
        void undo();

        void redo();
    }

    private final StringBuilder buffer = new StringBuilder();
    private int[] starts = {0};
    private int caret;
    private int sticky;
    private Selection selection;
    private String mode = "";
    private String message = "";
    private final CommandLine commandLine = new CommandLine();
    private final DefaultEditorAdaptor adaptor;
    private final Content content = new Content();
    private final Cursor cursor = new Cursor();

    public VimSession(History history) {
        DefaultEditorAdaptor.SHOULD_READ_RC_FILE = false;
        var global = new SimpleGlobalConfiguration(List.of());
        global.setNewLine("\n");
        var local = new SimpleLocalConfiguration(List.of(), global);
        var keyMaps = new DefaultKeyMapProvider();
        HistoryService historyService = stub(HistoryService.class, Map.of(
                "undo", a -> run(history::undo), "redo", a -> run(history::redo),
                "undoable", a -> true, "redoable", a -> true));
        UserInterfaceService ui = stub(UserInterfaceService.class, Map.of(
                "setEditorMode", a -> mode = (String) a[0],
                "setErrorMessage", a -> message = (String) a[0],
                "setInfoMessage", a -> message = (String) a[0],
                "getCommandLineUI", a -> commandLine));
        Map<String, Call> p = new HashMap<>();
        p.put("getModelContent", a -> content);
        p.put("getViewContent", a -> content);
        p.put("getCursorService", a -> cursor);
        p.put("getSelectionService", a -> cursor);
        p.put("getFileService", a -> stub(FileService.class,
                Map.of("isEditable", b -> true, "checkModifiable", b -> true)));
        p.put("getViewportService", a -> stub(ViewportService.class, Map.of(
                "getViewPortInformation", b -> new ViewPortInformation(0, Math.min(20, starts.length - 1)),
                "viewLine2ModelLine", b -> b[0], "modelLine2ViewLine", b -> b[0])));
        p.put("getHistoryService", a -> historyService);
        p.put("getUserInterfaceService", a -> ui);
        p.put("getKeyMapProvider", a -> keyMaps);
        p.put("getUnderlyingEditorSettings", a -> stub(UnderlyingEditorSettings.class, Map.of()));
        p.put("getConfiguration", a -> local);
        p.put("getPlatformSpecificStateProvider", a -> stub(PlatformSpecificStateProvider.class, Map.of()));
        p.put("getSearchAndReplaceService", a -> new Finder());
        p.put("getHighlightingService", a -> stub(HighlightingService.class, Map.of()));
        p.put("getEditorType", a -> "workaholic");
        adaptor = new DefaultEditorAdaptor(stub(Platform.class, p), new DefaultRegisterManager(), true, List.of());
    }

    // ------------------------------------------------------------ Host side

    /** Takes over text and caret of the host; does not change the mode. A moved caret ends the selection. */
    public void load(String text, int offset) {
        if (!text.contentEquals(buffer)) {
            buffer.setLength(0);
            buffer.append(text);
            index();
        }
        int o = Math.clamp(offset, 0, buffer.length());
        if (o != caret()) {
            selection = null;
            caret = o;
            sticky = caret - lineAt(caret).getBeginOffset();
        }
    }

    /** Moves to normal mode, e.g. for another note. */
    public void reset() {
        selection = null;
        adaptor.changeModeSafely(NormalMode.NAME);
    }

    /** Returns false if the host shall handle the key itself (typing in insert mode). */
    public boolean handle(KeyStroke key) {
        message = "";
        String before = buffer.toString();
        boolean used = adaptor.handleKey(key);
        if (selection == null && !before.contentEquals(buffer)) {
            // After a change, j and k keep to the new column.
            sticky = caret - lineAt(caret).getBeginOffset();
        }
        return used;
    }

    public String text() {
        return buffer.toString();
    }

    /** Offset of the caret; with a selection its moving end, on the last selected character. */
    public int caret() {
        return selection != null ? selection.getTo().getModelOffset() : caret;
    }

    /** Offsets to highlight as {start, end}; null without selection. The end is never the start of the next line. */
    public int[] selected() {
        if (selection == null) {
            return null;
        }
        int a = selection.getLeftBound().getModelOffset();
        int b = selection.getRightBound().getModelOffset();
        if (selection instanceof LineWiseSelection && b > a && buffer.charAt(b - 1) == '\n') {
            b--;
        }
        return selection.isReversed() ? new int[] {b, a} : new int[] {a, b};
    }

    /** Whether typed characters go into the text. */
    public boolean inserting() {
        return InsertMode.NAME.equals(adaptor.getCurrentModeName());
    }

    /** Name of the mode as Vrapper calls it, e.g. NORMAL or VISUAL LINE. */
    public String mode() {
        return mode;
    }

    /** Message (English) of the last key; empty if there is none. */
    public String message() {
        return message == null ? "" : message;
    }

    /** The search being typed with its prompt, e.g. "/word"; empty if none is open. */
    public String commandLine() {
        return commandLine.open ? commandLine.prompt + commandLine.text : "";
    }

    // ------------------------------------------------------------ Vrapper side

    private interface Call {
        Object apply(Object[] args);
    }

    private static Object run(Runnable r) {
        r.run();
        return null;
    }

    /** Implements an interface with the given methods; all others return null, false or 0. */
    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type, Map<String, Call> calls) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (o, m, args) -> {
            Call c = calls.get(m.getName());
            if (c != null) {
                Object r = c.apply(args);
                return m.getReturnType() == void.class ? null : r;
            }
            Class<?> r = m.getReturnType();
            return r == boolean.class ? (Object) false : r == int.class ? (Object) 0 : null;
        });
    }

    private void index() {
        List<Integer> s = new ArrayList<>(List.of(0));
        for (int i = buffer.indexOf("\n"); i >= 0; i = buffer.indexOf("\n", i + 1)) {
            s.add(i + 1);
        }
        starts = s.stream().mapToInt(Integer::intValue).toArray();
    }

    private LineInformation line(int n) {
        if (n < 0 || n >= starts.length) {
            throw new IllegalArgumentException("Line out of range: " + n);
        }
        int end = n + 1 < starts.length ? starts[n + 1] - 1 : buffer.length();
        return new LineInformation(n, starts[n], end - starts[n]);
    }

    private LineInformation lineAt(int offset) {
        int i = Arrays.binarySearch(starts, offset);
        return line(i >= 0 ? i : -i - 2);
    }

    private final class Content implements TextContent {
        @Override
        public LineInformation getLineInformation(int n) {
            return line(n);
        }

        @Override
        public LineInformation getLineInformationOfOffset(int o) {
            return lineAt(o);
        }

        @Override
        public int getNumberOfLines() {
            return starts.length;
        }

        @Override
        public String getText(int i, int n) {
            return buffer.substring(i, i + n);
        }

        @Override
        public String getText(TextRange r) {
            return getText(r.getLeftBound().getModelOffset(), r.getModelLength());
        }

        @Override
        public int getTextLength() {
            return buffer.length();
        }

        @Override
        public Space getSpace() {
            return Space.MODEL;
        }

        @Override
        public void smartInsert(int i, String s) {
            replace(i, 0, s);
        }

        @Override
        public void smartInsert(String s) {
            replace(caret(), 0, s);
        }

        @Override
        public void replace(int i, int n, String s) {
            buffer.replace(i, i + n, s);
            index();
            // Like a text widget: a caret behind the change moves along.
            if (caret >= i + n) {
                caret += s.length() - n;
            } else if (caret > i) {
                caret = i;
            }
        }
    }

    private static final class Pos extends AbstractPosition {
        private final int offset;

        Pos(int offset) {
            this.offset = offset;
        }

        @Override
        public int getModelOffset() {
            return offset;
        }

        @Override
        public int getViewOffset() {
            return offset;
        }

        @Override
        public Position addModelOffset(int d) {
            return new Pos(offset + d);
        }

        @Override
        public Position addViewOffset(int d) {
            return new Pos(offset + d);
        }

        @Override
        public Position setModelOffset(int o) {
            return new Pos(o);
        }

        @Override
        public Position setViewOffset(int o) {
            return new Pos(o);
        }

        @Override
        public int hashCode() {
            return offset;
        }

        @Override
        public boolean equals(Object o) {
            return super.equals(o);
        }
    }

    private final class Cursor implements CursorService, SelectionService {
        private final Map<String, Position> marks = new HashMap<>();

        @Override
        public Position getPosition() {
            return new Pos(caret());
        }

        @Override
        public void setPosition(Position p, StickyColumnPolicy policy) {
            selection = null;
            caret = Math.clamp(p.getModelOffset(), 0, buffer.length());
            if (caret > 0 && caret < buffer.length()
                    && Character.isSurrogatePair(buffer.charAt(caret - 1), buffer.charAt(caret))) {
                caret--;
            }
            if (policy == StickyColumnPolicy.TO_EOL) {
                sticky = Integer.MAX_VALUE;
            } else if (policy != StickyColumnPolicy.NEVER) {
                sticky = caret - lineAt(caret).getBeginOffset();
            }
        }

        @Override
        public boolean shouldStickToEOL() {
            return sticky == Integer.MAX_VALUE;
        }

        @Override
        public Position stickyColumnAtViewLine(int n) {
            return stickyColumnAtModelLine(n);
        }

        @Override
        public Position stickyColumnAtModelLine(int n) {
            LineInformation l = line(n);
            return new Pos(l.getBeginOffset() + Math.min(l.getLength(), sticky));
        }

        @Override
        public Position newPositionForViewOffset(int o) {
            return new Pos(o);
        }

        @Override
        public Position newPositionForModelOffset(int o) {
            return new Pos(o);
        }

        @Override
        public Position newPositionForModelOffset(int o, Position from, boolean past) {
            return shiftPositionForModelOffset(from.getModelOffset(), o - from.getModelOffset(), past);
        }

        @Override
        public Position shiftPositionForViewOffset(int o, int d, boolean past) {
            return shiftPositionForModelOffset(o, d, past);
        }

        @Override
        public Position shiftPositionForModelOffset(int o, int d, boolean past) {
            if (d == 0) {
                return new Pos(o);
            }
            int t = Math.clamp((long) o + d, 0, buffer.length());
            // Never stop between the two halves of an emoji.
            if (t > 0 && t < buffer.length() && Character.isLowSurrogate(buffer.charAt(t))
                    && Character.isHighSurrogate(buffer.charAt(t - 1))) {
                t += d > 0 ? 1 : -1;
            }
            LineInformation l = lineAt(t);
            if (!past && t == l.getEndOffset() && t > l.getBeginOffset()) {
                t--;
            }
            return new Pos(t);
        }

        @Override
        public int getVisualOffset(Position p) {
            return p.getModelOffset() - lineAt(p.getModelOffset()).getBeginOffset();
        }

        @Override
        public Position getPositionByVisualOffset(int n, int v) {
            LineInformation l = line(n);
            return v > l.getLength() ? null : new Pos(l.getBeginOffset() + v);
        }

        @Override
        public int visualWidthToChars(int w) {
            return w;
        }

        @Override
        public void setCaret(CaretType t) {
        }

        @Override
        public void setMark(String id, Position p) {
            marks.put(id, p);
        }

        @Override
        public void deleteMark(String id) {
            marks.remove(id);
        }

        @Override
        public Position getMark(String id) {
            Position p = marks.get(id);
            return p == null || p.getModelOffset() > buffer.length() ? null : p;
        }

        @Override
        public Set<String> getAllMarks() {
            return new HashSet<>(marks.keySet());
        }

        @Override
        public boolean isGlobalMark(String id) {
            return false;
        }

        @Override
        public Position getNextChangeLocation(int c) {
            return null;
        }

        @Override
        public Position getPrevChangeLocation(int c) {
            return null;
        }

        @Override
        public void markCurrentPosition() {
        }

        @Override
        public void updateLastPosition() {
        }

        @Override
        public Selection getSelection() {
            return selection != null ? selection
                    : new SimpleSelection(new StartEndTextRange(new Pos(caret), new Pos(caret)));
        }

        @Override
        public void setSelection(Selection s) {
            if (s == null && selection != null) {
                caret = Math.min(selection.getTo().getModelOffset(), buffer.length());
            }
            selection = s;
        }

        @Override
        public TextRange getNativeSelection() {
            return selection != null ? VRAPPER_SELECTION_ACTIVE
                    : new StartEndTextRange(new Pos(caret), new Pos(caret));
        }

        @Override
        public void setNativeSelection(TextRange r) {
            selection = null;
        }
    }

    private final class Finder implements SearchAndReplaceService {
        @Override
        public SearchResult find(Search s, Position start) {
            int flags = s.isCaseSensitive() ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
            Matcher m;
            try {
                m = Pattern.compile(s.isRegExSearch() ? s.getKeyword() : Pattern.quote(s.getKeyword()),
                        flags | Pattern.MULTILINE).matcher(buffer);
            } catch (PatternSyntaxException e) {
                return new SearchResult(null, null);
            }
            int from = start.getModelOffset();
            int a = -1;
            int b = -1;
            if (!s.isBackward()) {
                if (from <= buffer.length() && m.find(Math.max(0, from))) {
                    a = m.start();
                    b = m.end();
                }
            } else {
                while (m.find() && m.start() <= from) {
                    a = m.start();
                    b = m.end();
                }
            }
            return a < 0 ? new SearchResult(null, null) : new SearchResult(new Pos(a), new Pos(b));
        }

        @Override
        public int replace(int s, int e, String f, String r, String fl) {
            return 0;
        }

        @Override
        public boolean substitute(int s, String f, String fl, String r) {
            return false;
        }

        @Override
        public boolean isCaseSensitive(String f, String fl) {
            return true;
        }

        @Override
        public void highlight(Search s) {
        }

        @Override
        public void removeHighlighting() {
        }

        @Override
        public void incSearchhighlight(Position s, int n) {
        }

        @Override
        public void removeIncSearchHighlighting() {
        }
    }

    private static final class CommandLine implements CommandLineUI {
        private boolean open;
        private String prompt = "";
        private final StringBuilder text = new StringBuilder();
        private int pos;
        @Override
        public void setMode(CommandLineMode m) {
        }

        @Override
        public void setPrompt(String p) {
            prompt = p;
        }

        @Override
        public String getPrompt() {
            return prompt;
        }

        @Override
        public void resetContents(String c) {
            text.setLength(0);
            text.append(c);
            pos = text.length();
        }

        @Override
        public int getPosition() {
            return pos;
        }

        @Override
        public void setPosition(int o) {
            pos = Math.clamp(o, 0, text.length());
        }

        @Override
        public int getSelectionLength() {
            return 0;
        }

        @Override
        public int getSelectionStart() {
            return pos;
        }

        @Override
        public int getSelectionEnd() {
            return pos;
        }

        @Override
        public void setSelection(int a, int b) {
        }

        @Override
        public void addOffsetToPosition(int o) {
            setPosition(pos + o);
        }

        @Override
        public String getContents() {
            return text.toString();
        }

        @Override
        public String getContents(int a, int b) {
            return text.substring(a, b);
        }

        @Override
        public String getFullContents() {
            return prompt + text;
        }

        @Override
        public void type(String s) {
            text.insert(pos, s);
            pos += s.length();
        }

        @Override
        public void open() {
            open = true;
            resetContents("");
        }

        @Override
        public void close() {
            open = false;
        }

        @Override
        public void erase() { if (pos > 0) {
            text.deleteCharAt(--pos);
            };
        }

        @Override
        public void delete() { if (pos < text.length()) {
            text.deleteCharAt(pos);
            };
        }

        @Override
        public int getEndPosition() {
            return text.length();
        }

        @Override
        public void replace(int a, int b, String s) {
            text.replace(a, b, s);
            setPosition(a + s.length());
        }

        @Override
        public boolean isLastLineShown() {
            return true;
        }

        @Override
        public void scrollDown(boolean w) {
        }
    }
}
