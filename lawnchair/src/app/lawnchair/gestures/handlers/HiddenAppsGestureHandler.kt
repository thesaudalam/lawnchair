package app.lawnchair.gestures.handlers

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.widget.Toast
import app.lawnchair.LawnchairLauncher
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.AppDrawerHiddenApps

/** Asks for the phone's screen lock, then opens the hidden apps screen. */
class HiddenAppsGestureHandler(context: Context) : GestureHandler(context) {

    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(launcher, "Needs Android 11 or newer", Toast.LENGTH_SHORT).show()
            return
        }
        BiometricPrompt.Builder(launcher)
            .setTitle("Hidden apps")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            .build()
            .authenticate(
                CancellationSignal(),
                launcher.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        launcher.startActivity(PreferenceActivity.createIntent(launcher, AppDrawerHiddenApps))
                    }
                },
            )
    }
}
