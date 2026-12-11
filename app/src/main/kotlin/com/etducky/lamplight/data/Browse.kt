package com.etducky.lamplight.data

import kotlinx.serialization.Serializable

private const val DECADE_YEARS = 10
private val LIBRARY_TYPES = listOf("Movie", "Series", "Video")
private val SEARCH_TYPES = LIBRARY_TYPES + "Episode"

@DoNotMutate
enum class SortOption(val label: String, val sortBy: String, val order: String) {
    NAME("A to Z", "SortName", "Ascending"),
    ADDED("Recently added", "DateCreated", "Descending"),
    RELEASED("Release date", "PremiereDate", "Descending"),
    RATING("Rating", "CommunityRating", "Descending"),
}

/** The state of the filter chips. The default value means "show everything, A to Z". */
@Serializable
data class ItemFilter(
    val types: Set<String> = emptySet(),
    val unwatched: Boolean = false,
    val favorites: Boolean = false,
    val genre: String? = null,
    val decade: Int? = null,
    val sort: SortOption = SortOption.NAME,
) {
    fun toggleType(type: String): ItemFilter = copy(types = if (type in types) types - type else types + type)
}

/** Everything that decides which items a grid shows. A null parent means the whole server. */
@DoNotMutate
data class BrowseQuery(
    val parentId: String?,
    val term: String = "",
    val filter: ItemFilter = ItemFilter(),
    val music: Boolean = false,
)

/** Translates the chips and search text into the query parameters of Emby's Items endpoint. */
fun browseParameters(query: BrowseQuery): Map<String, String> = buildMap {
    val filter = query.filter
    put("Recursive", "true")
    put("IncludeItemTypes", itemTypes(query).joinToString(","))
    put("SortBy", filter.sort.sortBy)
    put("SortOrder", filter.sort.order)
    query.parentId?.let { put("ParentId", it) }
    query.term.trim().takeIf { it.isNotEmpty() }?.let { put("SearchTerm", it) }
    statusFilters(filter).takeIf { it.isNotEmpty() }?.let { put("Filters", it.joinToString(",")) }
    filter.genre?.let { put("Genres", it) }
    filter.decade?.let { put("Years", (it until it + DECADE_YEARS).joinToString(",")) }
}

private fun itemTypes(query: BrowseQuery): Collection<String> = when {
    query.music -> listOf("MusicAlbum")
    query.filter.types.isNotEmpty() -> query.filter.types
    query.term.isBlank() -> LIBRARY_TYPES
    else -> SEARCH_TYPES
}

private fun statusFilters(filter: ItemFilter): List<String> = listOfNotNull(
    "IsUnplayed".takeIf { filter.unwatched },
    "IsFavorite".takeIf { filter.favorites },
)
