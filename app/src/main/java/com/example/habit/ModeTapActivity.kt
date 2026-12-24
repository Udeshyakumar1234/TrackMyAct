package com.example.habit

import android.content.Intent
import android.nfc.NfcAdapter
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.habit.core.modes.*
import com.example.habit.data.modes.ModeRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ModeTapActivity : ComponentActivity() {
    @Inject lateinit var repository: ModeRepository
    private var pending = 0
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state == null) handle(intent) else finish()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }
    private fun handle(input: Intent) {
        val id = NfcPayload.parse(input.dataString.takeIf { input.action == NfcAdapter.ACTION_NDEF_DISCOVERED })
        if (id != null && !gate.accept(id,SystemClock.elapsedRealtime())) {
            if (pending == 0) finish()
            return
        }
        pending++
        lifecycleScope.launch {
            val result = if (id == null) "Invalid focus tag" else repository.onTagTapped(id)
            Toast.makeText(this@ModeTapActivity,result,Toast.LENGTH_LONG).show()
            if (--pending == 0) finish()
        }
    }
    companion object { private val gate = TapGate() }
}
