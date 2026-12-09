package dev.stashy.navigation.resources

import io.ktor.http.Url
import io.ktor.http.fullPath
import io.ktor.resources.serialization.ResourcesFormat
import kotlinx.serialization.serializer

/**
 * Decodes this URL into a [@Resource][io.ktor.resources.Resource]-annotated subtype of [T].
 *
 * Only the path and query are used; the origin and fragment are ignored. The result is a failure
 * when no resource matches or when decoding fails.
 */
public inline fun <reified T : Any> Url.decodeResource(
    resourcesFormat: ResourcesFormat = defaultResourcesFormat,
): Result<T> = decodeFromResourcePath(
    location = fullPath,
    rootSerializer = serializer<T>(),
    resourcesFormat = resourcesFormat,
).mapCatching { resource -> resource as T }

/**
 * Creates a URL for a [@Resource][io.ktor.resources.Resource]-annotated [resource].
 *
 * The origin of [baseUrl] is retained while its path, query, and fragment are replaced.
 * When [baseUrl] is `null`, Ktor's default origin is used.
 */
public inline fun <reified T : Any> Url.Companion.fromResource(
    resource: T,
    baseUrl: Url? = null,
    resourcesFormat: ResourcesFormat = defaultResourcesFormat,
): Url = resource.toResourceUrl(
    rootSerializer = serializer<T>(),
    baseUrl = baseUrl,
    resourcesFormat = resourcesFormat,
)
