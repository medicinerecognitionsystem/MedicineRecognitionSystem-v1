package np.edu.mrs.swetsandhya.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import np.edu.mrs.swetsandhya.BuildConfig
import np.edu.mrs.swetsandhya.data.MedicineApi
import np.edu.mrs.swetsandhya.data.Photo
import np.edu.mrs.swetsandhya.data.ScanException
import np.edu.mrs.swetsandhya.data.ScanResult

sealed interface ScanState {
    data object Idle : ScanState

    data object Scanning : ScanState

    data class Done(val result: ScanResult, val photo: Photo) : ScanState
}

/**
 * The scan itself: photo in, medicines or a message out. Whether the camera is
 * usable is separate and lives in the screen, so a failed gallery scan returns
 * to whatever the camera was already showing.
 */
class ScannerViewModel(
    private val identify: (Photo) -> ScanResult = MedicineApi(BuildConfig.MRS_BASE_URL)::identify,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Scans the bytes [read] provides. Ignored while another scan is running. */
    fun scan(read: suspend () -> ByteArray) {
        if (_state.value == ScanState.Scanning) return
        _state.value = ScanState.Scanning

        viewModelScope.launch {
            _state.value = try {
                val photo = withContext(io) { Photo.from(read()) }
                ScanState.Done(withContext(io) { identify(photo) }, photo)
            } catch (error: ScanException) {
                _messages.send(error.message)
                ScanState.Idle
            } catch (_: PhotoCaptureException) {
                _messages.send("Couldn't take the photo")
                ScanState.Idle
            } catch (_: IOException) {
                _messages.send("Couldn't open that photo")
                ScanState.Idle
            }
        }
    }

    private var lastShown: ScanState? = null

    /** Whether this result is being shown for the first time, not after a rotation. */
    fun isNew(shown: ScanState.Done): Boolean =
        (shown !== lastShown).also { lastShown = shown }

    fun scanAgain() {
        if (_state.value is ScanState.Done) _state.value = ScanState.Idle
    }
}

/** The camera failed to deliver a photo. */
class PhotoCaptureException(cause: Throwable) : Exception(cause)
