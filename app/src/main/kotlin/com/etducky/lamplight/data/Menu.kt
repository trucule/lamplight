package com.etducky.lamplight.data

// The order of the buttons along the top of Home. Entries are known by a key, and only keys are saved.

/** Puts the entries in the saved order. Anything not seen before keeps its place after the rest. */
fun arrangeMenu(keys: List<String>, saved: List<String>): List<String> {
    val position = saved.withIndex().associate { (index, key) -> key to index }
    return keys.sortedBy { position[it] ?: (saved.size + keys.indexOf(it)) }
}

/** Moves one entry a step left (-1) or right (+1). A move off either end leaves the order alone. */
fun moveMenuEntry(keys: List<String>, key: String, step: Int): List<String> {
    val from = keys.indexOf(key)
    val to = from + step
    if (from < 0 || to !in keys.indices) return keys
    return keys.toMutableList().apply { add(to, removeAt(from)) }
}
