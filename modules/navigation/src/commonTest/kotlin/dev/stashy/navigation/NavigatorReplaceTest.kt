package dev.stashy.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NavigatorReplaceTest {
    @Test
    fun `replace swaps the current destination`() {
        val nav = testNavigator()
        nav.navigate(HomeDetail)

        nav.replace(SearchResult)

        assertEquals(Home, nav.state.topLevelRoute)
        assertEquals(listOf(Home, SearchResult), nav.state.currentStack)
        assertEquals(listOf(Home, SearchResult), nav.state.backStack.toList())
    }

    @Test
    fun `replace preserves the stack depth`() {
        val nav = testNavigator()
        nav.navigate(HomeDetail)

        nav.replace(SearchResult)

        assertTrue(nav.canGoBack())
        nav.goBack()
        assertEquals(listOf(Home), nav.state.currentStack)
    }

    @Test
    fun `replace dismisses overlays`() {
        val nav = testNavigator()
        nav.navigate(HomeDetail)
        nav.navigate(Share(1))

        nav.replace(SearchResult)

        assertEquals(listOf(Home, SearchResult), nav.state.currentStack)
    }

    @Test
    fun `replace can install an overlay`() {
        val nav = testNavigator()
        nav.navigate(HomeDetail)

        nav.replace(Share(1))

        assertEquals(listOf(Home, Share(1)), nav.state.currentStack)
    }

    @Test
    fun `replace swaps the current overlay`() {
        val nav = testNavigator()
        nav.navigate(HomeDetail)
        nav.navigate(Share(1))

        nav.replace(Share(2))

        assertEquals(listOf(Home, HomeDetail, Share(2)), nav.state.currentStack)
    }

    @Test
    fun `replace only affects the current top-level stack`() {
        val nav = testNavigator()
        nav.navigate(HomeDetail)
        nav.navigate(Search)
        nav.navigate(SearchResult)
        nav.navigate(Home)

        nav.replace(Profile)

        assertEquals(listOf(Home, Profile), nav.state.currentStack)
        assertEquals(listOf(Search, SearchResult), nav.state.backStacks.getValue(Search).toList())
    }
}
