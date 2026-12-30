# workaholic

Persönliches Informationsmanagement als Desktop-Anwendung für Windows und macOS. Alle Daten
liegen nur lokal, als Markdown-Dateien, die sich mit jedem Texteditor lesen lassen.

Bisher verwaltet workaholic Notizen. Aufgaben und Projekte sind geplant.

## Funktionen

- **Notizen:** anlegen und bearbeiten, gespeichert wird automatisch. Die zuletzt geänderte Notiz
  steht oben, eingeordnet wird sie, sobald du sie verlässt.
- **Editor mit Live-Vorschau:** Markdown erscheint formatiert, nur die Zeile mit der
  Schreibmarke zeigt den Rohtext. Checkboxen lassen sich anklicken.
- **Wikilinks:** `[[Titel]]` oder `[[Titel|Anzeigetext]]` verweist auf eine andere Notiz. Beim
  Tippen von `[[` erscheinen passende Titel. Ein Klick auf einen Link ohne Ziel legt die Notiz an.
- **Wortergänzung:** Ab drei getippten Buchstaben schlägt workaholic im Editor und im Titelfeld
  passende deutsche Wörter vor, zuerst eigene Wörter aus deinen Notizen (ab zwei Vorkommen), dann
  Wörter aus einer mitgelieferten Liste. Tab übernimmt, Pfeiltasten und Enter wählen, Escape
  schließt. Alles läuft lokal.
- **Umbenennen:** Ändert sich ein Titel, passt workaholic die Links in anderen Notizen nach
  Rückfrage an.
- **Rückverweise:** Unter jeder Notiz steht, welche Notizen auf sie verlinken.

## Speichern

Notizen werden automatisch gespeichert, eine Schaltfläche „Speichern“ gibt es nicht. Änderungen am
Text (auch Checkboxen, Rückgängig und Wiederholen) werden etwa eine Sekunde nach der letzten Eingabe
geschrieben. Ein geänderter Titel wird übernommen, wenn das Titelfeld verlassen oder Enter gedrückt
wird. Vor dem Wechsel zu einer anderen Notiz, vor „Neue Notiz“ und vor dem Schließen des Fensters
werden ausstehende Änderungen sofort gespeichert. Unveränderte Notizen werden nicht geschrieben, eine
leere neue Notiz erzeugt keine Datei. Schlägt das Speichern fehl, erscheint ein Hinweis, der Text
bleibt im Editor, und die App wechselt oder schließt erst nach Rückfrage.

## Installation

Die Pakete liegen unter
[Releases](https://github.com/florian-zeidler/workaholic/releases).

| System | Datei | Voraussetzung |
|---|---|---|
| Windows | `workaholic-<version>-windows.jar` | Java 25 |
| macOS (Apple Silicon) | `workaholic-<version>-macos-arm64.zip` | keine, Java ist enthalten |

- **Windows:** `java -jar workaholic-<version>-windows.jar`
- **macOS:** ZIP entpacken und `Workaholic.app` starten. Beim ersten Start blockiert macOS die
  App, weil sie nicht bei Apple beglaubigt ist. Freigeben lässt sie sich unter
  Systemeinstellungen, Datenschutz & Sicherheit, „Dennoch öffnen“.

## Daten

Die Notizen liegen im Benutzerordner unter `workaholic-daten/notizen`, eine Datei pro Notiz. Der
Aufbau steht in [docs/datenformat.md](docs/datenformat.md).

## Entwicklung

Voraussetzung ist ein JDK 25. Maven muss nicht installiert sein, der Wrapper `./mvnw` lädt es
herunter. Unter Windows heißt der Befehl `mvnw.cmd`.

| Befehl | Zweck |
|---|---|
| `./mvnw javafx:run` | App starten |
| `./mvnw test` | nur Unit-Tests |
| `./mvnw verify` | alle Tests, auch die UI-Tests (ohne Bildschirm) |
| `./mvnw package` | JAR für das eigene System unter `target/workaholic-<version>-executable.jar` |

Die Oberfläche ist mit JavaFX gebaut. Bezeichner und Kommentare im Code sind englisch,
Oberflächentexte und Dokumentation deutsch.

### Mit Claude arbeiten

Ein Kommentar mit `@claude` in einem Ticket startet die Umsetzung. Claude arbeitet pro Ticket auf
einem Branch und öffnet den Pull Request selbst. Kommentare mit `@claude` im Pull Request führen
die Arbeit auf demselben Branch fort. Claude startet nur, wenn der Inhaber des Repos schreibt.
Das Mergen bleibt beim Menschen.

### Weitere Dokumentation

- [CLAUDE.md](CLAUDE.md): Regeln für Code, Tests und Pull Requests
- [docs/datenformat.md](docs/datenformat.md): Aufbau der Dateien
- [docs/glossar.md](docs/glossar.md): Fachbegriffe Deutsch–Englisch
- [docs/releasing.md](docs/releasing.md): Versionen und Releases

## Lizenz

[GNU General Public License, Version 3](LICENSE)

Die Wortliste für die Wortergänzung stammt aus wordfreq (CC BY-SA 4.0) und dem Wörterbuch
igerman98 (GPL 2 oder 3) und steht unter GPL 3, siehe
[Quelle und Lizenz](src/main/resources/de/florianzeidler/workaholic/words/words-de-license.txt).

Enthält den Kern von [Vrapper](https://github.com/vrapper/vrapper) (GPL 3 oder neuer), siehe
[Herkunft und Änderungen](src/main/resources/net/sourceforge/vrapper/vrapper-license.txt).
