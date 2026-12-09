package dev.stashy.navigation.resources

import io.ktor.http.*
import io.ktor.resources.*
import io.ktor.resources.serialization.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.AbstractDecoder
import kotlinx.serialization.encoding.AbstractEncoder
import kotlinx.serialization.findPolymorphicSerializer
import kotlinx.serialization.internal.AbstractPolymorphicSerializer
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule

@PublishedApi
internal val defaultResourcesFormat: ResourcesFormat = ResourcesFormat()

@OptIn(ExperimentalSerializationApi::class)
private object SerialNameLookup : AbstractDecoder() {
    override val serializersModule: SerializersModule = EmptySerializersModule()
    override fun decodeElementIndex(descriptor: SerialDescriptor): Int = error("unused")
}

@OptIn(ExperimentalSerializationApi::class)
private object SerialNameLookupEncoder : AbstractEncoder() {
    override val serializersModule: SerializersModule = EmptySerializersModule()

    override fun encodeValue(value: Any) = Unit
}

/**
 * Builds a resource location (Ktor [fullPath]: encoded path and query)
 * for a [@Resource][Resource]-annotated serializable instance.
 */
@PublishedApi
internal fun <T : Any> T.toResourcePath(
    rootSerializer: KSerializer<T>,
    resourcesFormat: ResourcesFormat = defaultResourcesFormat,
): String {
    val serializer = resourcePathSerializer(rootSerializer, this)
    val builder = URLBuilder()
    href(resourcesFormat, serializer, this, builder)
    val full = builder.build().fullPath
    return normalizeResourceLocation(full.ifEmpty { "/" })
}

/**
 * Builds a URL for a [@Resource][Resource]-annotated serializable instance.
 *
 * The origin of [baseUrl] is retained while its path, query, and fragment are replaced.
 * When [baseUrl] is `null`, Ktor's default origin is used.
 */
@PublishedApi
internal fun <T : Any> T.toResourceUrl(
    rootSerializer: KSerializer<T>,
    baseUrl: Url?,
    resourcesFormat: ResourcesFormat = defaultResourcesFormat,
): Url {
    val location = toResourcePath(rootSerializer, resourcesFormat)
    val [path, query] = splitResourceLocation(location)
    val builder = if (baseUrl == null) URLBuilder() else URLBuilder(baseUrl)
    builder.encodedPath = path
    builder.encodedParameters = ParametersBuilder().apply {
        if (!query.isNullOrEmpty()) {
            appendAll(parseQueryString(query, decode = false))
        }
    }
    builder.encodedFragment = ""
    builder.trailingQuery = false
    return builder.build()
}

@OptIn(InternalSerializationApi::class)
private fun <T : Any> resourcePathSerializer(
    rootSerializer: KSerializer<T>,
    value: T,
): KSerializer<T> {
    val polymorphic = rootSerializer as? AbstractPolymorphicSerializer<T> ?: return rootSerializer
    val strategy = polymorphic.findPolymorphicSerializer(SerialNameLookupEncoder, value)
    check(strategy is KSerializer<T>) {
        "Resource route serializer must be a KSerializer, got ${strategy::class.simpleName}"
    }
    return strategy
}

/**
 * Resolves a resource location to a [@Resource][Resource]-annotated subtype of [T].
 */
@PublishedApi
internal inline fun <reified T : Any> fromResourcePath(
    location: String,
    rootSerializer: KSerializer<T>,
    resourcesFormat: ResourcesFormat = defaultResourcesFormat,
): T? =
    decodeFromResourcePath(location, rootSerializer, resourcesFormat).getOrNull() as? T

/**
 * Resolves a resource location to a [@Resource][Resource]-annotated subtype of the root serializer.
 *
 * Candidates are tried in declaration order. Path matches that fail to decode do not prevent
 * later candidates from matching.
 */
@PublishedApi
internal fun decodeFromResourcePath(
    location: String,
    rootSerializer: KSerializer<*>,
    resourcesFormat: ResourcesFormat,
    accept: (Any) -> Boolean = { true },
): Result<Any> {
    val [path, query] = splitResourceLocation(location)
    val normalizedPath = normalizeResourcePath(path)
    val queryParams = if (query.isNullOrEmpty()) Parameters.Empty else parseQueryString(query)

    var decodingFailure: Throwable? = null
    var matched = false

    for (child in resourceSerializers(rootSerializer)) {
        val pattern = resourcesFormat.encodeToPathPattern(child)
        val pathParams = matchResourcePath(pattern, normalizedPath) ?: continue

        val querySpecs = resourcesFormat.encodeToQueryParameters(child)
        if (querySpecs.any { (val name, val isOptional) -> !isOptional && queryParams.getAll(name).isNullOrEmpty() }) {
            continue
        }

        matched = true
        val merged = mergeResourceParameters(pathParams, queryParams)
        val decoded = runCatching {
            resourcesFormat.decodeFromParameters(child, merged)
        }
        decoded.exceptionOrNull()?.let { decodingFailure = it }
        val resource = decoded.getOrNull() ?: continue
        if (accept(resource)) return Result.success(resource)
    }

    val message = when {
        decodingFailure != null -> "Failed to decode a resource from location '$location'"
        matched -> "No acceptable resource matches location '$location'"
        else -> "No resource matches location '$location'"
    }
    return Result.failure(ResourceDecodingException(location, message, decodingFailure))
}

@OptIn(InternalSerializationApi::class, ExperimentalSerializationApi::class)
private fun resourceSerializers(serializer: KSerializer<*>): List<KSerializer<*>> {
    val descriptor = serializer.descriptor
    return when (descriptor.kind) {
        is PolymorphicKind.SEALED -> {
            val polymorphic = serializer as? AbstractPolymorphicSerializer<*> ?: return emptyList()
            val subtypes = descriptor.getElementDescriptor(1)
            buildList {
                for (index in 0 until subtypes.elementsCount) {
                    when (
                        val strategy = polymorphic.findPolymorphicSerializer(
                            SerialNameLookup,
                            subtypes.getElementName(index),
                        )
                    ) {
                        is KSerializer<*> -> addAll(resourceSerializers(strategy))
                    }
                }
            }
        }

        else -> if (descriptor.annotations.any { it is Resource }) listOf(serializer) else emptyList()
    }
}
