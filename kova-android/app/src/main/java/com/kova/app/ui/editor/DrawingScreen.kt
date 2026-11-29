package com.kova.app.ui.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kova.app.data.NoteAttachments
import com.kova.app.ui.theme.KovaIndigo
import java.io.File

/**
 * Full-screen drawing overlay: finger-paint on a clean paper canvas, clear,
 * or save. Saving rasterizes the strokes to a PNG in app-private storage and
 * hands the file back to the editor, which attaches it to the note.
 */
@Composable
fun DrawingDialog(
    onSaved: (File?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var strokes by remember { mutableStateOf(listOf<List<Offset>>()) }
    var currentStroke by remember { mutableStateOf<List<Offset>?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val saveDrawing: () -> Unit = {
        if (canvasSize.width <= 0 || strokes.isEmpty()) {
            onSaved(null)
        } else {
            runCatching {
                val bitmap = Bitmap.createBitmap(
                    canvasSize.width,
                    canvasSize.height,
                    Bitmap.Config.ARGB_8888
                )
                val androidCanvas = AndroidCanvas(bitmap)
                androidCanvas.drawColor(android.graphics.Color.WHITE)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(0x1D, 0x1B, 0x20)
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeWidth = 6f
                }
                for (stroke in strokes) {
                    val path = android.graphics.Path()
                    path.moveTo(stroke.first().x, stroke.first().y)
                    for (point in stroke.drop(1)) {
                        path.lineTo(point.x, point.y)
                    }
                    androidCanvas.drawPath(path, paint)
                }
                val file = NoteAttachments.newFile(context, "png")
                file.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bitmap.recycle()
                onSaved(file)
            }.onFailure {
                onSaved(null)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close drawing"
                        )
                    }
                    Text(
                        text = "Drawing",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            strokes = emptyList()
                            currentStroke = null
                        },
                        enabled = strokes.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Clear drawing",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = saveDrawing,
                        enabled = strokes.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Save drawing",
                            tint = KovaIndigo
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentStroke = listOf(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke =
                                        (currentStroke ?: emptyList()) + change.position
                                },
                                onDragEnd = {
                                    val stroke = currentStroke
                                    if (stroke != null && stroke.size > 1) {
                                        strokes = strokes + listOf(stroke)
                                    }
                                    currentStroke = null
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (stroke in strokes + listOfNotNull(currentStroke)) {
                            if (stroke.size > 1) {
                                val path = Path().apply {
                                    moveTo(stroke.first().x, stroke.first().y)
                                    for (point in stroke.drop(1)) {
                                        lineTo(point.x, point.y)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0xFF1D1B20),
                                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.padding(bottom = 12.dp))
            }
        }
    }
}
