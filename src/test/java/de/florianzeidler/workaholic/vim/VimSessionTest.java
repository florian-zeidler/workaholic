package de.florianzeidler.workaholic.vim;

import static net.sourceforge.vrapper.keymap.vim.ConstructorWrappers.ctrlKey;
import static net.sourceforge.vrapper.keymap.vim.ConstructorWrappers.key;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.sourceforge.vrapper.keymap.KeyStroke;
import net.sourceforge.vrapper.keymap.SpecialKey;
import net.sourceforge.vrapper.keymap.vim.SimpleKeyStroke;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** In texts "|" marks the caret and "/" a line break; in keys "§" is Escape and "¶" Enter. */
class VimSessionTest {

    private final List<String> history = new ArrayList<>();
    private final VimSession s = new VimSession(new VimSession.History() {
        @Override
        public void undo() {
            history.add("undo");
        }

        @Override
        public void redo() {
            history.add("redo");
        }
    });

    /** Types like the host does: what the session does not handle goes into the text. */
    private void type(String keys) {
        for (int i = 0; i < keys.length(); i++) {
            char c = keys.charAt(i);
            KeyStroke k = c == '§' ? key(SpecialKey.ESC) : c == '¶' ? key(SpecialKey.RETURN) : key(c);
            if (!s.handle(k)) {
                int at = s.caret();
                String t = s.text();
                s.load(t.substring(0, at) + (c == '¶' ? "\n" : c) + t.substring(at), at + 1);
            }
        }
    }

    @ParameterizedTest(name = "{0} + {1} = {2}")
    @CsvSource(delimiter = ';', textBlock = """
        |eins zwei;x;|ins zwei
        |eins zwei;dw;|zwei
        |eins zwei;d2w;|
        |eins zwei drei;2dw;|drei
        eins |zwei drei;cwneu§;eins ne|u drei
        eins |zwei;D;eins| 
        eins |zwei;Cab§;eins a|b
        eins zw|ei drei;diw;eins | drei
        eins zw|ei drei;ciwX§;eins |X drei
        eins zw|ei;yiwP;eins zwe|izwei
        a/|b/c;dd;a/|c
        a/|b;dd;|a
        |a/b/c/d;3dd;|d
        |a;dd;|
        a/|b/c;yyp;a/b/|b/c
        |a/b/c;2yyjp;a/b/|a/b/c
        a/b|;yyP;a/|b/b
        |a/b;ddp;b/|a
        a/b/|c;gg;|a/b/c
        |a/b/c;G;a/b/|c
        |a/b/c;2G;a/|b/c
        a/|b/c/d;dG;|a
        a/b/|c/d;dgg;|d
        |a/b/c/d;dj;|c/d
        |abc/x/abc;$jj;abc/x/ab|c
        ab|c/x/abc;jj;abc/x/ab|c
        |ab;ax§;a|xb
        |ab;Ax§;ab|x
        a|b;Ix§;|xab
        |a/b;onew§;a/ne|w/b
        a/|b;Onew§;a/ne|w/b
        |a b c;vwd;| c
        |abc;vld;|c
        |a/b/c;Vjd;|c
        |a/b/c;Vjy;|a/b/c
        |a/b/c;VjyGp;a/b/c/|a/b
        |eins zwei;wi_§.;eins |__zwei
        |a a a;cwb§w.;b |b a
        |a/b/c/d;dd..;|d
        |eins, zwei;fzx;eins, |wei
        |eins, zwei;dt,;|, zwei
        a "b| c" d;ci"X§;a "|X" d
        a (b| c) d;di(;a (|) d
        a [b| c] d;da[;a | d
        |eins zwei eins;/zwei¶;eins |zwei eins
        |a b a b;/b¶nx;a b a| 
        |ab;§§x;|b
        |öl über äpfel;wx;öl |ber äpfel
        |öl über äpfel;eex;öl übe| äpfel
        |xäy;fäx;x|y
        |xäy;tär(;|(äy
        |xay;lrä;x|äy
        |a😀b;lx;a|b
        |a😀b;llx;a|😀
        |😀b;x;|b
        |a/b;J;a| b
        |äb;vl~;|ÄB
        |ab;3ix§;xx|xab
        |ab;~~;A|B
        a |f: b;x;a |: b
        |a: b Z;f:x;a| b Z
        |a b Z;fZx;a b| 
        |a/b;"ayyj"ap;a/b/|a
        |a/b/c;qaA!§jq@a;a!/b!/|c
        a/b|b/c;yiwjviwp;a/bb/b|b
        |12 a;rZ;|Z2 a
        |a b/c d;wDjp;a /c |bd
        |;ineu§;ne|u
        """)
    void commands(String before, String keys, String after) {
        String b = before.replace("/", "\n");
        s.load(b.replace("|", ""), b.indexOf('|'));
        type(keys);
        String t = s.text();
        assertThat((t.substring(0, s.caret()) + "|" + t.substring(s.caret())).replace("\n", "/").strip())
                .isEqualTo(after.strip());
    }

