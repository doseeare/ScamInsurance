package kg.doseeare.si

import androidx.compose.runtime.Composable
import kg.doseeare.si.ai.AiBridge
import kg.doseeare.si.ai.BridgeNpcDialogueProvider
import kg.doseeare.si.data.KeyValueStore
import kg.doseeare.si.data.PersistentGameSessionStore
import kg.doseeare.si.di.initKoin
import kg.doseeare.si.game.*
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

/** Implemented by Swift so Firebase AI Logic is integrated with Swift Package Manager. */
interface NativeAiBridge : AiBridge

fun initIosApp(bridge: NativeAiBridge) {
    initKoin(module {
        single<GameSessionStore> { PersistentGameSessionStore(object : KeyValueStore {
            private val preferences = NSUserDefaults.standardUserDefaults
            override fun get(key: String) = preferences.stringForKey(key)
            override fun put(key: String, value: String) = preferences.setObject(value, key)
            override fun remove(key: String) = preferences.removeObjectForKey(key)
        }) }
        single { BridgeNpcDialogueProvider(bridge) }
        single<NpcDialogueProvider> { get<BridgeNpcDialogueProvider>() }
        single<ReplyEvaluator> { get<BridgeNpcDialogueProvider>() }
        single<OfflineModelDiagnostics> { get<BridgeNpcDialogueProvider>() }
    })
}
