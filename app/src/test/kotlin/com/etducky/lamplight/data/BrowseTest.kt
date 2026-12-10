package com.etducky.lamplight.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BrowseTest {
    @Test
    fun `a plain library lists movies and shows by name`() {
        val params = browseParameters(BrowseQuery(parentId = "lib"))
        assertEquals("Movie,Series,Video", params["IncludeItemTypes"])
        assertEquals("lib", params["ParentId"])
        assertEquals("SortName", params["SortBy"])
        assertFalse("Filters" in params)
        assertFalse("SearchTerm" in params)
    }

    @Test
    fun `search adds episodes unless type chips are set`() {
        assertEquals("Movie,Series,Video,Episode", browseParameters(BrowseQuery(null, "alien"))["IncludeItemTypes"])
        val movies = ItemFilter().toggleType("Movie")
        assertEquals("Movie", browseParameters(BrowseQuery(null, "alien", movies))["IncludeItemTypes"])
    }

    @Test
    fun `chips become query parameters`() {
        val filter = ItemFilter(unwatched = true, favorites = true, genre = "Sci-Fi", decade = 1990, sort = SortOption.RATING)
        val params = browseParameters(BrowseQuery("lib", " alien ", filter))
        assertEquals("IsUnplayed,IsFavorite", params["Filters"])
        assertEquals("Sci-Fi", params["Genres"])
        assertEquals("1990,1991,1992,1993,1994,1995,1996,1997,1998,1999", params["Years"])
        assertEquals("CommunityRating", params["SortBy"])
        assertEquals("Descending", params["SortOrder"])
        assertEquals("alien", params["SearchTerm"])
    }

    @Test
    fun `music libraries list albums`() {
        assertEquals("MusicAlbum", browseParameters(BrowseQuery("lib", music = true))["IncludeItemTypes"])
    }

    @Test
    fun `toggling a type twice clears it`() {
        assertEquals(ItemFilter(), ItemFilter().toggleType("Movie").toggleType("Movie"))
    }
}
