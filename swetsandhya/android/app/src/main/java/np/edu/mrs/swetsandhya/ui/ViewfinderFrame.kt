package np.edu.mrs.swetsandhya.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** Wider than tall: generic names are long single words across a box face. */
private const val ASPECT_RATIO = 1.45f
private const val MAX_HEIGHT_FRACTION = 0.6f

/** The framing window centred in a preview of [size], [inset] from each side. */
fun viewfinderWindow(size: Size, inset: Float): Rect {
    val width = min(size.width - inset * 2, size.height * MAX_HEIGHT_FRACTION * ASPECT_RATIO)
    val height = width / ASPECT_RATIO
    return Rect(
        Offset((size.width - width) / 2, (size.height - height) / 2),
        Size(width, height),
    )
}

/**
 * Corner brackets that show where the name goes. Still while aiming, so nothing
 * competes with the label; while scanning they turn orange and breathe, which
 * says "working" without words.
 */
@Composable
fun ViewfinderFrame(isBusy: Boolean, modifier: Modifier = Modifier) {
    val color by animateColorAsState(
        if (isBusy) MaterialTheme.colorScheme.secondary else Color.White,
        label = "bracket colour",
    )
    val breath = if (isBusy) {
        rememberInfiniteTransition(label = "scanning").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(800, easing = FastOutSlowInEasing),
                RepeatMode.Reverse,
            ),
            label = "breath",
        ).value
    } else {
        0f
    }

    Canvas(modifier.fillMaxSize()) {
        val window = viewfinderWindow(size, 24.dp.toPx()).deflate(12.dp.toPx() * breath)
        val radius = 24.dp.toPx()
        // Leaves the brackets on the dimmed area, where white shows up even
        // around a white box.
        val gap = 7.dp.toPx()

        drawPath(
            Path.combine(
                PathOperation.Difference,
                Path().apply { addRect(Rect(Offset.Zero, size)) },
                Path().apply { addRoundRect(RoundRect(window.deflate(gap), CornerRadius(radius - gap))) },
            ),
            Color.Black.copy(alpha = 0.4f),
        )

        val leg = 18.dp.toPx()
        val brackets = Path()

        /** One corner: a leg, the arc around it, and the other leg. */
        fun corner(x: Float, y: Float, dx: Int, dy: Int) {
            brackets.moveTo(x, y + dy * (radius + leg))
            brackets.lineTo(x, y + dy * radius)
            brackets.quadraticTo(x, y, x + dx * radius, y)
            brackets.lineTo(x + dx * (radius + leg), y)
        }
        corner(window.left, window.top, 1, 1)
        corner(window.right, window.top, -1, 1)
        corner(window.left, window.bottom, 1, -1)
        corner(window.right, window.bottom, -1, -1)
        drawPath(brackets, color, style = Stroke(4.5.dp.toPx(), cap = StrokeCap.Round))
    }
}
