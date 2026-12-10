package com.etducky.lamplight.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.etducky.lamplight.data.BrowseQuery
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.ItemsPage
import com.etducky.lamplight.data.friendlyMessage
import kotlinx.coroutines.CancellationException

const val PAGE_SIZE = 60
private const val MAX_CACHED_GRIDS = 8

/** Loads a grid one page at a time as it scrolls. */
class PagedItems(private val fetch: suspend (startIndex: Int, limit: Int) -> ItemsPage) {
    val items = mutableStateListOf<Item>()
    var total by mutableIntStateOf(Int.MAX_VALUE)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Set after something was watched, so check marks and progress bars get refreshed in place. */
    var stale = false

    val isLoading: Boolean get() = items.isEmpty() && error == null && total != 0

    /** Shown in place of an empty grid. */
    val emptyMessage: String get() = error ?: "Nothing matches. Clear a filter or try another search."

    /** Reloads what is already on screen without moving it. */
    suspend fun refresh() {
        if (!stale || items.isEmpty()) return
        stale = false
        try {
            val fresh = fetch(0, items.size).items
            items.clear()
            items.addAll(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            stale = true
        }
    }

    suspend fun loadMore() {
        if (items.size >= total) return
        try {
            val page = fetch(items.size, PAGE_SIZE)
            total = page.totalRecordCount
            items += page.items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = friendlyMessage(e)
            total = items.size
        }
    }
}

/** Remembers the most recent grids by query, oldest dropped first. */
class BrowseCache {
    private val grids = LinkedHashMap<BrowseQuery, PagedItems>()

    fun get(query: BrowseQuery, fetch: suspend (startIndex: Int, limit: Int) -> ItemsPage): PagedItems {
        val grid = grids.remove(query) ?: PagedItems(fetch)
        grids[query] = grid
        if (grids.size > MAX_CACHED_GRIDS) grids.remove(grids.keys.first())
        return grid
    }

    fun markStale() = grids.values.forEach { it.stale = true }

    fun clear() = grids.clear()
}
