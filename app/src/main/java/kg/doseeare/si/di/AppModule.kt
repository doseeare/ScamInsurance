package kg.doseeare.si.di

import kg.doseeare.si.ai.FirebaseNpcDialogueProvider
import kg.doseeare.si.data.GameSaveStore
import kg.doseeare.si.game.GameSessionStore
import kg.doseeare.si.game.NpcDialogueProvider
import kg.doseeare.si.game.OfflineModelDiagnostics
import kg.doseeare.si.presentation.GameViewModel
import kg.doseeare.si.presentation.OfflineDiagnosticsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single<GameSessionStore> { GameSaveStore(androidContext()) }
    single { FirebaseNpcDialogueProvider() }
    single<NpcDialogueProvider> { get<FirebaseNpcDialogueProvider>() }
    single<OfflineModelDiagnostics> { get<FirebaseNpcDialogueProvider>() }
    viewModel { GameViewModel(get(), get()) }
    viewModel { OfflineDiagnosticsViewModel(get()) }
}
