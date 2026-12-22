package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RenamePlanTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T1 = Instant.parse("2026-02-01T00:00:00Z");

    private static Note note(String title, String content, Instant modified) {
        return new Note(UUID.randomUUID(), title, T0, modified, content);
    }

    @Test
    void resolveIgnoringCaseAndWithBlanks() {
        Note a = note("Ziel", "", T0);
        LinkResolution r = LinkResolution.resolve(List.of(a), "  ZIEL ");
        assertThat(r.target()).isSameAs(a);
        assertThat(r.ambiguous()).isFalse();
    }

    @Test
    void missingTarget() {
        assertThat(LinkResolution.resolve(List.of(note("A", "", T0)), "B").missing()).isTrue();
        assertThat(LinkResolution.resolve(List.of(note("", "", T0)), "").missing()).isTrue();
    }

    @Test
    void ambiguousTakesLastModified() {
        Note old = note("Ziel", "", T0);
        Note fresh = note("ziel", "", T1);
        LinkResolution r = LinkResolution.resolve(List.of(old, fresh), "Ziel");
        assertThat(r.target()).isSameAs(fresh);
        assertThat(r.ambiguous()).isTrue();
        assertThat(r.hitCount()).isEqualTo(2);
    }

    @Test
    void titleTaken() {
        Note a = note("Ziel", "", T0);
        Note b = note("Anders", "", T0);
        assertThat(LinkResolution.titleTaken(List.of(a, b), b, " ziel")).isTrue();
        assertThat(LinkResolution.titleTaken(List.of(a, b), a, "Ziel")).isFalse();
        assertThat(LinkResolution.titleTaken(List.of(a, b), b, "")).isFalse();
    }

    @Test
    void planCountsLinksAndNotes() {
        Note target = note("Alt", "", T0);
        Note x = note("X", "[[Alt]] und [[alt|Text]]", T0);
        Note y = note("Y", "[[ALT]]", T0);
        Note z = note("Z", "nichts", T0);
        RenamePlan u = RenamePlan.plan(List.of(target, x, y, z), target, "Neu", T1);
        assertThat(u.links()).isEqualTo(3);
        assertThat(u.changed()).extracting(Note::content)
                .containsExactly("[[Neu]] und [[Neu|Text]]", "[[Neu]]");
        assertThat(u.changed()).allMatch(n -> n.modified().equals(T1));
    }

    @Test
    void caseOnlyChangeDoesNothing() {
        Note target = note("Alt", "", T0);
        Note x = note("X", "[[Alt]]", T0);
        assertThat(RenamePlan.plan(List.of(target, x), target, "alt", T1)).isEqualTo(RenamePlan.EMPTY);
    }

    @Test
    void emptyTitlesDoNothing() {
        Note target = note("", "", T0);
        Note x = note("X", "[[]]", T0);
        assertThat(RenamePlan.plan(List.of(target, x), target, "Neu", T1)).isEqualTo(RenamePlan.EMPTY);
        Note target2 = note("Alt", "", T0);
        assertThat(RenamePlan.plan(List.of(target2, x), target2, "", T1)).isEqualTo(RenamePlan.EMPTY);
    }

    @Test
    void ambiguousOnlyForTheLastModifiedNote() {
        Note old = note("Alt", "", T0);
        Note newer = note("Alt", "", T1);
        Note x = note("X", "[[Alt]]", T0);
        assertThat(RenamePlan.plan(List.of(old, newer, x), old, "Neu", T1)).isEqualTo(RenamePlan.EMPTY);
        assertThat(RenamePlan.plan(List.of(old, newer, x), newer, "Neu", T1).links()).isEqualTo(1);
    }
}
