package com.workflow.ops

import android.app.Application
import com.workflow.ops.core.backup.LocalBackupManager
import com.workflow.ops.core.database.WorkflowDatabase
import com.workflow.ops.core.ocr.OcrTextRecognizer
import com.workflow.ops.core.security.SessionManager
import com.workflow.ops.data.WorkflowRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WorkflowApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: WorkflowDatabase
        private set
    lateinit var sessionManager: SessionManager
        private set
    lateinit var repository: WorkflowRepository
        private set
    lateinit var ocrRecognizer: OcrTextRecognizer
        private set
    lateinit var backupManager: LocalBackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = WorkflowDatabase.getInstance(this)
        sessionManager = SessionManager(this)
        repository = WorkflowRepository(this, database, sessionManager)
        ocrRecognizer = OcrTextRecognizer(this)
        backupManager = LocalBackupManager(this, database)

        appScope.launch {
            repository.initialize()
        }
    }
}
