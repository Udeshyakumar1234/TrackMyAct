package com.example.habit.ui.modes

import android.app.Activity
import android.content.Intent
import android.nfc.*
import android.nfc.tech.Ndef
import android.provider.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.*
import com.example.habit.core.modes.NfcPayload
import com.example.habit.data.db.FocusMode
import java.util.concurrent.atomic.AtomicBoolean

private fun write(tag: Tag, uuid: String): String = try {
    val message = NdefMessage(NdefRecord.createUri(NfcPayload.uri(uuid)))
    val ndef = Ndef.get(tag)
    if (ndef == null) "Use an NDEF-formatted NTAG213 or NTAG215."
    else ndef.use {
        it.connect()
        when {
            !it.isWritable -> "This tag is read-only."
            it.maxSize < message.toByteArray().size -> "This tag is too small."
            else -> {
                it.writeNdefMessage(message)
                "Tag written. Remove it before closing."
            }
        }
    }
} catch (_: Exception) { "Write failed. Keep the tag still and try again." }

@Composable
internal fun TagWriter(activity: Activity, lifecycle: Lifecycle, mode: FocusMode, close: () -> Unit) {
    val adapter = remember { NfcAdapter.getDefaultAdapter(activity) }
    var status by remember { mutableStateOf<String?>(null) }
    var enabled by remember { mutableStateOf(adapter?.isEnabled == true) }
    var armed by remember { mutableStateOf(false) }
    DisposableEffect(armed) {
        val available = AtomicBoolean(false)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = adapter?.isEnabled == true
                if (enabled) {
                    available.set(armed)
                    adapter?.enableReaderMode(activity,{ tag ->
                        if (available.compareAndSet(true,false)) {
                            val message = write(tag,mode.uuid)
                            activity.runOnUiThread { status = message; armed = false }
                        }
                    },NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V,null)
                }
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                available.set(false)
                adapter?.disableReaderMode(activity)
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            available.set(false)
            lifecycle.removeObserver(observer)
            adapter?.disableReaderMode(activity)
        }
    }
    AlertDialog(onDismissRequest = close, title = { Text("Write • ${mode.name}") },
        text = { Text(when {
            adapter == null -> "NFC is unavailable. You can still start modes manually."
            !enabled -> "Turn on NFC to write a tag."
            armed -> "Hold the tag against the back of your phone."
            else -> status ?: "Writing replaces the tag’s contents. Use NTAG213 or NTAG215. Choose an on-metal tag for metal surfaces."
        }) },confirmButton = {
            if (adapter != null && !enabled) TextButton(onClick = { activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }) { Text("NFC settings") }
            else if (enabled && !armed) TextButton(onClick = { armed = true }) { Text("Write tag") }
        },dismissButton = { TextButton(onClick = close) { Text("Close") } })
}
