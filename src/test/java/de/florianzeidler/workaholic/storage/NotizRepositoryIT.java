package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Notiz;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NotizRepositoryIT {

    @TempDir
    Path tmp;

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void fehlenderDatenordnerWirdAngelegt() {
        Path daten = tmp.resolve("gibt-es-nicht");
        assertThat(new NotizRepository(daten).laden()).isEmpty();
        assertThat(daten.resolve("notizen")).isDirectory();
    }

    @Test
    void leererDatenordner() throws IOException {
        Files.createDirectories(tmp.resolve("notizen"));
        assertThat(new NotizRepository(tmp).laden()).isEmpty();
    }

    @Test
    void speichernUndNeuladen() {
        NotizRepository repo = new NotizRepository(tmp);
        repo.laden();
        Notiz n = Notiz.neu(T0).mitInhalt("Erste Notiz", "Hallo\nWelt", T0);
        repo.speichern(n);

        assertThat(tmp.resolve("notizen").resolve("erste-notiz.md")).isRegularFile();
        assertThat(new NotizRepository(tmp).laden()).containsExactly(n);
    }

    @Test
    void aendernUeberschreibtUndBenenntDateiUm() {
        NotizRepository repo = new NotizRepository(tmp);
        repo.laden();
        Notiz n = Notiz.neu(T0).mitInhalt("Alt", "a", T0);
        repo.speichern(n);
        Notiz n2 = n.mitInhalt("Neu", "b", T0.plusSeconds(60));
        repo.speichern(n2);

        assertThat(tmp.resolve("notizen")).isDirectoryContaining(p -> p.getFileName().toString().equals("neu.md"))
                .isDirectoryNotContaining(p -> p.getFileName().toString().equals("alt.md"));
        assertThat(new NotizRepository(tmp).laden()).containsExactly(n2);
    }

    @Test
    void gleicheTitelBekommenZaehlerUndBleibenStabil() {
        NotizRepository repo = new NotizRepository(tmp);
        repo.laden();
        Notiz a = Notiz.neu(T0).mitInhalt("Gleich", "a", T0);
        Notiz b = Notiz.neu(T0).mitInhalt("Gleich", "b", T0);
        repo.speichern(a);
        repo.speichern(b);
        repo.speichern(b.mitInhalt("Gleich", "b2", T0.plusSeconds(5)));

        assertThat(tmp.resolve("notizen").resolve("gleich.md")).isRegularFile();
        assertThat(tmp.resolve("notizen").resolve("gleich-2.md")).isRegularFile();
        assertThat(tmp.resolve("notizen").resolve("gleich-3.md")).doesNotExist();
        assertThat(new NotizRepository(tmp).laden()).hasSize(2);
    }

    @Test
    void sortiertNachAenderungsdatumUndUeberspringtKaputtes() throws IOException {
        NotizRepository repo = new NotizRepository(tmp);
        repo.laden();
        Notiz alt = Notiz.neu(T0).mitInhalt("Alt", "", T0);
        Notiz neu = Notiz.neu(T0).mitInhalt("Neu", "", T0.plusSeconds(10));
        repo.speichern(alt);
        repo.speichern(neu);
        Files.writeString(tmp.resolve("notizen").resolve("kaputt.md"), "nur text", StandardCharsets.UTF_8);
        Files.writeString(tmp.resolve("notizen").resolve("andere.txt"), "egal", StandardCharsets.UTF_8);

        List<Notiz> geladen = new NotizRepository(tmp).laden();
        assertThat(geladen).containsExactly(neu, alt);
    }

    @Test
    void dateiIstUtf8MitLf() throws IOException {
        NotizRepository repo = new NotizRepository(tmp);
        repo.laden();
        repo.speichern(Notiz.neu(T0).mitInhalt("Ü", "ä\r\nö", T0));
        byte[] bytes = Files.readAllBytes(tmp.resolve("notizen").resolve("ue.md"));
        String s = new String(bytes, StandardCharsets.UTF_8);
        assertThat(s).contains("ä\nö").doesNotContain("\r");
    }
}
