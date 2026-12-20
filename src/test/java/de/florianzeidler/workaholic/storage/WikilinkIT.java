package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Aufloesung;
import de.florianzeidler.workaholic.domain.Notiz;
import de.florianzeidler.workaholic.domain.Umbenennung;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WikilinkIT {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T1 = Instant.parse("2026-02-01T00:00:00Z");

    @TempDir
    Path daten;

    private Notiz anlegen(NotizRepository repo, String titel, String inhalt, Instant zeit) {
        Notiz n = Notiz.neu(zeit).mitInhalt(titel, inhalt, zeit);
        repo.speichern(n);
        return n;
    }

    @Test
    void umbenennenPasstLinksInMehrerenDateienAnUndLaesstAndereByteGleich() throws IOException {
        NotizRepository repo = new NotizRepository(daten);
        Notiz ziel = anlegen(repo, "Alt", "Inhalt", T0);
        anlegen(repo, "Eins", "Siehe [[Alt]] und [[alt|dort]].\nÄÖ `[[Alt]]`", T0);
        anlegen(repo, "Zwei", "```\n[[Alt]]\n```\n[[ALT]]", T0);
        anlegen(repo, "Drei", "Kein Link, nur [[Anderes]].\r\nZeile", T0);
        Path drei = daten.resolve("notizen").resolve("drei.md");
        byte[] vorher = Files.readAllBytes(drei);

        NotizRepository frisch = new NotizRepository(daten);
        List<Notiz> alle = frisch.laden();
        Umbenennung plan = Umbenennung.planen(alle, ziel, "Neu", T1);
        assertThat(plan.links()).isEqualTo(3);
        assertThat(plan.geaenderte()).hasSize(2);
        plan.geaenderte().forEach(frisch::speichern);

        String eins = Files.readString(daten.resolve("notizen").resolve("eins.md"));
        assertThat(eins).endsWith("---\nSiehe [[Neu]] und [[Neu|dort]].\nÄÖ `[[Alt]]`");
        String zwei = Files.readString(daten.resolve("notizen").resolve("zwei.md"));
        assertThat(zwei).endsWith("---\n```\n[[Alt]]\n```\n[[Neu]]");
        assertThat(Files.readAllBytes(drei)).isEqualTo(vorher);
        assertThat(daten.resolve("notizen").resolve("alt.md")).isRegularFile();
    }

    @Test
    void fehlendeUndMehrdeutigeZieleWerdenAufgeloest() {
        NotizRepository repo = new NotizRepository(daten);
        anlegen(repo, "Ziel", "alt", T0);
        Notiz neuer = anlegen(repo, "ziel", "neu", T1);
        anlegen(repo, "Einzel", "x", T0);

        List<Notiz> alle = new NotizRepository(daten).laden();
        Aufloesung mehr = Aufloesung.aufloesen(alle, "ZIEL");
        assertThat(mehr.mehrdeutig()).isTrue();
        assertThat(mehr.ziel().id()).isEqualTo(neuer.id());
        assertThat(Aufloesung.aufloesen(alle, " einzel ").treffer()).isEqualTo(1);
        assertThat(Aufloesung.aufloesen(alle, "Gibt es nicht").fehlt()).isTrue();
    }
}
