# Datenformat

## Ablage

- Datenordner: standardmäßig `~/workaholic-daten` (Benutzerordner, plattformunabhängig über `java.nio.file.Path`).
- Notizen liegen im Unterordner `notizen/`. Der Ordner wird beim ersten Start angelegt.
- Eine Datei pro Eintrag, Endung `.md`, UTF-8, Zeilenende LF.

## Dateiaufbau

```markdown
---
id: 56cd8fa9-bfb3-465d-825a-35dd467aff81
typ: notiz
titel: Meine erste Notiz
erstellt: '2026-01-02T03:04:05Z'
geaendert: '2026-02-03T04:05:06Z'
---
Der Inhalt als Markdown.
```

| Feld | Bedeutung |
|------|-----------|
| `id` | UUID, ändert sich nie |
| `typ` | `notiz` (später weitere Typen) |
| `titel` | Titel als Text, darf leer sein |
| `erstellt` | ISO-8601, UTC, auf Sekunden genau |
| `geaendert` | ISO-8601, UTC, auf Sekunden genau |

Nach dem zweiten `---` folgt der Inhalt unverändert. Zeitstempel dürfen beim Lesen mit
oder ohne Anführungszeichen stehen. Dateien ohne gültiges Front-Matter werden beim Laden
übersprungen (Hinweis auf stderr) und nie verändert.

## Dateinamen

Aus dem Titel abgeleitet:

1. Kleinbuchstaben, `ä ö ü ß` werden zu `ae oe ue ss`, übrige Akzente entfallen.
2. Alles außer `a-z` und `0-9` wird zu einem Bindestrich; Bindestriche am Rand entfallen.
3. Höchstens 80 Zeichen. Leerer Titel ergibt `unbenannt`.
4. Von Windows reservierte Namen (`con`, `nul`, `com1` …) erhalten das Suffix `-1`.
5. Kollision mit einer anderen Datei: Zähler ab 2 (`titel.md`, `titel-2.md`, `titel-3.md`).

Ändert sich der Titel, wird die Datei beim Speichern umbenannt.

## Links zwischen Notizen (Wikilinks)

Im Markdown-Text kann auf andere Notizen verwiesen werden. Es gibt kein zusätzliches Feld im
Front-Matter; Links stehen nur im Text und bleiben im Texteditor lesbar.

- `[[Titel]]` verweist auf die Notiz mit diesem Titel.
- `[[Titel|Anzeigetext]]` zeigt in der Vorschau den Anzeigetext statt des Titels.
- Auflösung über den Titel: Groß-/Kleinschreibung egal, Leerzeichen am Rand werden ignoriert.
- Gibt es mehrere Notizen mit dem Titel, gilt die zuletzt geänderte (`geaendert`).
- Gibt es keine, ist der Link „offen“; ein Klick in der Vorschau legt die Notiz an.
- Der Titel im Link enthält kein `[`, `]`, `|` und keinen Zeilenumbruch. Notizen mit solchen
  Zeichen im Titel lassen sich nicht verlinken.
- In Code-Blöcken (``` oder ~~~) und Inline-Code (`` `…` ``) sind `[[…]]` keine Links.
  Ein `[[` ohne passendes `]]` in derselben Zeile ist ebenfalls kein Link.
- Ändert sich der Titel einer Notiz, werden die Links in anderen Notizen angepasst (nach
  Rückfrage); Anzeigetexte bleiben erhalten. Nur Dateien, deren Text sich ändert, werden neu
  geschrieben.
- Rückverweise („Rückverweise (n)“ unter der Notiz) werden beim Start im Speicher aufgebaut und
  beim Speichern je Notiz aktualisiert; es gibt keine zusätzliche Datei und kein Feld im Front-Matter.
