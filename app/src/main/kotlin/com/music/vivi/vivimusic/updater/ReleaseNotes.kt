package com.music.vivi.vivimusic.updater

private val heading = Regex("""^#{1,6}\s+(.+)$""")
private val bullet = Regex("""^[-*+]\s+(.+)$""")
private val blockQuote = Regex("""^>\s*""")

/** Format GitHub release Markdown as ordered headings, paragraphs and list items. */
internal fun parseReleaseNotes(markdown: String): List<ChangelogSection> = buildList {
    var title = ""
    val paragraphs = mutableListOf<String>()
    val items = mutableListOf<String>()
    var afterBlank = true

    fun flush() {
        if (title.isNotBlank() || paragraphs.isNotEmpty() || items.isNotEmpty()) {
            add(
                ChangelogSection(
                    title,
                    items.toList(),
                    paragraphs.joinToString("\n\n").takeIf { it.isNotBlank() },
                ),
            )
        }
        title = ""
        paragraphs.clear()
        items.clear()
    }

    for (raw in markdown.lineSequence()) {
        val line = raw.trim().replace(blockQuote, "")
        if (line.isBlank()) {
            afterBlank = true
            continue
        }
        val headingText = heading.matchEntire(line)?.groupValues?.get(1)
        val bulletText = bullet.matchEntire(line)?.groupValues?.get(1)
        when {
            headingText != null -> {
                flush()
                title = headingText
            }
            bulletText != null -> items.add(bulletText)
            items.isNotEmpty() && !afterBlank && raw.firstOrNull()?.isWhitespace() == true ->
                items[items.lastIndex] += " $line"
            else -> {
                if (items.isNotEmpty()) flush()
                if (paragraphs.isEmpty() || afterBlank) paragraphs.add(line)
                else paragraphs[paragraphs.lastIndex] += " $line"
            }
        }
        afterBlank = false
    }
    flush()
}
