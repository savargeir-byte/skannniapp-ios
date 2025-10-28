package `is`.iceveflausnir.skanniapp.firebase

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import `is`.iceveflausnir.skanniapp.R

/**
 * Firebase Authentication Service - Google Sign-In Only
 * Simplified authentication focused on Google as the primary and only auth method
 */
class FirebaseAuthService(private val context: Context) {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private lateinit var googleSignInClient: GoogleSignInClient
    
    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    init {
        setupGoogleSignIn()
        
        // Listen for auth state changes
        auth.addAuthStateListener { firebaseAuth ->
            _currentUser.value = firebaseAuth.currentUser
            Log.d("FirebaseAuth", "Auth state changed. User: ${firebaseAuth.currentUser?.email}")
        }
    }
    
    private fun setupGoogleSignIn() {
        val webClientId = context.getString(R.string.default_web_client_id)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId) // From google-services.json generated resource
            .requestEmail()
            .requestProfile()
            .build()
        
        googleSignInClient = GoogleSignIn.getClient(context, gso)
        Log.d("FirebaseAuth", "Google Sign-In configured successfully with default_web_client_id")
    }
    
    /**
     * Sign in with Google - Primary and only authentication method
     */
    suspend fun signInWithGoogle(idToken: String): Result<FirebaseUser> {
        return try {
            _isLoading.value = true
            Log.d("FirebaseAuth", "Starting Google sign-in with token")
            
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user
            
            if (user != null) {
                Log.i("FirebaseAuth", "Google sign-in successful for user: ${user.email}")
                Log.d("FirebaseAuth", "User ID: ${user.uid}, Display Name: ${user.displayName}")
                // Log login attempt to Firestore
                try { LoginAttemptLogger.log(user, platform = "android") } catch (_: Throwable) {}
                Result.success(user)
            } else {
                val error = "Google sign-in failed: No user returned"
                Log.e("FirebaseAuth", error)
                Result.failure(Exception(error))
            }
        } catch (e: Exception) {
            Log.e("FirebaseAuth", "Google sign-in failed", e)
            Result.failure(e)
        } finally {
            _isLoading.value = false
        }
    }
    
    /**
     * Sign in with email and password
     */
    suspend fun signInWithEmailAndPassword(email: String, password: String): Result<FirebaseUser> {
        return try {
            _isLoading.value = true
            Log.d("FirebaseAuth", "Starting email/password sign-in for: $email")
            
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val user = result.user
            
            if (user != null) {
                Log.i("FirebaseAuth", "Email sign-in successful for user: ${user.email}")
                // Log login attempt to Firestore
                try { LoginAttemptLogger.log(user, platform = "android") } catch (_: Throwable) {}
                Result.success(user)
            } else {
                val error = "Email sign-in failed: No user returned"
                Log.e("FirebaseAuth", error)
                Result.failure(Exception(error))
            }
        } catch (e: Exception) {
            Log.e("FirebaseAuth", "Email sign-in failed", e)
            Result.failure(e)
        } finally {
            _isLoading.value = false
        }
    }
    
    /**
     * Create new user with email and password
     */
    suspend fun createUserWithEmailAndPassword(email: String, password: String): Result<FirebaseUser> {
        return try {
            _isLoading.value = true
            Log.d("FirebaseAuth", "Creating new user with email: $email")
            
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val user = result.user
            
            if (user != null) {
                Log.i("FirebaseAuth", "User created successfully: ${user.email}")
                // Also log a first login attempt upon account creation
                try { LoginAttemptLogger.log(user, platform = "android") } catch (_: Throwable) {}
                Result.success(user)
            } else {
                val error = "User creation failed: No user returned"
                Log.e("FirebaseAuth", error)
                Result.failure(Exception(error))
            }
        } catch (e: Exception) {
            Log.e("FirebaseAuth", "User creation failed", e)
            Result.failure(e)
        } finally {
            _isLoading.value = false
        }
    }
    
    /**
     * Send password reset email
     */
    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            Log.d("FirebaseAuth", "Sending password reset email to: $email")
            auth.sendPasswordResetEmail(email).await()
            Log.i("FirebaseAuth", "Password reset email sent successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseAuth", "Failed to send password reset email", e)
            Result.failure(e)
        }
    }
    
    /**
     * Get the Google Sign-In client for launching sign-in intent
     */
    fun getGoogleSignInClient(): GoogleSignInClient {
        return googleSignInClient
    }
    
    /**
     * Sign out from both Firebase and Google
     */
    fun signOut() {
        try {
            val userEmail = auth.currentUser?.email
            auth.signOut()
            googleSignInClient.signOut()
            Log.i("FirebaseAuth", "User signed out successfully: $userEmail")
        } catch (e: Exception) {
            Log.e("FirebaseAuth", "Sign out failed", e)
        }
    }
    
    /**
     * Get current authenticated user
     */
    fun getCurrentUser(): FirebaseUser? {
        return auth.currentUser
    }
    
    /**
     * Get current user's unique ID
     */
    fun getCurrentUserId(): String? {
        return auth.currentUser?.uid
    }
    
    /**
     * Get current user's email address
     */
    fun getCurrentUserEmail(): String? {
        return auth.currentUser?.email
    }
    
    /**
     * Get current user's display name
     */
    fun getCurrentUserDisplayName(): String? {
        return auth.currentUser?.displayName
    }
    
    /**
     * Get current user's profile photo URL
     */
    fun getCurrentUserPhotoUrl(): String? {
        return auth.currentUser?.photoUrl?.toString()
    }
    
    /**
     * Check if a user is currently signed in
     */
    fun isUserSignedIn(): Boolean {
        val isSignedIn = auth.currentUser != null
        Log.d("FirebaseAuth", "User signed in: $isSignedIn")
        return isSignedIn
    }
    
    /**
     * Reload current user data from Firebase
     */
    suspend fun reloadCurrentUser(): Result<Unit> {
        return try {
            auth.currentUser?.reload()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseAuth", "Failed to reload user", e)
            Result.failure(e)
        }
    }
}
