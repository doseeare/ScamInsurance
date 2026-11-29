package kg.doseeare.si.platform

import androidx.compose.runtime.Composable
import kg.doseeare.si.ai.AiBridge
import kg.doseeare.si.ai.BridgeNpcDialogueProvider
import kg.doseeare.si.data.KeyValueStore
import kg.doseeare.si.data.PersistentGameSessionStore
import kg.doseeare.si.di.initKoin
import kg.doseeare.si.game.*
import org.koin.dsl.module

internal expect fun browserStorageGet(key: String): String?
internal expect fun browserStoragePut(key: String, value: String)
internal expect fun browserStorageRemove(key: String)
internal expect fun browserAiRequest(input: String, completion: (String) -> Unit): String
internal expect fun browserAiCancel(id: String)

fun initWebApp() {
    initKoin(module {
        single<GameSessionStore> { PersistentGameSessionStore(object : KeyValueStore {
            override fun get(key: String) = browserStorageGet(key)
            override fun put(key: String, value: String) = browserStoragePut(key, value)
            override fun remove(key: String) = browserStorageRemove(key)
        }) }
        single { BridgeNpcDialogueProvider(object : AiBridge {
            override fun request(requestJson: String, completion: (String) -> Unit) = browserAiRequest(requestJson, completion)
            override fun cancel(requestId: String) = browserAiCancel(requestId)
        }) }
        single<NpcDialogueProvider> { get<BridgeNpcDialogueProvider>() }
        single<ReplyEvaluator> { get<BridgeNpcDialogueProvider>() }
        single<OfflineModelDiagnostics> { get<BridgeNpcDialogueProvider>() }
    })
}

// Web navigation has explicit back controls; Voyager handles the route stack.
@Composable
internal actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit
