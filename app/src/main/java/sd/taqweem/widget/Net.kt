package sd.taqweem.widget

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object Net {
    private const val MAX_BYTES = 256 * 1024

    /** A small HTTPS GET with short timeouts. Throws on anything but 200 (or 203; 204 gives "") or more than [maxBytes]. */
    fun get(url: String, maxBytes: Int = MAX_BYTES, userAgent: String = "HijriWidget/${BuildConfig.VERSION_NAME} (Android)"): String {
        require(url.startsWith("https://")) { "https only" }
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 10_000
            c.instanceFollowRedirects = false
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("User-Agent", userAgent)
            // 203 is MET Norway's notice that a product is being retired; the data is still good.
            // 204 is the weather stations' "nothing found".
            if (c.responseCode == 204) return ""
            if (c.responseCode != 200 && c.responseCode != 203) throw IOException("HTTP ${c.responseCode}")
            c.inputStream.use { input ->
                val bytes = input.readNBytesCompat(maxBytes + 1)
                if (bytes.size > maxBytes) throw IOException("response too large")
                return String(bytes, Charsets.UTF_8)
            }
        } finally {
            c.disconnect()
        }
    }

    private fun java.io.InputStream.readNBytesCompat(n: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < n) {
            val r = read(buf, 0, minOf(buf.size, n - out.size()))
            if (r < 0) break
            out.write(buf, 0, r)
        }
        return out.toByteArray()
    }
}
