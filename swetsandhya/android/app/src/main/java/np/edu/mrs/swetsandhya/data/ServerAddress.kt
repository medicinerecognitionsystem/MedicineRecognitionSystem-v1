package np.edu.mrs.swetsandhya.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import np.edu.mrs.swetsandhya.BuildConfig

/** The address of the backend, as typed in the app. Remembered after it closes. */
class ServerAddress(private val preferences: SharedPreferences) {

    constructor(context: Context) :
        this(context.getSharedPreferences("server", Context.MODE_PRIVATE))

    /** What was typed last time, without spaces around it, or empty. */
    val typed: String
        get() = preferences.getString(KEY, null).orEmpty()

    /** Root of the backend, without a trailing slash. */
    val baseUrl: String
        get() = parse(typed) ?: BuildConfig.MRS_BASE_URL

    /**
     * Keeps [text], trimmed, and returns true, or returns false if it is not an address.
     * An empty text goes back to the built-in address.
     */
    fun save(text: String): Boolean {
        val address = text.trim()
        if (address.isNotEmpty() && parse(address) == null) return false
        preferences.edit { putString(KEY, address) }
        return true
    }

    companion object {
        private const val KEY = "address"
        private val Address =
            Regex("(?:([A-Za-z]+)://)?([A-Za-z0-9.-]+)(?::([0-9]+))?/*")

        /** The base URL for a typed address, or null if it is not one. */
        fun parse(text: String): String? {
            val match = Address.matchEntire(text.trim()) ?: return null
            val (typedScheme, host, typedPort) = match.destructured

            val scheme = typedScheme.lowercase().ifEmpty { "http" }
            if (scheme != "http" && scheme != "https") return null
            if (!isHost(host)) return null
            if (typedPort.isEmpty()) {
                return if (scheme == "http") "http://$host:8000" else "https://$host"
            }
            val port = typedPort.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            return "$scheme://$host:$port"
        }

        private fun isHost(host: String): Boolean {
            if (host.all { it in '0'..'9' || it == '.' }) {
                val parts = host.split('.')
                return parts.size == 4 && parts.all { (it.toIntOrNull() ?: -1) in 0..255 }
            }
            return host.equals("localhost", ignoreCase = true) || '.' in host
        }
    }
}
