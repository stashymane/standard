package dev.stashy.navigation.resources

/**
 * Represents a failure to decode a resource from a URL location.
 */
public class ResourceDecodingException internal constructor(
    public val location: String,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
