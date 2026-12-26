package app.nexly.client.auth

import java.util.Base64
import app.nexly.client.BuildConfig
import java.security.MessageDigest
import java.security.SecureRandom

fun randomToken(size: Int = 32): String {
    val bytes = ByteArray(size)
    SecureRandom().nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

fun codeChallenge(verifier: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
}

val CLIENT_ID: String get() = BuildConfig.X_CLIENT_ID.trim()
val isConfigured: Boolean get() = BuildConfig.X_AUTHORIZED && CLIENT_ID.matches(Regex("[a-zA-Z0-9_-]{6,200}"))
const val REDIRECT = "nexly://callback"
const val SCOPES = "tweet.read tweet.write users.read like.write bookmark.read bookmark.write follows.read follows.write list.read block.write media offline.access"

internal fun validState(expected: String, returned: String?, started: Long, now: Long) =
    expected.isNotBlank() && expected == returned && now - started in 0L..600_000L

fun authorizeUrl(state: String, challenge: String): String {
    return "https://x.com/i/oauth2/authorize" +
        "?response_type=code" +
        "&client_id=$CLIENT_ID" +
        "&redirect_uri=${java.net.URLEncoder.encode(REDIRECT, "UTF-8")}" +
        "&scope=${java.net.URLEncoder.encode(SCOPES, "UTF-8")}" +
        "&state=$state" +
        "&code_challenge=$challenge" +
        "&code_challenge_method=S256"
}
