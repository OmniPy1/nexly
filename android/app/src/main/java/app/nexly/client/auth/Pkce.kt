package app.nexly.client.auth

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

fun randomToken(size: Int = 32): String {
    val bytes = ByteArray(size)
    SecureRandom().nextBytes(bytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}

fun codeChallenge(verifier: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
    return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}

const val CLIENT_ID = "NGFueWVkWEZiUWFhSWp1SHBlYTU6MTpjaQ"
const val REDIRECT = "nexly://callback"
const val SCOPES = "tweet.read tweet.write users.read like.read like.write bookmark.read bookmark.write follows.read follows.write list.read list.write offline.access"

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
