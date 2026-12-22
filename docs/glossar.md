# Glossar Deutsch–Englisch

Bezeichner und Kommentare im Code sind englisch, die Oberfläche, die Dokumentation und das
Datenformat bleiben deutsch. Dieses Glossar stellt beide Seiten gegenüber. Neue Fachbegriffe
werden im selben PR hier eingetragen. Pro Begriff gilt genau ein englisches Wort.

## Fachbegriffe

| Deutsch | Englisch | Bedeutung |
|---|---|---|
| Anzeige | display | Formatierte oder rohe Darstellung einer Zeile im Editor |
| Anzeigetext | label | Text hinter `\|` in einem Wikilink, sonst der Titel |
| Auflösung | resolution | Zuordnung eines Linktitels zu einer Notiz |
| Aufzählungspunkt | bullet | Anstelle von `-` angezeigtes Listenzeichen |
| Bereich | segment | Abschnitt einer Zeile mit gleichem Stil (Text oder Markierung) |
| Checkbox | checkbox | Kästchen `[ ]` / `[x]` in einer Listenzeile |
| Datei | file | Markdown-Datei einer Notiz |
| Dateiname | file name | Name der Datei, aus dem Titel abgeleitet |
| Datenordner | data folder | Ordner, unter dem die Notizen liegen |
| erledigt | done | Abgehakte Checkbox |
| erstellt | created | Zeitpunkt des Anlegens einer Notiz |
| fehlend | missing | Linkziel, zu dem es keine Notiz gibt |
| geändert | modified | Zeitpunkt der letzten Änderung einer Notiz |
| Inhalt | content | Markdown-Text einer Notiz ohne Kopfdaten |
| Link-Index | link index | Verzeichnis, welche Notiz auf welchen Titel verlinkt |
| Liste | list | Aufzählung im Markdown-Text |
| Markierung | markup | Markdown-Zeichen, die in der Anzeige ausgeblendet werden |
| mehrdeutig | ambiguous | Linktitel, auf den mehrere Notizen passen |
| Notiz | note | Eine Datei mit Titel und Inhalt |
| Notizliste | note list | Liste aller Notizen links im Fenster |
| nummeriert | numbered | Geordnete Liste (`1.`) |
| offen | open | Nicht abgehakte Checkbox |
| Quelle | source | Verweisende Notiz bzw. unveränderte Quellzeile |
| roh | raw | Zeile mit sichtbarem Markdown-Text |
| Rückfrage | user prompt | Frage oder Warnung an den Benutzer |
| Rückverweis | backlink | Notiz, die per Wikilink auf die aktuelle verweist |
| Schnappschuss | snapshot | Gemerkter Zustand für Rückgängig/Wiederholen |
| Schreibmarke | caret | Einfügemarke im Editor |
| Stil | style | Formatierung eines Bereichs (fett, Überschrift, ...) |
| Titel | title | Name einer Notiz |
| Treffer | hit | Gefundener Link bzw. passende Notiz |
| Umbenennung | rename | Neuer Titel einer Notiz samt Anpassung der Links |
| Wikilink | wikilink | Link der Form `[[Titel]]` oder `[[Titel\|Anzeigetext]]` |
| Zaun | fence | Begrenzung eines Code-Blocks (```` ``` ```` oder `~~~`) |
| Zeile | line | Eine Textzeile des Markdown-Textes |
| Zeitstempel | timestamp | Zeitangabe in UTC, auf Sekunden genau |
| Ziel | target | Notiz bzw. Titel, auf den ein Link zeigt |
| Zitat | quote | Mit `>` eingeleiteter Block |

## Bezeichner aus `src/main`

Lokale Variablen, Parameter und Testnamen stehen nicht in der Tabelle, folgen aber den
Fachbegriffen. Typen sind ohne Paket angegeben, Mitglieder mit ihrem Typ davor. Die Tabelle
nennt die Bezeichner, wie sie vor der Umbenennung hießen.

**Bleibt deutsch (Datenformat):** die Front-Matter-Schlüssel `typ`, `titel`, `erstellt`,
`geaendert`, der Wert `notiz`, der Ordner `notizen`, der Datenordner `workaholic-daten` und der
Dateiname `unbenannt`.

| Art | Deutsch (bisher) | Englisch (neu) |
|---|---|---|
| Typ | `Aufloesung` | `LinkResolution` |
| Methode | `Aufloesung.aufloesen` | `resolve` |
| Methode | `Aufloesung.fehlt` | `missing` |
| Methode | `Aufloesung.mehrdeutig` | `ambiguous` |
| Methode | `Aufloesung.titelVergeben` | `titleTaken` |
| Record-Komponente | `Aufloesung.treffer` | `hitCount` |
| Record-Komponente | `Aufloesung.ziel` | `target` |
| Typ | `Dateinamen` | `FileNames` |
| Methode | `Dateinamen.basisname` | `baseName` |
| Methode | `Dateinamen.eindeutig` | `unique` |
| Konstante | `Dateinamen.ENDUNG` | `EXTENSION` |
| Konstante | `Dateinamen.MAX_LAENGE` | `MAX_LENGTH` |
| Konstante | `Dateinamen.RESERVIERT` | `RESERVED` |
| Konstante | `Dateinamen.STANDARD` | `DEFAULT_NAME` |
| Typ | `Hauptfenster` | `MainWindow` |
| Feld | `Hauptfenster.aktuell` | `current` |
| Methode | `Hauptfenster.anzeigen` | `showNote` |
| Feld | `Hauptfenster.fuellt` | `filling` |
| Methode | `Hauptfenster.geaendert` | `hasUnsavedChanges` |
| Feld | `Hauptfenster.hinweis` | `hint` |
| Methode | `Hauptfenster.hinweisMehrdeutig` | `ambiguousHint` |
| Methode | `Hauptfenster.linkOeffnen` | `openLink` |
| Feld | `Hauptfenster.liste` | `noteList` |
| Methode | `Hauptfenster.neueNotiz` | `newNote` |
| Feld | `Hauptfenster.notizen` | `notes` |
| Methode | `Hauptfenster.notizOeffnen` | `openNote` |
| Feld | `Hauptfenster.rueckfragen` | `prompts` |
| Feld | `Hauptfenster.rueckverweise` | `backlinks` |
| Methode | `Hauptfenster.rueckverweiseAktualisieren` | `refreshBacklinks` |
| Feld | `Hauptfenster.rueckverweiseTitel` | `backlinksTitle` |
| Typ | `Hauptfenster.RueckverweisZelle` | `BacklinkCell` |
| Methode | `Hauptfenster.speichern` | `save` |
| Methode | `Hauptfenster.sperren` | `lock` |
| Feld | `Hauptfenster.titel` | `title` |
| Element-ID | `#hinweis` | `#hint` |
| Methode | `LinkIndex.aktualisieren` | `update` |
| Methode | `LinkIndex.aufbauen` | `build` |
| Methode | `LinkIndex.aufgeloestZu` | `resolvesTo` |
| Feld | `LinkIndex.ausgehend` | `outgoing` |
| Feld | `LinkIndex.eingehend` | `incoming` |
| Methode | `LinkIndex.entfernen` | `remove` |
| Methode | `LinkIndex.kuerzen` | `shorten` |
| Konstante | `LinkIndex.MAX_ZEILE` | `MAX_LINE_LENGTH` |
| Feld | `LinkIndex.notizen` | `notes` |
| Methode | `LinkIndex.rueckverweise` | `backlinks` |
| Typ | `LinkIndex.Treffer` | `Hit` |
| Methode | `LinkIndex.treffer` | `hits` |
| Record-Komponente | `LinkIndex.Treffer.zeile` | `line` |
| Record-Komponente | `LinkIndex.Treffer.zeilenStart` | `lineStart` |
| Record-Komponente | `LinkIndex.Treffer.ziel` | `target` |
| Element-ID | `#liste` | `#noteList` |
| Methode | `MarkdownEditor.abgleichen` | `reconcile` |
| Methode | `MarkdownEditor.anzeigeText` | `displayText` |
| Feld | `MarkdownEditor.arten` | `kinds` |
| Feld | `MarkdownEditor.artStil` | `styledKinds` |
| Feld | `MarkdownEditor.aufloeser` | `resolver` |
| Methode | `MarkdownEditor.beiAenderung` | `onChange` |
| Methode | `MarkdownEditor.beiMaus` | `onMouse` |
| Methode | `MarkdownEditor.beiTaste` | `onKey` |
| Methode | `MarkdownEditor.checkboxUmschalten` | `toggleCheckbox` |
| Methode | `MarkdownEditor.darstellen` | `render` |
| Feld | `MarkdownEditor.geplant` | `scheduled` |
| Feld | `MarkdownEditor.intern` | `internal` |
| Methode | `MarkdownEditor.istRoh` | `isRaw` |
| Methode | `MarkdownEditor.klassen` | `styleClasses` |
| Methode | `MarkdownEditor.klick` | `click` |
| Methode | `MarkdownEditor.laden` | `load` |
| Methode | `MarkdownEditor.laufErsetzen` | `replaceRun` |
| Feld | `MarkdownEditor.letzterSchnappschuss` | `lastSnapshot` |
| Konstante | `MarkdownEditor.MAX_SCHNAPPSCHUESSE` | `MAX_SNAPSHOTS` |
| Methode | `MarkdownEditor.neuStilen` | `restyle` |
| Methode | `MarkdownEditor.planen` | `scheduleSync` |
| Feld | `MarkdownEditor.quelle` | `source` |
| Feld | `MarkdownEditor.rohBis` | `rawTo` |
| Feld | `MarkdownEditor.rohVon` | `rawFrom` |
| Feld | `MarkdownEditor.rueckgaengig` | `undoStack` |
| Feld | `MarkdownEditor.schmutzig` | `dirty` |
| Typ | `MarkdownEditor.Schnappschuss` | `Snapshot` |
| Record-Komponente | `MarkdownEditor.Schnappschuss.spalte` | `column` |
| Record-Komponente | `MarkdownEditor.Schnappschuss.zeile` | `line` |
| Methode | `MarkdownEditor.schnappschussMerken` | `recordSnapshot` |
| Methode | `MarkdownEditor.setAufloeser` | `setResolver` |
| Feld | `MarkdownEditor.wiederholen` | `redoStack` |
| Methode | `MarkdownEditor.zaehlen` | `countNewlines` |
| Methode | `MarkdownEditor.zuruecksetzen` | `restore` |
| Konstante | `MarkdownEditor.ZUSAMMENFASSEN_MS` | `MERGE_WINDOW_MS` |
| Feld | `MarkdownEditor.zusatz` | `extraLine` |
| Typ | `MarkdownZeilen` | `MarkdownLines` |
| Typ | `MarkdownZeilen.Art` | `SegmentKind` |
| Enum-Wert | `MarkdownZeilen.Art.MARKIERUNG` | `MARKUP` |
| Methode | `MarkdownZeilen.arten` | `kinds` |
| Typ | `MarkdownZeilen.Bereich` | `Segment` |
| Record-Komponente | `MarkdownZeilen.Bereich.art` | `kind` |
| Record-Komponente | `MarkdownZeilen.Bereich.ende` | `end` |
| Record-Komponente | `MarkdownZeilen.Bereich.stile` | `styles` |
| Methode | `MarkdownZeilen.besuchen` | `visit` |
| Methode | `MarkdownZeilen.blockGrenzen` | `blockBounds` |
| Methode | `MarkdownZeilen.enthaeltStil` | `containsStyle` |
| Methode | `MarkdownZeilen.laeufe` | `runs` |
| Methode | `MarkdownZeilen.leereStile` | `emptyStyles` |
| Konstante | `MarkdownZeilen.LISTENMARKE` | `LIST_MARKER` |
| Methode | `MarkdownZeilen.listenmarken` | `listMarkers` |
| Methode | `MarkdownZeilen.normal` | `plainLine` |
| Methode | `MarkdownZeilen.schliesst` | `closes` |
| Typ | `MarkdownZeilen.Stil` | `Style` |
| Enum-Wert | `MarkdownZeilen.Stil.CHECKBOX_ERLEDIGT` | `CHECKBOX_DONE` |
| Enum-Wert | `MarkdownZeilen.Stil.CHECKBOX_OFFEN` | `CHECKBOX_OPEN` |
| Enum-Wert | `MarkdownZeilen.Stil.CODEBLOCK` | `CODE_BLOCK` |
| Enum-Wert | `MarkdownZeilen.Stil.FETT` | `BOLD` |
| Enum-Wert | `MarkdownZeilen.Stil.KURSIV` | `ITALIC` |
| Enum-Wert | `MarkdownZeilen.Stil.LISTE` | `LIST` |
| Enum-Wert | `MarkdownZeilen.Stil.NUMMERIERT` | `NUMBERED` |
| Enum-Wert | `MarkdownZeilen.Stil.ZITAT` | `QUOTE` |
| Methode | `MarkdownZeilen.stilSetzen` | `addStyle` |
| Methode | `MarkdownZeilen.stilVon` | `styleOf` |
| Methode | `MarkdownZeilen.unbehandelt` | `unhandled` |
| Methode | `MarkdownZeilen.wikilinks` | `applyWikilinks` |
| Typ | `MarkdownZeilen.Zaun` | `Fence` |
| Record-Komponente | `MarkdownZeilen.Zaun.laenge` | `length` |
| Record-Komponente | `MarkdownZeilen.Zaun.zeichen` | `character` |
| Methode | `MarkdownZeilen.zaunIn` | `fenceAt` |
| Methode | `MarkdownZeilen.zeilen` | `lines` |
| Typ | `MarkdownZeilen.ZeilenArt` | `LineKind` |
| Enum-Wert | `MarkdownZeilen.ZeilenArt.ZAUN_AUF` | `FENCE_OPEN` |
| Enum-Wert | `MarkdownZeilen.ZeilenArt.ZAUN_ZU` | `FENCE_CLOSE` |
| Methode | `MarkdownZeilen.zerlegen` | `split` |
| CSS-Klasse | `.md-checkbox-erledigt (ohne Regel)` | `.md-checkbox-done` |
| CSS-Klasse | `.md-checkbox-offen (ohne Regel)` | `.md-checkbox-open` |
| CSS-Klasse | `.md-codeblock` | `.md-code-block` |
| CSS-Klasse | `.md-fett` | `.md-bold` |
| CSS-Klasse | `.md-kursiv` | `.md-italic` |
| CSS-Klasse | `.md-liste` | `.md-list` |
| CSS-Klasse | `.md-markierung` | `.md-markup` |
| CSS-Klasse | `.md-nummeriert (ohne Regel)` | `.md-numbered` |
| CSS-Klasse | `.md-zitat` | `.md-quote` |
| Element-ID | `#neueNotiz` | `#newNote` |
| Typ | `Notiz` | `Note` |
| Record-Komponente | `Notiz.erstellt` | `created` |
| Record-Komponente | `Notiz.geaendert` | `modified` |
| Record-Komponente | `Notiz.inhalt` | `content` |
| Methode | `Notiz.mitInhalt` | `withContent` |
| Methode | `Notiz.neu` | `create` |
| Record-Komponente | `Notiz.titel` | `title` |
| Konstante | `Notiz.TYP` | `TYPE` |
| Typ | `NotizRepository` | `NoteRepository` |
| Feld | `NotizRepository.dateinamen` | `fileNames` |
| Methode | `NotizRepository.gespeichert` | `saved` |
| Methode | `NotizRepository.laden` | `load` |
| Methode | `NotizRepository.notizenOrdner` | `notesFolder` |
| Feld | `NotizRepository.ordner` | `folder` |
| Methode | `NotizRepository.passt` | `fits` |
| Methode | `NotizRepository.speichern` | `save` |
| Typ | `NotizSerializer` | `NoteSerializer` |
| Methode | `NotizSerializer.lesen` | `read` |
| Methode | `NotizSerializer.pflicht` | `required` |
| Methode | `NotizSerializer.schreiben` | `write` |
| Konstante | `NotizSerializer.TRENNER` | `DELIMITER` |
| Methode | `NotizSerializer.zeit` | `timestamp` |
| Typ | `Rueckfragen` | `UserPrompts` |
| Methode | `Rueckfragen.bestaetigen` | `confirm` |
| Methode | `Rueckfragen.dialoge` | `dialogs` |
| Typ | `Rueckverweis` | `Backlink` |
| Record-Komponente | `Rueckverweis.quelle` | `source` |
| Record-Komponente | `Rueckverweis.zeilen` | `lines` |
| Element-ID | `#rueckverweise` | `#backlinks` |
| Element-ID | `#rueckverweiseTitel` | `#backlinksTitle` |
| Element-ID | `#speichern` | `#save` |
| Element-ID | `#titel` | `#title` |
| Typ | `Umbenennung` | `RenamePlan` |
| Record-Komponente | `Umbenennung.geaenderte` | `changed` |
| Konstante | `Umbenennung.LEER` | `EMPTY` |
| Methode | `Umbenennung.planen` | `plan` |
| CSS-Klasse | `.wikilink-fehlt` | `.wikilink-missing` |
| CSS-Klasse | `.wikilink-mehrdeutig` | `.wikilink-ambiguous` |
| Methode | `Wikilinks.anzeige` | `label` |
| Methode | `Wikilinks.codeMaske` | `codeMask` |
| Methode | `Wikilinks.finden` | `find` |
| Methode | `Wikilinks.lesen` | `parseAt` |
| Record-Komponente | `Wikilinks.Link.anzeigeRoh` | `rawLabel` |
| Record-Komponente | `Wikilinks.Link.ende` | `end` |
| Record-Komponente | `Wikilinks.Link.ziel` | `target` |
| Methode | `Wikilinks.normalisiert` | `normalized` |
| Methode | `Wikilinks.umbenennen` | `rename` |
| Methode | `Wikilinks.verlinkbar` | `linkable` |
| Methode | `Wikilinks.zaehlen` | `count` |
| Typ | `ZeilenAnzeige` | `LineDisplay` |
| Methode | `ZeilenAnzeige.anzeigeVersatz` | `displayOffset` |
| Konstante | `ZeilenAnzeige.BOX_ERLEDIGT` | `BOX_DONE` |
| Konstante | `ZeilenAnzeige.BOX_OFFEN` | `BOX_OPEN` |
| Methode | `ZeilenAnzeige.checkboxQuellIndex` | `checkboxSourceIndex` |
| Methode | `ZeilenAnzeige.laeufe` | `runs` |
| Feld | `ZeilenAnzeige.laeufe` | `runs` |
| Typ | `ZeilenAnzeige.Lauf` | `Run` |
| Record-Komponente | `ZeilenAnzeige.Lauf.ende` | `end` |
| Record-Komponente | `ZeilenAnzeige.Lauf.markierung` | `markup` |
| Record-Komponente | `ZeilenAnzeige.Lauf.stile` | `styles` |
| Konstante | `ZeilenAnzeige.PUNKT` | `BULLET` |
| Feld | `ZeilenAnzeige.quelle` | `source` |
| Methode | `ZeilenAnzeige.quelle` | `source` |
| Methode | `ZeilenAnzeige.quellVersatz` | `sourceOffset` |
| Methode | `ZeilenAnzeige.roh` | `raw` |
| Methode | `ZeilenAnzeige.stileAn` | `stylesAt` |
| Methode | `ZeilenAnzeige.von` | `from` |
| Feld | `ZeilenAnzeige.zuQuelle` | `toSource` |
