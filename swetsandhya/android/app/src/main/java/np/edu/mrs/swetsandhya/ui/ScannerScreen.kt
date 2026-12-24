package np.edu.mrs.swetsandhya.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.camera.core.TorchState
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import np.edu.mrs.swetsandhya.R
import np.edu.mrs.swetsandhya.data.Photo
import np.edu.mrs.swetsandhya.data.ServerAddress
import np.edu.mrs.swetsandhya.data.spokenSentences

private sealed interface CameraStatus {
    data object Starting : CameraStatus
    data object Ready : CameraStatus
    data class Unavailable(val problem: CameraProblem) : CameraStatus
}

/**
 * The single screen of the app: aim, capture, read. There is no home screen;
 * opening the app puts you in the viewfinder.
 */
@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel = viewModel {
        ScannerViewModel(ServerAddress(checkNotNull(this[APPLICATION_KEY])))
    },
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    val camera = remember { CameraSession(context.applicationContext) }
    val speaker = remember { Speaker(context.applicationContext) }

    val scan by viewModel.state.collectAsStateWithLifecycle()
    var status by remember { mutableStateOf<CameraStatus>(CameraStatus.Starting) }
    var hasPermission by remember { mutableStateOf(context.hasCameraPermission()) }
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    var isEditingServer by rememberSaveable { mutableStateOf(false) }

    val permissionRequest = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        hasPermission = granted
        if (!granted) status = CameraStatus.Unavailable(CameraProblem.PERMISSION)
    }
    val photoPicker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) viewModel.scan { context.applicationContext.readBytes(uri) }
    }
    val pickPhoto = { photoPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            if (hasAsked) {
                status = CameraStatus.Unavailable(CameraProblem.PERMISSION)
            } else {
                hasAsked = true
                permissionRequest.launch(Manifest.permission.CAMERA)
            }
        }
    }
    // Picks up a permission granted in Settings while the app was away.
    LifecycleResumeEffect(Unit) {
        hasPermission = context.hasCameraPermission()
        onPauseOrDispose { }
    }
    LaunchedEffect(hasPermission, lifecycleOwner) {
        if (hasPermission) {
            status = camera.start(lifecycleOwner)?.let(CameraStatus::Unavailable)
                ?: CameraStatus.Ready
        }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it, duration = SnackbarDuration.Short) }
    }

    val done = scan as? ScanState.Done
    LaunchedEffect(done) {
        if (done != null && viewModel.isNew(done)) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            speaker.speak(done.result.spokenSentences())
        }
    }
    LifecycleStartEffect(speaker) {
        onStopOrDispose { speaker.stop() }
    }
    DisposableEffect(speaker) {
        onDispose { speaker.close() }
    }

    val torch by camera.controller.torchState.observed()
    val isBusy = scan == ScanState.Scanning
    val problem = (status as? CameraStatus.Unavailable)?.problem
    val photo by rememberPreview(done?.photo)

    // Not the keyboard, which only the address sheet has to make room for.
    val screenInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    Column(
        modifier = Modifier.fillMaxSize().background(Dusk).windowInsetsPadding(screenInsets),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Wordmark(Modifier.weight(1f))
            ServerButton(onClick = { isEditingServer = true })
        }

        // Edge to edge with square corners, like the system camera.
        val backdrop =
            if (problem == null) Color.Black else MaterialTheme.colorScheme.secondaryContainer
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().background(backdrop)) {
            if (status == CameraStatus.Ready) {
                AndroidView(
                    factory = { PreviewView(it).apply { controller = camera.controller } },
                    onRelease = { it.controller = null },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (problem == null) {
                ViewfinderFrame(isBusy)
            } else {
                NoCamera(problem, onOpenSettings = context::openAppSettings)
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }

        val barPadding = Modifier.padding(bottom = 20.dp)
        if (problem == null || isBusy) {
            CaptureBar(
                onCapture = { viewModel.scan(camera::takePhoto) },
                onPickPhoto = pickPhoto,
                onToggleTorch = { camera.controller.enableTorch(torch != TorchState.ON) },
                canCapture = status == CameraStatus.Ready,
                isBusy = isBusy,
                isTorchOn = torch == TorchState.ON,
                hasTorch = status == CameraStatus.Ready &&
                    camera.controller.cameraInfo?.hasFlashUnit() == true,
                modifier = barPadding,
            )
        } else {
            PickPhotoBar(pickPhoto, barPadding)
        }
    }

    if (isEditingServer) {
        ServerSheet(
            typed = viewModel.address,
            onSave = viewModel::saveAddress,
            onClose = { isEditingServer = false },
        )
    }

    if (done != null) {
        ResultSheet(
            result = done.result,
            photo = photo,
            speaker = speaker,
            onDismiss = {
                speaker.stop()
                viewModel.scanAgain()
            },
        )
    }
}

/** White, then twilight: the two halves of the name. */
@Composable
private fun Wordmark(modifier: Modifier = Modifier) {
    val dusk = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.ic_mark), contentDescription = null)
        Text(
            buildAnnotatedString {
                append("Swet")
                withStyle(SpanStyle(color = dusk)) { append("Sandhya") }
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ServerButton(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        // 48 dp to touch, but only as tall as the mark in the layout, so the
        // header does not grow.
        modifier = Modifier.height(28.dp).requiredSize(48.dp),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Icon(painterResource(R.drawable.ic_menu), "Update address")
    }
}

@Composable
private fun NoCamera(problem: CameraProblem, onOpenSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(112.dp).background(Color.White, CircleShape), Alignment.Center) {
            Icon(
                painterResource(R.drawable.ic_camera_off),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = colors.secondary,
            )
        }
        Text(
            problem.title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
        )
        if (problem == CameraProblem.PERMISSION) {
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surface,
                    contentColor = colors.primary,
                ),
            ) { Text("Open settings") }
        }
    }
}

/** Decodes [photo] for display, off the main thread. */
@Composable
private fun rememberPreview(photo: Photo?) = produceState<ImageBitmap?>(null, photo) {
    value = photo?.let { withContext(Dispatchers.Default) { it.preview()?.asImageBitmap() } }
}

private fun Context.openAppSettings() = startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()),
)

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

private fun Context.readBytes(uri: Uri): ByteArray = try {
    contentResolver.openInputStream(uri)?.use { it.readBytes() }
} catch (error: SecurityException) {
    throw IOException(error)
} ?: throw IOException("No content at $uri")

/** The current value of a [LiveData], observed while composed. */
@Composable
private fun <T> LiveData<T>.observed() = remember(this) { mutableStateOf(value) }.also { state ->
    val owner = LocalLifecycleOwner.current
    DisposableEffect(this, owner) {
        val observer = Observer<T> { state.value = it }
        observe(owner, observer)
        onDispose { removeObserver(observer) }
    }
}
