package np.edu.mrs.swetsandhya.ui

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import np.edu.mrs.swetsandhya.data.Medicine
import np.edu.mrs.swetsandhya.data.Photo
import np.edu.mrs.swetsandhya.data.ScanException
import np.edu.mrs.swetsandhya.data.ScanResult
import np.edu.mrs.swetsandhya.data.ServerAddress
import np.edu.mrs.swetsandhya.data.inMemoryPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScannerViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    private val result = ScanResult(listOf(Medicine("Ibuprofen", "Pain", "Ulcers")))

    @Before
    fun setMain() = Dispatchers.setMain(dispatcher)

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun viewModel(identify: (Photo) -> ScanResult) = ScannerViewModel(
        ServerAddress(inMemoryPreferences()),
        identify = { _, photo -> identify(photo) },
        io = dispatcher,
    )

    @Test
    fun `a scan shows its result, and scan again clears it`() = runTest(dispatcher) {
        val viewModel = viewModel { result }

        viewModel.scan { jpeg }
        assertEquals(ScanState.Scanning, viewModel.state.value)
        advanceUntilIdle()
        val done = viewModel.state.value as ScanState.Done
        assertEquals(result, done.result)
        assertSame(jpeg, done.photo.bytes)

        viewModel.scanAgain()
        assertEquals(ScanState.Idle, viewModel.state.value)
    }

    @Test
    fun `a second scan is ignored while one is running`() = runTest(dispatcher) {
        var uploads = 0
        val viewModel = viewModel { uploads++; result }

        viewModel.scan { jpeg }
        viewModel.scan { jpeg }
        advanceUntilIdle()

        assertEquals(1, uploads)
    }

    @Test
    fun `failures return to idle with a message`() = runTest(dispatcher) {
        val viewModel = viewModel { throw ScanException("No luck") }

        viewModel.scan { jpeg }
        advanceUntilIdle()
        assertEquals("No luck", viewModel.messages.first())

        viewModel.scan { throw IOException() }
        advanceUntilIdle()
        assertEquals(
            "Couldn't open that photo",
            viewModel.messages.first(),
        )

        viewModel.scan { throw PhotoCaptureException(IOException()) }
        advanceUntilIdle()
        assertEquals("Couldn't take the photo", viewModel.messages.first())
        assertEquals(ScanState.Idle, viewModel.state.value)
    }

    @Test
    fun `a new address is used from the next scan`() = runTest(dispatcher) {
        val used = mutableListOf<String>()
        val viewModel = ScannerViewModel(
            ServerAddress(inMemoryPreferences()),
            identify = { baseUrl, _ -> used += baseUrl; result },
            isReachable = { true },
            io = dispatcher,
        )
        viewModel.saveAddress("192.168.1.5")

        // Saved while the scan is still reading its photo.
        viewModel.scan { viewModel.saveAddress("192.168.1.6:8001"); jpeg }
        advanceUntilIdle()
        viewModel.scanAgain()
        viewModel.scan { jpeg }
        advanceUntilIdle()

        assertEquals(listOf("http://192.168.1.5:8000", "http://192.168.1.6:8001"), used)
    }

    @Test
    fun `saving an address checks it, and a bad one is refused`() = runTest(dispatcher) {
        val checked = mutableListOf<String>()
        val viewModel = ScannerViewModel(
            ServerAddress(inMemoryPreferences()),
            isReachable = { checked += it; it == "http://192.168.1.5:8000" },
            io = dispatcher,
        )

        assertTrue(viewModel.saveAddress("192.168.1.5"))
        assertEquals("Connected to the server", viewModel.messages.first())

        assertFalse(viewModel.saveAddress("laptop"))
        assertEquals("192.168.1.5", viewModel.address)

        assertTrue(viewModel.saveAddress("192.168.1.6"))
        assertEquals(
            "Can't reach the server. Check the address and Wi-Fi",
            viewModel.messages.first(),
        )
        assertEquals(listOf("http://192.168.1.5:8000", "http://192.168.1.6:8000"), checked)
    }
}
