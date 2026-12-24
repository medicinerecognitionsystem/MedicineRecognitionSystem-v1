package np.edu.mrs.swetsandhya.data

import np.edu.mrs.swetsandhya.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerAddressTest {
    @Test
    fun `accepted addresses become a base URL`() {
        val accepted = mapOf(
            "192.168.1.5" to "http://192.168.1.5:8000",
            " 192.168.1.5:8001/ " to "http://192.168.1.5:8001",
            "HTTP://192.168.1.5" to "http://192.168.1.5:8000",
            "localhost" to "http://localhost:8000",
            "laptop.local:8002" to "http://laptop.local:8002",
            "https://example.com" to "https://example.com",
        )
        for ((typed, used) in accepted) assertEquals(typed, used, ServerAddress.parse(typed))
    }

    @Test
    fun `anything else is refused`() {
        val refused = listOf(
            "192.168.1",
            "192.168.1.300",
            "192.168.1.5:0",
            "192.168.1.5:70000",
            "laptop",
            "192.168.1.5/api",
            "192.168 .1.5",
            "ftp://192.168.1.5",
            // Not in the table, but named in the rules above it.
            "192.168.1.5?a=b",
            "me@192.168.1.5",
            "my_laptop.local",
            "",
        )
        for (typed in refused) assertNull(typed, ServerAddress.parse(typed))
    }

    @Test
    fun `a saved address is remembered, and an empty one goes back to the built-in`() {
        val preferences = inMemoryPreferences()
        assertEquals(BuildConfig.MRS_BASE_URL, ServerAddress(preferences).baseUrl)

        assertTrue(ServerAddress(preferences).save(" 192.168.1.5 "))
        assertEquals("192.168.1.5", ServerAddress(preferences).typed)
        assertEquals("http://192.168.1.5:8000", ServerAddress(preferences).baseUrl)

        assertFalse(ServerAddress(preferences).save("laptop"))
        assertEquals("192.168.1.5", ServerAddress(preferences).typed)

        assertTrue(ServerAddress(preferences).save(" "))
        assertEquals("", ServerAddress(preferences).typed)
        assertEquals(BuildConfig.MRS_BASE_URL, ServerAddress(preferences).baseUrl)
    }
}
