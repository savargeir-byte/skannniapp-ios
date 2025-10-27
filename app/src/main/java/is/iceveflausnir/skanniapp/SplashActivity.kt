package `is`.iceveflausnir.skanniapp

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import `is`.iceveflausnir.skanniapp.ui.theme.SkanniAppTheme
import `is`.iceveflausnir.skanniapp.MainActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class SplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Firebase and App Check here to avoid relying on a custom Application class
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        } catch (_: Throwable) {}

        try {
            val appCheck = FirebaseAppCheck.getInstance()
            val isDebug = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (isDebug) {
                // Debug mode - use Debug provider (only available in debug builds)
                try {
                    val debugProviderClass = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                    val getInstance = debugProviderClass.getMethod("getInstance")
                    val providerFactory = getInstance.invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
                    appCheck.installAppCheckProviderFactory(providerFactory)
                    android.util.Log.i("AppCheck", "Debug App Check provider installed. If Firestore/Storage are Enforced, register this device's debug token from logcat.")
                } catch (e: Exception) {
                    // Debug provider not available in release, fall back to Play Integrity
                    appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
                    android.util.Log.w("AppCheck", "Debug provider not available, using Play Integrity")
                }
            } else {
                appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
            }
            // Ensure tokens auto-refresh while the app is used
            try { appCheck.setTokenAutoRefreshEnabled(true) } catch (_: Throwable) {}
            // Fetch one token to verify availability and expiry in logs
            try {
                appCheck.getAppCheckToken(false)
                    .addOnSuccessListener { token ->
                        android.util.Log.i("AppCheck", "App Check token acquired (len=${token.token.length}, exp=${token.expireTimeMillis})")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.w("AppCheck", "Failed to acquire App Check token", e)
                    }
            } catch (_: Throwable) {}
        } catch (_: Throwable) {}
        
        setContent {
            SkanniAppTheme {
                SplashScreen()
            }
        }
        
        // Navigate to main activity after 2 seconds
        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, 2000) // 2 seconds
    }
}

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.splash),
            contentDescription = "SkanniApp Splash Logo",
            modifier = Modifier
                .size(200.dp), // Fixed size for better presentation
            contentScale = ContentScale.Fit
        )
    }
}
