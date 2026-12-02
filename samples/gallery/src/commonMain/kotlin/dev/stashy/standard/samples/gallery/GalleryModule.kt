package dev.stashy.standard.samples.gallery

import dev.stashy.standard.samples.gallery.screens.inlineicon.InlineIconScreen
import dev.stashy.standard.samples.gallery.screens.relativetime.RelativeTimeStringScreen
import dev.stashy.standard.samples.gallery.screens.scrollbar.ScrollbarScreen
import dev.stashy.standard.samples.gallery.screens.scrollshadow.ScrollShadowScreen
import org.koin.core.qualifier.named
import org.koin.dsl.module

internal val galleryModule = module {
    factory<GalleryScreen>(named("inline-icon")) { InlineIconScreen() }
    factory<GalleryScreen>(named("relative-time")) { RelativeTimeStringScreen() }
    factory<GalleryScreen>(named("scrollbar")) { ScrollbarScreen() }
    factory<GalleryScreen>(named("scroll-shadow")) { ScrollShadowScreen() }
}
