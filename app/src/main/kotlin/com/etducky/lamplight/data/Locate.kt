package com.etducky.lamplight.data

import kotlinx.coroutines.CancellationException
import kotlin.math.abs

private const val SEARCH_LIMIT = 20

/**
 * Finds a title from the requests server in the media library. The requests server remembers a
 * library id for each title, but that id can be out of date and point at something else, so it is
 * only trusted when the item it leads to is the same title. Otherwise the library is searched by name.
 */
suspend fun MediaServer.locate(wanted: Item, hintId: String?): Item? {
    val hinted = hintId?.let { id -> quietly { item(id) } }
    if (hinted != null && sameTitle(hinted, wanted)) return hinted
    val query = BrowseQuery(parentId = null, term = wanted.name, filter = ItemFilter(types = setOf(wanted.type)))
    val found = quietly { browse(query, 0, SEARCH_LIMIT).items }.orEmpty()
    return found.firstOrNull { sameTitle(it, wanted) } ?: hinted?.takeIf { sameRelease(it, wanted) }
}

/** Same kind of thing, same name once spelling details are set aside, and release years within one. */
fun sameTitle(a: Item, b: Item): Boolean =
    a.type == b.type && titleKey(a.name) == titleKey(b.name) && yearsAgree(a.productionYear, b.productionYear)

/** A weaker match for a title the two servers spell differently: same kind and exactly the same year. */
private fun sameRelease(a: Item, b: Item): Boolean =
    a.type == b.type && a.productionYear != null && a.productionYear == b.productionYear

fun titleKey(name: String): String = name.lowercase().replace("&", "and").filter { it.isLetterOrDigit() }

private fun yearsAgree(a: Int?, b: Int?): Boolean = a == null || b == null || abs(a - b) <= 1

private suspend fun <T> quietly(request: suspend () -> T): T? = try {
    request()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}
