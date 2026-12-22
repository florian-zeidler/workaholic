package de.florianzeidler.workaholic.domain;

import java.util.List;

/**
 * Eine Notiz, die per Wikilink auf eine andere verweist.
 *
 * @param quelle die verweisende Notiz
 * @param zeilen die Zeilen mit dem Link, auf etwa 120 Zeichen gekürzt (eine je Zeile im Text)
 */
public record Rueckverweis(Notiz quelle, List<String> zeilen) {}
