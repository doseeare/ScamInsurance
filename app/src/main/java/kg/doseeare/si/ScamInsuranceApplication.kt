package kg.doseeare.si

import android.app.Application
import com.google.firebase.FirebaseApp
import kg.doseeare.si.ai.AppCheckSetup
import kg.doseeare.si.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class ScamInsuranceApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        AppCheckSetup.install()
        startKoin {
            androidContext(this@ScamInsuranceApplication)
            modules(appModule)
        }
    }
}
