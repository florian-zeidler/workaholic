# CLAUDE.md – workaholic

## Projekt
Noch kein Code. Zweck, Technik, Aufbau und Befehle ergänzt das Ticket
zur Projekteinrichtung.

## Tests sind Pflicht
- Jede Änderung am Verhalten kommt mit Unit-Tests. Wo es geht: zuerst
  einen Test schreiben, der fehlschlägt, dann den Code.
- Wo Teile zusammenspielen (Datenbank, API, Dateien, externe Dienste):
  Integrationstests.
- Bei Änderungen an der Oberfläche: UI-Tests für die betroffenen Abläufe.
- Eine Fehlerbehebung beginnt mit einem Test, der den Fehler zeigt.
- Kein Push mit roten Tests. Tests nie überspringen, abschwächen oder
  löschen, damit sie grün werden. Ist ein Test falsch, im PR begründen.
- Lässt sich eine Testart nicht sinnvoll schreiben, im PR sagen, welche
  und warum.

## Arbeitsweise
- Nur ändern, was das Ticket verlangt.
- Kleine, nachvollziehbare Commits.
- Vor dem Push alle Tests und den Linter ausführen.
- PR-Text: Bezug zum Issue, was geändert wurde und warum, welche Tests
  neu sind.
- Bei Unklarheit im Issue nachfragen statt raten.
- Neue Abhängigkeiten nur mit Begründung im PR.

## Befehle
Werden bei der Projekteinrichtung ergänzt.
