package kg.doseeare.si

import android.app.Application
import com.google.firebase.FirebaseApp
import kg.doseeare.si.ai.AppCheckSetup
import kg.doseeare.si.di.initKoin
import kg.doseeare.si.platform.androidModule
import org.koin.android.ext.koin.androidContext

class ScamInsuranceApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        AppCheckSetup.install()
        initKoin(androidModule) {
            androidContext(this@ScamInsuranceApplication)
        }
    }
}
