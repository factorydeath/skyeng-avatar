package ru.skypro.avatar.student.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.statement.request
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import ru.skypro.avatar.student.BuildConfig
import ru.skypro.avatar.student.core.session.SessionLease
import ru.skypro.avatar.student.core.session.SessionLeaseKey
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.util.AttributeKey

/** Повтор запроса без Authorization: платформа иногда отвечает 400 на Bearer при активных cookie. */
val SkipBearerKey = AttributeKey<Boolean>("SkipBearer")

internal val AccountUnauthorized = createClientPlugin("AccountUnauthorized", ::AccountUnauthorizedConfig) {
    val lease = pluginConfig.lease
    onResponse { response ->
        if (response.status.value == 401 && response.request.url.host.let {
                it == "skyeng.ru" || it.endsWith(".skyeng.ru")
            }) lease?.unauthorized()
    }
}

internal class AccountUnauthorizedConfig {
    var lease: SessionLease? = null
}

internal class TokenBearerConfig {
    var cookiesStorage: CookiesStorage? = null
}

/** Платформа кладёт в token_global и служебные значения вроде "fake" — их нельзя подставлять в Bearer. */
internal fun isJwtLike(token: String): Boolean =
    token.count { it == '.' } == 2 && token.split('.').all { it.isNotBlank() }

internal val SkyengTokenBearer = createClientPlugin("SkyengTokenBearer", ::TokenBearerConfig) {
    val storage = pluginConfig.cookiesStorage
    onRequest { request, _ ->
        val host = request.url.host.lowercase()
        val builtUrl = if (storage != null && (host == "edu-avatar.skyeng.ru" || host == "id.skyeng.ru")) {
            request.url.build()
        } else {
            null
        }
        val needsBearer = builtUrl != null && (host == "edu-avatar.skyeng.ru" ||
            (host == "id.skyeng.ru" && builtUrl.encodedPath.startsWith("/user-api/")))
        if (needsBearer && storage != null &&
            request.attributes.getOrNull(SkipBearerKey) != true &&
            !request.headers.contains(HttpHeaders.Authorization)
        ) {
            val token = storage.get(builtUrl!!).firstOrNull { it.name == "token_global" }?.value
            if (!token.isNullOrBlank() && isJwtLike(token)) {
                request.headers.append(HttpHeaders.Authorization, "Bearer $token")
            }
        }
    }
}

fun createHttpClient(cookiesStorage: CookiesStorage? = null, lease: SessionLease? = null): HttpClient = HttpClient(OkHttp) {
    install(AccountUnauthorized) { this.lease = lease }
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true })
    }
    install(HttpCookies) {
        if (cookiesStorage != null) storage = cookiesStorage
    }
    if (cookiesStorage != null) {
        install(SkyengTokenBearer) { this.cookiesStorage = cookiesStorage }
    }
    install(DefaultRequest) {
        accept(ContentType.Application.Json)
        header("Referer", "https://avatar.skyeng.ru/")
        header("Origin", "https://avatar.skyeng.ru")
        header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36")
    }
    install(HttpTimeout) { requestTimeoutMillis = 30_000 }
    if (BuildConfig.DEBUG) install(Logging) { level = LogLevel.INFO }
    install(WebSockets)
}.also { client -> if (lease != null) client.attributes.put(SessionLeaseKey, lease) }
