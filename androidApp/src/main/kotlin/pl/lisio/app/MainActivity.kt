package pl.lisio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {
    private var pendingPermission: ((Boolean) -> Unit)? = null
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingPermission?.invoke(granted)
        pendingPermission = null
    }

    private lateinit var services: AndroidServices

    /** Requests a permission (microphone, notifications) and delivers the result to a callback. */
    private fun requestPermission(permission: String, onResult: (Boolean) -> Unit) {
        pendingPermission = onResult
        permissionLauncher.launch(permission)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        services = AndroidServices(this, ::requestPermission, forTesters = resources.getBoolean(R.bool.for_testers))
        setContent { App(services) }
    }

    override fun onPause() {
        super.onPause()
        services.tts.stop()
    }
}
