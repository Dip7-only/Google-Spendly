package com.example

import android.app.Application
import com.example.data.ai.FirebaseSpendlyAiService
import com.example.data.ai.SpendlyAiEngine
import com.example.data.auth.SecureSessionStore
import com.example.data.auth.SupabaseAuthClient
import com.example.data.export.PdfReportGenerator
import com.example.data.local.SpendlyDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.SpendlyRepository
import com.example.data.security.KeystoreCrypto
import com.example.data.sync.SupabaseSyncEngine
import com.example.worker.BudgetAlertNotifier
import com.example.worker.BudgetCheckWorker
import com.example.worker.CloudSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SpendlyAppContainer(application: Application) {
    val database: SpendlyDatabase by lazy { SpendlyDatabase.create(application) }
    val keystoreCrypto: KeystoreCrypto by lazy { KeystoreCrypto() }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(application, keystoreCrypto) }
    val sessionStore: SecureSessionStore by lazy { SecureSessionStore(application, keystoreCrypto) }
    val authClient: SupabaseAuthClient by lazy { SupabaseAuthClient() }
    val repository: SpendlyRepository by lazy {
        SpendlyRepository(database, settingsDataStore, keystoreCrypto)
    }
    val syncEngine: SupabaseSyncEngine by lazy {
        SupabaseSyncEngine(
            db = database,
            repository = repository,
            sessionStore = sessionStore,
            authClient = authClient,
            settingsStore = settingsDataStore,
            crypto = keystoreCrypto
        )
    }
    val pdfReportGenerator: PdfReportGenerator by lazy { PdfReportGenerator(application) }
    val aiEngine: SpendlyAiEngine by lazy { FirebaseSpendlyAiService(application) }
}

class SpendlyApplication : Application() {
    lateinit var container: SpendlyAppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = SpendlyAppContainer(this)
        BudgetAlertNotifier.ensureChannel(this)
        BudgetCheckWorker.schedulePeriodic(this)
        CloudSyncWorker.schedulePeriodic(this)
        appScope.launch {
            container.repository.ensureSeeded()
        }
    }
}
