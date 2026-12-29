package id.deni.perisai.ui

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Thread-safe bounded LRU icon bitmap cache to avoid repeated decoding and memory bloat
private val iconCache = LruCache<String, ImageBitmap>(150)

fun clearAppIconCache(packageName: String? = null) {
    if (packageName == null) {
        iconCache.evictAll()
    } else {
        iconCache.remove(packageName)
    }
}

@Composable
fun AppIconImage(
    packageName: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val pixelSize = remember(size, density) {
        with(density) { size.roundToPx().coerceIn(72, 192) }
    }
    var bitmap by remember(packageName, pixelSize) {
        mutableStateOf(iconCache.get(packageName))
    }

    if (bitmap == null) {
        LaunchedEffect(packageName, pixelSize) {
            val loaded: ImageBitmap? = withContext(Dispatchers.IO) {
                try {
                    val cached = iconCache.get(packageName)
                    if (cached != null) {
                        cached
                    } else {
                        val pm = context.packageManager
                        val drawable = pm.getApplicationIcon(packageName)
                        val bmp = drawable.toBitmap(width = pixelSize, height = pixelSize).asImageBitmap()
                        iconCache.put(packageName, bmp)
                        bmp
                    }
                } catch (_: Exception) {
                    null
                }
            }
            bitmap = loaded
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFE2E8F0)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Android,
                contentDescription = null,
                tint = Color(0xFF64748B),
                modifier = Modifier.size(size * 0.6f)
            )
        }
    }
}
