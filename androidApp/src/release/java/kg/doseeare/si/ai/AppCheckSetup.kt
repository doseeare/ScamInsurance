package kg.doseeare.si.ai

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kg.doseeare.si.BuildConfig

object AppCheckSetup {
    fun install() {
        val siteKey = BuildConfig.APP_CHECK_RECAPTCHA_SITE_KEY
        val provider = if (siteKey.isNotBlank()) {
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        } else {
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(provider)
    }
}
