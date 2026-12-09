package dev.stashy.navigation

import dev.stashy.navigation.resources.ResourceDecodingException
import dev.stashy.navigation.resources.decodeResource
import dev.stashy.navigation.resources.fromResource
import io.ktor.http.Url
import io.ktor.http.fullPath
import io.ktor.resources.Resource
import io.ktor.resources.serialization.ResourcesFormat
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Serializable
sealed interface UrlRoutes {
    @Resource("/")
    data object Home : UrlRoutes

    @Resource("/articles/{slug}")
    data class Article(val slug: String) : UrlRoutes

    @Resource("/search")
    data class Search(val query: String) : UrlRoutes

    @Resource("/files/{name}")
    data class Asset(val name: String, val mode: String) : UrlRoutes

    @Resource("/users/{id}")
    data class User(val id: Long) : UrlRoutes

    @Resource("/docs/{path...}")
    data class Docs(val path: List<String>) : UrlRoutes
}

class ResourceUrlsTest {
    @Test
    fun `resource round-trips through an absolute url`() {
        val url =
            Url.fromResource<UrlRoutes>(
                UrlRoutes.Article("kotlin"),
                baseUrl = Url("https://example.com"),
            )

        assertEquals("https://example.com/articles/kotlin", url.toString())
        assertEquals(UrlRoutes.Article("kotlin"), url.decodeResource<UrlRoutes>().getOrThrow())
    }

    @Test
    fun `base url path query and fragment are replaced`() {
        val url =
            Url.fromResource<UrlRoutes>(
                UrlRoutes.Home,
                baseUrl = Url("https://example.com:8443/base?old=1#section"),
            )

        assertEquals("https://example.com:8443/", url.toString())
        assertEquals("/", url.fullPath)
    }

    @Test
    fun `omitting the base url uses the default origin`() {
        assertEquals("/", Url.fromResource<UrlRoutes>(UrlRoutes.Home).fullPath)
    }

    @Test
    fun `decoding ignores the origin and fragment`() {
        val url = Url("https://example.com/articles/kotlin#section")

        assertEquals(UrlRoutes.Article("kotlin"), url.decodeResource<UrlRoutes>().getOrThrow())
    }

    @Test
    fun `host-only urls decode to the root resource`() {
        assertEquals(UrlRoutes.Home, Url("https://example.com").decodeResource<UrlRoutes>().getOrThrow())
    }

    @Test
    fun `trailing slashes are normalized`() {
        assertEquals(
            UrlRoutes.Article("kotlin"),
            Url("https://example.com/articles/kotlin/").decodeResource<UrlRoutes>().getOrThrow(),
        )
    }

    @Test
    fun `encoded path and query values round-trip`() {
        val route = UrlRoutes.Asset(name = "a/b c", mode = "read/write")
        val url = Url.fromResource<UrlRoutes>(route, baseUrl = Url("https://example.com"))

        assertEquals("/files/a%2Fb%20c?mode=read%2Fwrite", url.fullPath)
        assertFalse(url.fullPath.contains("%252F"))
        assertEquals(route, url.decodeResource<UrlRoutes>().getOrThrow())
    }

    @Test
    fun `tailcard segments round-trip`() {
        val route = UrlRoutes.Docs(listOf("guide", "intro"))
        val url = Url.fromResource<UrlRoutes>(route, baseUrl = Url("https://example.com"))

        assertEquals("/docs/guide/intro", url.fullPath)
        assertEquals(route, url.decodeResource<UrlRoutes>().getOrThrow())
    }

    @Test
    fun `unknown locations fail with a decoding exception`() {
        val error = Url("https://example.com/missing").decodeResource<UrlRoutes>().exceptionOrNull()

        assertIs<ResourceDecodingException>(error)
        assertEquals("/missing", error.location)
        assertTrue(error.message!!.contains("/missing"))
    }

    @Test
    fun `missing required query parameters fail`() {
        assertTrue(Url("https://example.com/search").decodeResource<UrlRoutes>().isFailure)
    }

    @Test
    fun `malformed parameters retain their cause`() {
        val result = Url("https://example.com/users/not-a-number").decodeResource<UrlRoutes>()
        val error = result.exceptionOrNull()

        assertIs<ResourceDecodingException>(error)
        assertNotNull(error.cause)
    }

    @Test
    fun `custom resources formats are forwarded`() {
        val format = ResourcesFormat()
        val url =
            Url.fromResource<UrlRoutes>(
                UrlRoutes.Article("kotlin"),
                baseUrl = Url("https://example.com"),
                resourcesFormat = format,
            )

        assertEquals(
            UrlRoutes.Article("kotlin"),
            url.decodeResource<UrlRoutes>(format).getOrThrow(),
        )
    }
}
