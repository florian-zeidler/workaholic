package de.florianzeidler.workaholic.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Plan für das Anpassen der Links, wenn eine Notiz einen neuen Titel bekommt.
 *
 * @param links Anzahl der anzupassenden Links
 * @param geaenderte die Notizen mit angepasstem Text (nur solche, deren Text sich ändert)
 */
public record Umbenennung(int links, List<Notiz> geaenderte) {

    public static final Umbenennung LEER = new Umbenennung(0, List.of());

    /**
     * Berechnet die Anpassung. Links werden nur angepasst, wenn der alte Titel die umbenannte Notiz
     * trifft (bei mehrdeutigem Titel: sie ist die zuletzt geänderte) und der neue Titel verlinkbar ist.
     */
    public static Umbenennung planen(List<Notiz> alle, Notiz umbenannte, String neuerTitel, Instant jetzt) {
        String alt = umbenannte.titel();
        if (Wikilinks.normalisiert(alt).isEmpty() || !Wikilinks.verlinkbar(neuerTitel)
                || Wikilinks.normalisiert(alt).equals(Wikilinks.normalisiert(neuerTitel))) {
            return LEER;
        }
        Aufloesung a = Aufloesung.aufloesen(alle, alt);
        if (a.ziel() == null || !a.ziel().id().equals(umbenannte.id())) {
            return LEER;
        }
        int summe = 0;
        List<Notiz> geaendert = new ArrayList<>();
        for (Notiz n : alle) {
            if (n.id().equals(umbenannte.id())) {
                continue;
            }
            int anzahl = Wikilinks.zaehlen(n.inhalt(), alt);
            if (anzahl == 0) {
                continue;
            }
            String neu = Wikilinks.umbenennen(n.inhalt(), alt, neuerTitel);
            if (!neu.equals(n.inhalt())) {
                summe += anzahl;
                geaendert.add(n.mitInhalt(n.titel(), neu, jetzt));
            }
        }
        return new Umbenennung(summe, geaendert);
    }
}
