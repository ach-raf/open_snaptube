package com.open.snaptube.ui.components

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/**
 * Shows [content] only once all [permissions] are granted; otherwise requests them and shows
 * [rationale] with a retry button. Anything that needs a permission at runtime (camera, GPS)
 * must be collected/bound INSIDE content — starting it outside crashes with SecurityException.
 */
@Composable
fun RequirePermissions(
    permissions: List<String>,
    rationale: String,
    retryLabel: String,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    fun allGranted() = permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    var granted by remember { mutableStateOf(allGranted()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = allGranted()
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(permissions.toTypedArray()) }

    if (granted) {
        content()
    } else {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(rationale, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            PrimaryButton(retryLabel, onClick = { launcher.launch(permissions.toTypedArray()) })
        }
    }
}
