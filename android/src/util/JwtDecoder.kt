package incident.android.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Base64

// java.util.Base64 and kotlinx.serialization instead of the Android classes, so it also works in JVM unit tests
class JwtDecoder {
    companion object {
        fun getRoleFromToken(token: String): String? {
            return try {
                val parts = token.split(".")
                if (parts.size != 3) return null

                val payload = String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
                Json.parseToJsonElement(payload).jsonObject["role"]?.jsonPrimitive?.content
            } catch (e: Exception) {
                null
            }
        }
    }
}
