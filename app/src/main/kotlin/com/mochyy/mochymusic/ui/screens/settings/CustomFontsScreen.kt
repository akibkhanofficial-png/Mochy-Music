package com.mochyy.mochymusic.ui.screens.settings

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.constants.CustomFontPathKey
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.ui.theme.FontMetadataParser
import com.mochyy.mochymusic.ui.theme.MaxCustomFontBytes
import com.mochyy.mochymusic.ui.theme.copyFontTo
import com.mochyy.mochymusic.ui.theme.hasSupportedFontHeader
import com.mochyy.mochymusic.ui.theme.isSupportedFontName
import com.mochyy.mochymusic.utils.rememberPreference
import java.io.BufferedInputStream
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CustomFontsScreen(navController: NavController) {
    val context = LocalContext.current
    val (fontPath, setFontPath) = rememberPreference(CustomFontPathKey, "")
    val scope = remember { CoroutineScope(Dispatchers.Main.immediate) }
    val currentFile = remember(fontPath) { fontPath.takeIf(String::isNotBlank)?.let(::File) }
    val metadata = remember(currentFile) { currentFile?.let(FontMetadataParser::parse) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val providerName = context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIndex >= 0) cursor.getString(nameIndex) else null
                        } else null
                    }
                    val displayName = providerName?.takeIf(String::isNotBlank)
                        ?: uri.lastPathSegment.orEmpty().substringAfterLast('/').substringAfterLast(':')
                    require(isSupportedFontName(displayName)) { "Choose a .ttf or .otf font file" }
                    val folder = File(context.filesDir, "custom-fonts").apply { mkdirs() }
                    val extension = displayName.substringAfterLast('.', "ttf").lowercase()
                    val destination = File(folder, "imported-font.$extension")
                    val temporary = File(folder, "imported-font.$extension.tmp")
                    val backup = File(folder, "imported-font.$extension.bak")
                    try {
                        context.contentResolver.openInputStream(uri)?.use { raw ->
                            BufferedInputStream(raw).use { input ->
                                input.mark(4)
                                require(hasSupportedFontHeader(input)) { "This file is not a supported font" }
                                input.reset()
                                temporary.outputStream().use { output ->
                                    input.copyFontTo(output, MaxCustomFontBytes)
                                }
                            }
                        } ?: error("Unable to read selected file")

                        if (backup.exists()) check(backup.delete()) { "Could not prepare font replacement" }
                        if (destination.exists()) {
                            check(destination.renameTo(backup)) { "Could not preserve the current font" }
                        }
                        if (!temporary.renameTo(destination)) {
                            if (backup.exists()) backup.renameTo(destination)
                            error("Could not save the font")
                        }
                        destination
                    } finally {
                        temporary.delete()
                        if (backup.exists()) {
                            if (!destination.exists()) backup.renameTo(destination) else backup.delete()
                        }
                    }
                }
            }
            result.onSuccess { file ->
                setFontPath(file.absolutePath)
                Toast.makeText(context, "Font imported and applied", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, it.message ?: "Font import failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    SubSettingsScaffold(
        title = "Custom fonts",
        backLabel = "Customisation",
        onBack = { navController.navigateUp() },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Import a TTF or OTF typeface and apply it across the app. The font is copied into private app storage.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = metadata?.familyName ?: if (fontPath.isBlank()) "Default font: Inter" else currentFile?.name ?: "Imported font",
                style = MaterialTheme.typography.headlineSmall,
            )
            if (metadata != null) {
                Text(
                    "Weight ${metadata.weight}${if (metadata.isItalic) " · Italic" else ""}${if (metadata.isVariable) " · Variable font" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = { picker.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream", "*/*")) }) {
                Text(if (fontPath.isBlank()) "Import font" else "Replace font")
            }
            OutlinedButton(
                onClick = {
                    currentFile?.delete()
                    setFontPath("")
                    Toast.makeText(context, "Default font restored", Toast.LENGTH_SHORT).show()
                },
                enabled = fontPath.isNotBlank(),
            ) {
                Text("Reset to default")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
