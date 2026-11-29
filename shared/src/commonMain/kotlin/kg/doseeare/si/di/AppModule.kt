package kg.doseeare.si.di

import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.GameViewModel
import kg.doseeare.si.presentation.OfflineDiagnosticsViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

val appModule = module {
    viewModel { GameViewModel(get(), get(), get()) }
    viewModel { OfflineDiagnosticsViewModel(get()) }
}

fun initKoin(platformModule: Module, configure: KoinAppDeclaration = {}) = startKoin {
    configure()
    modules(appModule, platformModule)
}
