package de.florianzeidler.workaholic.domain;

import java.util.List;

/**
 * A note that links to another one via wikilink.
 *
 * @param source the linking note
 * @param lines the lines containing the link, shortened to about 120 characters (one per line in the text)
 */
public record Backlink(Note source, List<String> lines) {}
