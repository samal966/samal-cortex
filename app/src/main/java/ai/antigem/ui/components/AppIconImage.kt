package ai.antigem.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import ai.antigem.R

/** SAMAL Cortex brand icon rendered everywhere inside the app. */
@Composable
fun AppIconImage(contentDescription: String?, modifier: Modifier = Modifier) {
    Box(modifier.clipToBounds()) {
        Image(
            painter = painterResource(id = R.drawable.samal_brand),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}
