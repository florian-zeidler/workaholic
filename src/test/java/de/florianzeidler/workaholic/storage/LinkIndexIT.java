package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.LinkIndex;
import de.florianzeidler.workaholic.domain.Notiz;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LinkIndexIT {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    @TempDir
    Path daten;

    private Notiz anlegen(NotizRepository repo, String titel, String inhalt) {
        Notiz n = Notiz.neu(T0).mitInhalt(titel, inhalt, T0);
        repo.speichern(n);
        return n;
    }

    @Test
    void inkrementellAktualisierterIndexGleichtFrischAufgebautem() {
        NotizRepository repo = new NotizRepository(daten);
        Notiz a = anlegen(repo, "A", "Text");
        Notiz b = anlegen(repo, "B", "[[A]]");
        Notiz c = anlegen(repo, "C", "[[A|a]] und [[B]]");
        LinkIndex index = LinkIndex.aufbauen(repo.laden());
        assertThat(index.rueckverweise(a)).hasSize(2);

        Notiz c2 = c.mitInhalt("C", "kein Link mehr\nnur [[B]]", T0.plusSeconds(5));
        repo.speichern(c2);
        index.aktualisieren(c2);

        LinkIndex frisch = LinkIndex.aufbauen(new NotizRepository(daten).laden());
        for (Notiz n : List.of(a, b, c2)) {
            assertThat(index.rueckverweise(n)).as(n.titel()).isEqualTo(frisch.rueckverweise(n));
        }
        assertThat(index.rueckverweise(a)).hasSize(1);
    }

    @Test
    void aufbauMitTausendNotizenIstSchnell() {
        NotizRepository repo = new NotizRepository(daten);
        for (int i = 0; i < 1000; i++) {
            anlegen(repo, "Notiz " + i, "Text\nSiehe [[Notiz " + ((i + 1) % 1000) + "]] und [[Notiz 0]].");
        }
        long start = System.nanoTime();
        LinkIndex index = LinkIndex.aufbauen(new NotizRepository(daten).laden());
        Duration dauer = Duration.ofNanos(System.nanoTime() - start);
        System.out.println("Laden und Index fuer 1000 Notizen: " + dauer.toMillis() + " ms");
        Notiz null0 = new NotizRepository(daten).laden().stream()
                .filter(n -> n.titel().equals("Notiz 0")).findFirst().orElseThrow();
        assertThat(index.rueckverweise(null0)).hasSize(999);
        assertThat(dauer).isLessThan(Duration.ofSeconds(5));
    }
}
