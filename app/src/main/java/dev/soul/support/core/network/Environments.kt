package dev.soul.support.core.network

enum class BackendEnvironment(
    val id: String,
    val label: String,
    val baseUrl: String,
    val host: String,
    val callbackUrl: String,
    val dashboardOrigin: String = "https://plus-admin.polyfrost.org",
) {
    PRODUCTION(
        id = "production",
        label = "Production",
        baseUrl = "https://plus.polyfrost.org/",
        host = "plus.polyfrost.org",
        callbackUrl = "https://plus.polyfrost.org/mobile/support/callback",
    ),
    STAGING(
        id = "staging",
        label = "Staging",
        baseUrl = "https://plus-staging.polyfrost.org/",
        host = "plus-staging.polyfrost.org",
        callbackUrl = "https://plus-staging.polyfrost.org/mobile/support/callback",
    );

    companion object {
        val ALLOWED_HOSTS: Set<String> = entries.map { it.host }.toSet()

        fun fromId(id: String?): BackendEnvironment =
            entries.firstOrNull { it.id == id } ?: PRODUCTION

        fun isApprovedHttpsHost(url: String): Boolean = runCatching {
            val uri = java.net.URI(url)
            uri.scheme.equals("https", ignoreCase = true) && uri.host?.lowercase() in ALLOWED_HOSTS
        }.getOrDefault(false)
    }
}
