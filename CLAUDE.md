# CLAUDE.md – workaholic

## Projekt
Persönliches Informationsmanagement (PIM) als Desktop-Anwendung für
Notizen, Aufgaben und Projekte. Daten liegen nur lokal als Markdown-Dateien.
Läuft als eigenständige App auf Windows und macOS.

## Technik
- Java (LTS-Version laut pom.xml), Build mit Maven über den Wrapper ./mvnw
- Oberfläche: JavaFX
- Markdown: commonmark-java, Kopfdaten als YAML-Front-Matter
- Tests: JUnit 5, AssertJ, TestFX
- Datenformat: siehe docs/datenformat.md. Änderungen am Format nur mit
  Anpassung dieses Dokuments und Migration bestehender Dateien.

## Oberflächentexte
- Sichtbare Texte (Beschriftungen, Hinweise, Rückfragen, Warnungen) stehen
  nie im Java-Code, sondern in messages.properties (UTF-8) unter
  src/main/resources/de/florianzeidler/workaholic/ui/.
- Zugriff über die Klasse Messages im Paket ui (Messages.get("schluessel", args)),
  gebaut nur mit den i18n-Bordmitteln von Java: java.util.ResourceBundle,
  Platzhalter mit java.text.MessageFormat. Keine zusätzliche Bibliothek.
- Schlüssel englisch und nach Bereich gegliedert (z. B. note.new). Deutsch
  ist die Grundfassung ohne Sprachkürzel.

## Wortergänzung
- Jedes neue freie Textfeld (ohne eigene Vorschläge oder feste Auswahl) bekommt die
  Wortergänzung: im Konstruktor `WordCompletionPopup.install(feld, wortVorschlaege)`
  aufrufen, mit dem `WordSuggester` aus dem `MainWindow`.

## Befehle
- Alle Tests inkl. UI-Tests (ohne Bildschirm): ./mvnw verify
- Nur Unit-Tests (*Test): ./mvnw test
- App starten: ./mvnw javafx:run
- UI-Tests laufen mit der fensterlosen JavaFX-Plattform (JavaFX 26,
  -Dglass.platform=Headless, in der pom.xml als ui.test.args gesetzt).

## Tests sind Pflicht
- Jede Änderung am Verhalten kommt mit Unit-Tests (*Test, Surefire).
  Wo es geht: erst ein Test, der fehlschlägt, dann der Code.
- Dateizugriffe und Zusammenspiel mehrerer Klassen: Integrationstests
  (*IT, Failsafe) mit echten Dateien in @TempDir.
- Änderungen an der Oberfläche: UI-Tests mit TestFX (*UiIT), lauffähig
  ohne Bildschirm.
- Eine Fehlerbehebung beginnt mit einem Test, der den Fehler zeigt.
- Kein Push mit roten Tests. Tests nie überspringen, abschwächen oder
  löschen, damit sie grün werden. Ist ein Test falsch, im PR begründen.
- Lässt sich eine Testart nicht sinnvoll schreiben, im PR sagen, welche
  und warum.

## Plattformen
- Pfade nur über java.nio.file.Path, nie mit "/" zusammensetzen.
- Dateien immer UTF-8 mit Zeilenende LF lesen und schreiben.
- Dateinamen ohne Zeichen, die Windows verbietet (\ / : * ? " < > |).
- Code muss unter Windows, macOS und Linux laufen.

## Sprache
- Bezeichner und Kommentare im Code (Java, CSS, pom.xml) sind englisch.
- Neue Fachbegriffe im selben PR in docs/glossar.md eintragen, pro Begriff
  genau ein englisches Wort.
- Oberflächentexte, Dokumentation, Tickets und PRs bleiben deutsch.
- Das Datenformat bleibt wie in docs/datenformat.md (deutsche Schlüssel).

## Arbeitsweise
- Nur ändern, was das Ticket verlangt.
- Kleine, nachvollziehbare Commits.
- Vor dem Push ./mvnw verify ausführen.
- PR-Text: Bezug zum Issue, was geändert wurde und warum, welche Tests
  neu sind.
- Bei Unklarheit im Issue nachfragen statt raten.
- Neue Abhängigkeiten nur mit Begründung im PR.
