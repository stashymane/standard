package dev.stashy.standard.ui.components.scroll

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Cross-axis placement of the bar within its track: left/center/right for a vertical scrollbar,
 * top/center/bottom for a horizontal one.
 */
public enum class ScrollbarAlignment {
    Start,
    Center,
    End,
}

/** Visual style of a scrollbar. */
@Stable
public data class ScrollbarStyle(
    /** Color of the bar when idle. */
    public val color: Color,
    /** Color of the bar while hovered or dragged. */
    public val activeColor: Color,
    /** Color of the gutter shown around the bar while hovered or dragged. */
    public val gutterColor: Color,
    /** Total width of the scrollbar; the gutter is the space left around the bar. */
    public val width: Dp,
    /** Thickness of the bar when idle. */
    public val thickness: Dp,
    /** Thickness of the bar while hovered or dragged. */
    public val activeThickness: Dp,
    /** Shape of the bar. */
    public val shape: Shape,
) {
    public companion object {
        public val Basic: ScrollbarStyle = ScrollbarStyle(
            color = ScrollbarDefaults.color,
            activeColor = ScrollbarDefaults.activeColor,
            gutterColor = ScrollbarDefaults.gutterColor,
            width = ScrollbarDefaults.width,
            thickness = ScrollbarDefaults.thickness,
            activeThickness = ScrollbarDefaults.activeThickness,
            shape = ScrollbarDefaults.shape,
        )

        @Composable
        public fun default(
            thumbColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            activeThumbColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            gutterColor: Color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
            width: Dp = ScrollbarDefaults.width,
            thickness: Dp = ScrollbarDefaults.thickness,
            activeThickness: Dp = ScrollbarDefaults.activeThickness,
            shape: Shape = RoundedCornerShape(50),
        ): ScrollbarStyle = ScrollbarStyle(
            color = thumbColor,
            activeColor = activeThumbColor,
            gutterColor = gutterColor,
            width = width,
            thickness = thickness,
            activeThickness = activeThickness,
            shape = shape,
        )
    }
}

/** Default values used by [ScrollbarStyle.Basic]. */
public object ScrollbarDefaults {
    public val color: Color = Color.White.copy(alpha = 0.25f)
    public val activeColor: Color = Color.White.copy(alpha = 0.5f)
    public val gutterColor: Color = Color.Black.copy(alpha = 0.1f)
    public val width: Dp = 8.dp
    public val thickness: Dp = 2.dp
    public val activeThickness: Dp = 4.dp
    public val shape: Shape = RoundedCornerShape(50)
}

/** Style applied to all scrollbars in the subtree unless overridden. */
public val LocalScrollbarStyle: ProvidableCompositionLocal<ScrollbarStyle> =
    compositionLocalOf { ScrollbarStyle.Basic }

@Preview
@Composable
private fun ScrollbarStylePreview() {
    val style = ScrollbarStyle.default(
        thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
        activeThumbColor = MaterialTheme.colorScheme.primary,
        gutterColor = MaterialTheme.colorScheme.primaryContainer,
        thickness = 10.dp,
        shape = RoundedCornerShape(4.dp),
    )

    CompositionLocalProvider(LocalScrollbarStyle provides style) {
        val listState = rememberLazyListState()

        Box(Modifier.fillMaxWidth().height(200.dp)) {
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                items(100) { Box(Modifier.fillMaxWidth().height(30.dp)) }
            }
            VerticalScrollbar(listState, Modifier.align(Alignment.CenterEnd))
        }
    }
}
