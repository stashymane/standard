package dev.stashy.standard.samples.gallery.screens.scrollshadow.sections

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.stashy.standard.samples.gallery.components.SampleItem
import dev.stashy.standard.samples.gallery.components.Section
import dev.stashy.standard.samples.gallery.theme.GalleryTheme
import dev.stashy.standard.ui.components.scroll.VerticalScrollbar
import dev.stashy.standard.ui.components.scroll.rememberScrollbarState
import dev.stashy.standard.ui.modifiers.ScrollShadowDefaults
import dev.stashy.standard.ui.modifiers.verticalScrollShadow

@Composable
internal fun LazyListScrollShadowSection(
    name: String = "default",
    color: Color = ScrollShadowDefaults.color
) {
    Section("LazyListState ($name)") {
        val state = rememberLazyListState()
        val scrollbarState = rememberScrollbarState(state)

        Box(Modifier.fillMaxWidth().height(200.dp)) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .verticalScrollShadow(scrollbarState, color = color)
                    .padding(horizontal = 12.dp)
                    .padding(end = 12.dp),
                state = state,
            ) {
                items(20) { index -> SampleItem(index) }
            }
            VerticalScrollbar(scrollbarState, Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Preview
@Composable
private fun LazyListScrollShadowSectionPreview() {
    GalleryTheme {
        Column(Modifier.padding(16.dp)) {
            LazyListScrollShadowSection("black")
            LazyListScrollShadowSection("background", MaterialTheme.colorScheme.surfaceContainerLow)
        }
    }
}
