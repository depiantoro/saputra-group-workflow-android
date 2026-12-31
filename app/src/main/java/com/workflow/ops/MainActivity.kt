package com.workflow.ops

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.workflow.ops.core.designsystem.WorkflowTheme
import com.workflow.ops.core.sync.SyncWorker
import com.workflow.ops.ui.navigation.WorkflowNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WorkflowApplication
        setContent {
            val darkMode by app.sessionManager.darkModeFlow.collectAsState(initial = false)
            WorkflowTheme(darkTheme = darkMode) {
                WorkflowNavHost(app = app)
            }
        }
    }

    // Ambil pembaruan status laporan setiap aplikasi dibuka kembali.
    override fun onResume() {
        super.onResume()
        SyncWorker.enqueueSync(this)
    }
}
