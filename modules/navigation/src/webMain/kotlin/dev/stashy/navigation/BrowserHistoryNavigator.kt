package dev.stashy.navigation

import androidx.navigation3.runtime.NavKey
import dev.stashy.navigation.resources.normalizeResourceLocation
import dev.stashy.navigation.state.NavigationState
import kotlinx.browser.window
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import org.w3c.dom.events.Event
import kotlin.time.Duration.Companion.milliseconds

/**
 * Web [Navigator] implementation that drives the browser History API.
 *
 * Navigation actions update the browser URL and state, and browser back/forward events update
 * [dev.stashy.navigation.state.NavigationState].
 */
internal class BrowserHistoryNavigator(
    override val state: NavigationState,
    private val backing: Navigator = DefaultNavigator(state),
    private val pathOf: (NavKey) -> String,
    private val parsePath: (String) -> NavKey,
) : Navigator by backing {
    private val pathHistory = mutableListOf<String>()
    private var historyIndex = 0
    private var popStateListener: ((Event) -> Unit)? = null

    private fun currentLocation(): String =
        normalizeResourceLocation(window.location.pathname + window.location.search)

    private fun urlPath(): String = pathOf(state.lastNonOverlayRoute())

    private fun resolveLocation(location: String): NavKey =
        parsePath(location).takeUnless { it is OverlayNavKey } ?: state.lastNonOverlayRoute()

    private fun historyStatePayload(): String =
        encodeEntryStateSnapshot(state.entryStates.snapshot())

    private fun replaceState(path: String) =
        writeHistoryReplaceState(historyStatePayload(), path)

    private fun pushState(path: String) =
        writeHistoryPushState(historyStatePayload(), path)

    private fun applyHistoryEntry(route: NavKey) {
        state.discardOverlays()

        if (route in state.backStacks.keys) {
            state.topLevelRoute = route
            val stack = state.backStacks.getValue(route)
            while (stack.size > 1) stack.removeLastOrNull()
        } else {
            backing.popTo(route) ?: backing.navigate(route)
        }
    }

    fun attach() {
        if (popStateListener != null) throw IllegalStateException("Navigator is already attached")
        val stateExisted = hydrateEntryStatesFromHistory(state.entryStates)

        val listener: (Event) -> Unit = ::handlePopState
        popStateListener = listener
        window.addEventListener("popstate", listener)

        val initial = resolveLocation(currentLocation())
        applyHistoryEntry(initial)
        val path = urlPath()
        val startPath = normalizeResourceLocation(pathOf(state.startRoute))

        pathHistory.clear()
        pathHistory.add(path)
        historyIndex = 0

        if (!stateExisted && normalizeResourceLocation(path) != startPath) {
            replaceState(pathOf(state.startRoute))
            pathHistory[historyIndex] = startPath
            pushHistory(path)
        } else {
            replaceState(path)
        }
    }

    fun detach() {
        popStateListener?.let { window.removeEventListener("popstate", it) }
        popStateListener = null
    }

    @OptIn(FlowPreview::class)
    suspend fun syncEntryStates() {
        state.entryStates.changes
            .debounce(HISTORY_DEBOUNCE_MS.milliseconds)
            .collect {
                val path = urlPath()
                if (normalizeResourceLocation(path) == currentLocation()) {
                    replaceState(path)
                    pathHistory[historyIndex] = path
                }
            }
    }

    private fun handlePopState(event: Event) {
        state.entryStates.restore(decodeEntryStateSnapshot(readPopStatePayload(event)))
        applyHistoryEntry(resolveLocation(currentLocation()))
        syncHistoryIndexToCurrentPath()
    }

    private fun syncHistoryIndexToCurrentPath() {
        val path = currentLocation()
        val index = pathHistory.lastIndexOf(path)
        historyIndex = if (index >= 0) index else pathHistory.lastIndex.coerceAtLeast(0)
    }

    private fun pushHistory(path: String) {
        while (pathHistory.lastIndex > historyIndex) {
            pathHistory.removeLastOrNull()
        }
        // Update the current history entry with the latest entry state before moving forward.
        // Otherwise a fast Enter after typing can leave the previous entry with stale/empty state.
        replaceState(pathHistory[historyIndex])
        historyIndex++
        pathHistory.add(path)
        pushState(path)
    }

    override fun navigate(route: NavKey) {
        if (route is OverlayNavKey) {
            backing.navigate(route)
            return
        }

        val previousTopLevel = state.topLevelRoute
        val previousDestination = state.lastNonOverlayRoute()

        backing.navigate(route)

        if (
            state.topLevelRoute != previousTopLevel ||
            state.lastNonOverlayRoute() != previousDestination
        ) {
            pushHistory(urlPath())
        }
    }

    override fun replace(route: NavKey) {
        val previousTopLevel = state.topLevelRoute
        val previousDestination = state.lastNonOverlayRoute()

        backing.replace(route)

        if (
            state.topLevelRoute != previousTopLevel ||
            state.lastNonOverlayRoute() != previousDestination
        ) {
            val path = urlPath()
            replaceState(path)
            pathHistory[historyIndex] = path
        }
    }

    override fun goBack() {
        if (!canGoBack()) return
        if (state.backStack.lastOrNull() is OverlayNavKey) {
            backing.goBack()
            return
        }
        val startPath = normalizeResourceLocation(pathOf(state.startRoute))
        if (historyIndex > 0 || currentLocation() != startPath) {
            window.history.go(-1)
        } else {
            backing.goBack()
            replaceState(urlPath())
        }
    }

    override fun popTo(route: NavKey): Unit? {
        if (route is OverlayNavKey) {
            val result = backing.popTo(route)
            if (result == null) {
                backing.navigate(route)
            }
            return result
        }

        val targetPath = pathOf(route)
        val index = pathHistory.lastIndexOf(targetPath)

        if (index in 0..<historyIndex) {
            window.history.go(index - historyIndex)
            return Unit
        }

        val result = backing.popTo(route)
        if (result == null) {
            backing.navigate(route)
        }
        pushHistory(urlPath())
        return result
    }

    companion object {
        private const val HISTORY_DEBOUNCE_MS: Long = 200L
    }
}
