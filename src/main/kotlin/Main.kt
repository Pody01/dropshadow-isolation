import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.singleWindowApplication
import androidx.compose.material.Text

private val ShadowSpec = Shadow(
    radius = 16.dp,
    spread = (-4).dp,
    offset = DpOffset(x = 0.dp, y = 6.dp),
    color = Color.Black,
    alpha = 0.35f,
)

@Composable
private fun ShadowedBox(
    label: String,
    shape: RoundedCornerShape,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontWeight = FontWeight.SemiBold)
        Box(modifier = Modifier.padding(top = 16.dp, bottom = 16.dp)) {
            Box(
                modifier = Modifier
                    .size(width = 260.dp, height = 90.dp)
                    .dropShadow(shape = shape, shadow = ShadowSpec)
                    .background(color = Color.White, shape = shape),
            )
        }
    }
}

@Composable
fun App() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF1F3FF)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShadowedBox(
                label = "OK: uniform RoundedCornerShape(16dp) -> Outline.Rounded -> round-rect renderer",
                shape = RoundedCornerShape(16.dp),
            )
            ShadowedBox(
                label = "BUG: non-uniform corners -> Outline.Generic -> path renderer",
                shape = RoundedCornerShape(
                    topStart = 0.dp,
                    topEnd = 0.dp,
                    bottomStart = 16.dp,
                    bottomEnd = 16.dp,
                ),
            )
        }
    }
}

fun main() = singleWindowApplication(title = "dropShadow bug repro") {
    App()
}
