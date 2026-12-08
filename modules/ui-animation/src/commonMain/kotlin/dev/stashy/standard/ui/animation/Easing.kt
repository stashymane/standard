package dev.stashy.standard.ui.animation

import androidx.compose.animation.core.Easing

public val SmoothstepEasing: Easing = Easing { t -> t * t * (3f - 2f * t) }

public val SmootherstepEasing: Easing = Easing { t -> t * t * t * (t * (6f * t - 15f) + 10f) }

