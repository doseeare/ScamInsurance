package kg.doseeare.si.platform

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import kg.doseeare.si.ai.FirebaseNpcDialogueProvider
import kg.doseeare.si.ai.ValidatedDialogueProvider
import kg.doseeare.si.ai.ValidatedReplyEvaluator
import kg.doseeare.si.data.GameSaveStore
import kg.doseeare.si.game.*
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val androidModule = module {
    single<GameSessionStore> { GameSaveStore(androidContext()) }
    single { FirebaseNpcDialogueProvider() }
    single<NpcDialogueProvider> { ValidatedDialogueProvider(get<FirebaseNpcDialogueProvider>()) }
    single<ReplyEvaluator> { ValidatedReplyEvaluator(get<FirebaseNpcDialogueProvider>()) }
    single<OfflineModelDiagnostics> { get<FirebaseNpcDialogueProvider>() }
}

@Composable
internal actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)
