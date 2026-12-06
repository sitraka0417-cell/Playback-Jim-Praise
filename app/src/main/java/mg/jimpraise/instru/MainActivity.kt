package mg.jimpraise.instru

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity

class MainActivity : FragmentActivity() {

    private val vm: AppViewModel by viewModels()
    private var promptShowing = false
    private var backgroundedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JimTheme(vm.themeMode) {
                val secure = vm.blockScreenshots
                LaunchedEffect(secure) {
                    if (secure) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when {
                        !vm.hasPin -> SetupPinScreen(vm)
                        vm.locked -> LockScreen(vm, onBiometric = { promptBiometric() })
                        else -> MainShell(vm, this@MainActivity)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = if (vm.hasPin && !vm.locked) SystemClock.elapsedRealtime() else 0L
    }

    override fun onStart() {
        super.onStart()
        if (vm.skipNextLock) {
            vm.skipNextLock = false
            return
        }
        if (vm.hasPin && !vm.locked && backgroundedAt > 0L) {
            val awaySeconds = (SystemClock.elapsedRealtime() - backgroundedAt) / 1000
            if (awaySeconds >= vm.autoLockSeconds) vm.lockNow()
        }
    }

    override fun onResume() {
        super.onResume()
        if (vm.hasPin && vm.locked && vm.biometricEnabled && !vm.autoPrompted) {
            vm.autoPrompted = true
            promptBiometric()
        }
    }

    private fun promptBiometric() {
        if (promptShowing || !Biometrics.canUse(this)) return
        promptShowing = true
        Biometrics.prompt(
            activity = this,
            title = "Jim Praise Instru",
            subtitle = "Déverrouillez avec votre empreinte",
            negative = "Utiliser le code PIN",
            onSuccess = {
                promptShowing = false
                vm.unlock()
            },
            onError = { promptShowing = false }
        )
    }
}