    @ParameterizedTest
    @ValueSource(strings = {":", ":q¶", "!!", "!j", "ZZ", "ZQ", "v:", "ö", "ß", "gä"})
    void lockedAndUnknownKeysDoNothing(String keys) {
        s.load("eins\nzwei", 1);
        type(keys + "§");
        assertThat(s.text()).isEqualTo("eins\nzwei");
        assertThat(s.mode()).isEqualTo("NORMAL");
        assertThat(s.commandLine()).isEmpty();
    }

    @Test
    void altOInInsertModeOpensNoCommandLine() {
        type("i");
        s.handle(new SimpleKeyStroke('o', EnumSet.of(KeyStroke.Modifier.ALT)));
        assertThat(s.inserting()).isTrue();
        assertThat(s.commandLine()).isEmpty();
    }

    @Test
    void startsInNormalModeAndNamesTheModes() {
        s.load("ab", 0);
        assertThat(s.mode()).isEqualTo("NORMAL");
        type("i");
        assertThat(s.mode()).isEqualTo("INSERT");
        assertThat(s.inserting()).isTrue();
        type("§v");
        assertThat(s.mode()).isEqualTo("VISUAL");
        type("§V");
        assertThat(s.mode()).isEqualTo("VISUAL LINE");
        s.reset();
        assertThat(s.mode()).isEqualTo("NORMAL");
        assertThat(s.selected()).isNull();
    }

    @Test
    void selectionCoversTheCharacterUnderTheCaret() {
        s.load("abc\nd\ne", 0);
        type("vl");
        assertThat(s.selected()).containsExactly(0, 2);
        assertThat(s.caret()).isEqualTo(1);
        type("§jV");
        assertThat(s.selected()).containsExactly(4, 5);
        type("k");
        assertThat(s.selected()).containsExactly(5, 0);
    }

    @Test
    void movedCaretOfTheHostEndsTheSelection() {
        s.load("abc", 0);
        type("vl");
        s.load("abc", 2);
        assertThat(s.selected()).isNull();
        assertThat(s.caret()).isEqualTo(2);
    }

    @Test
    void searchLineIsVisibleWhileTyping() {
        s.load("eins zwei", 0);
        type("/zw");
        assertThat(s.commandLine()).isEqualTo("/zw");
        type("¶");
        assertThat(s.commandLine()).isEmpty();
        assertThat(s.caret()).isEqualTo(5);
    }

    @Test
    void invalidSearchPatternFindsNothing() {
        s.load("a(b", 0);
        type("/[¶");
        assertThat(s.caret()).isZero();
        assertThat(s.message()).isNotEmpty();
    }

    @Test
    void historyBelongsToTheHost() {
        s.load("abc", 0);
        type("u2u");
        s.handle(ctrlKey('r'));
        assertThat(history).containsExactly("undo", "undo", "undo", "redo");
    }

    @Test
    void vrapperIsShippedWithItsLicense() {
        assertThat(VimSession.class.getResource("/net/sourceforge/vrapper/vrapper-license.txt")).isNotNull();
    }
}
