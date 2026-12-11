package com.etducky.lamplight.data

private val SPACES = Regex("""\s+""")

/**
 * The channels to list in Live TV: those in the chosen group whose name has every word typed, in
 * any order and any case. [groupOf] gives a channel's group by its id. Channels from a media server
 * have none, so they only show while no group is chosen.
 */
fun channelsMatching(channels: List<Item>, groupOf: (String) -> String?, group: String?, term: String): List<Item> {
    // Nothing typed leaves one empty word, which every name contains.
    val words = term.trim().split(SPACES)
    return channels.filter { channel ->
        (group == null || groupOf(channel.id) == group) && words.firstOrNull { !channel.name.contains(it, ignoreCase = true) } == null
    }
}
