package np.edu.mrs.swetsandhya.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import np.edu.mrs.swetsandhya.R
import np.edu.mrs.swetsandhya.data.Medicine
import np.edu.mrs.swetsandhya.data.ScanResult
import np.edu.mrs.swetsandhya.data.spokenSentences

/** What was found, in a standard sheet that can be swiped away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultSheet(
    result: ScanResult,
    photo: ImageBitmap?,
    speaker: Speaker,
    onDismiss: () -> Unit,
) {
    // As tall as its content, so the button is never below the edge.
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        // Light enough to keep the live viewfinder visible above the sheet.
        scrimColor = Color.Black.copy(alpha = 0.12f),
    ) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                result.medicines.forEachIndexed { index, medicine ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MedicineDetails(medicine, isFirst = index == 0, photo) {
                        SpeechButton(speaker, result)
                    }
                }
            }
            PrimaryButton(
                text = "Scan another",
                icon = R.drawable.ic_scan,
                onClick = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } },
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
    }
}

/**
 * Only the first medicine gets the photo, the loud name and the [speechButton],
 * which covers them all.
 */
@Composable
private fun MedicineDetails(
    medicine: Medicine,
    isFirst: Boolean,
    photo: ImageBitmap?,
    speechButton: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The photo beside the name: is this the box in your hand?
            if (isFirst && photo != null) {
                Image(
                    bitmap = photo,
                    contentDescription = "Your photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.medium),
                )
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                MedicineName(
                    medicine.genericName,
                    style = if (isFirst) type.headlineLarge else type.titleLarge,
                )
                if (medicine.hasPurpose) {
                    Text(
                        medicine.purposeText,
                        style = type.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            // Its circle ends where the warning block ends.
            if (isFirst) speechButton()
        }

        if (medicine.hasWarning) {
            Surface(
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_warning), null, tint = colors.primary)
                        Text(medicine.warningTitle, style = type.titleMedium)
                    }
                    Text(medicine.warningText, style = type.bodyLarge, color = colors.onSurface)
                }
            }
        }

        if (!medicine.hasPurpose && !medicine.hasWarning) {
            Text("No label details", style = type.bodyLarge, color = colors.onSurfaceVariant)
        }
    }
}

/**
 * A name that shrinks just enough to keep its longest word whole. Compose's own
 * auto-sizing would break a word before shrinking it.
 */
@Composable
private fun MedicineName(name: String, style: TextStyle) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.semantics(mergeDescendants = true) { heading() }) {
        val longest = name.split(' ').maxOf { measurer.measure(it, style).size.width }
        // A little slack, because text does not scale in exact proportion.
        val scale = ((constraints.maxWidth - 2f) / longest.coerceAtLeast(1)).coerceIn(0.6f, 1f)
        Text(name, style = style.copy(fontSize = style.fontSize * scale))
    }
}

/** Shows whether the result is being read out, and changes it. */
@Composable
private fun SpeechButton(speaker: Speaker, result: ScanResult) {
    if (speaker.state == Speaker.State.UNAVAILABLE) return
    val isSpeaking = speaker.state == Speaker.State.SPEAKING
    FilledIconButton(
        onClick = {
            if (isSpeaking) speaker.stop() else speaker.speak(result.spokenSentences())
        },
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Icon(
            painterResource(if (isSpeaking) R.drawable.ic_volume_on else R.drawable.ic_volume_off),
            contentDescription = if (isSpeaking) "Stop reading aloud" else "Read aloud",
        )
    }
}
