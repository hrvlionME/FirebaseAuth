package com.example.firebaseauth

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.firebaseauth.ui.theme.FirebaseAuthTheme
import com.example.firebaseauth.ui.theme.black
import com.example.firebaseauth.ui.theme.blue
import com.example.firebaseauth.ui.theme.darkBlue
import com.example.firebaseauth.ui.theme.darkGray
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var googleClient: GoogleSignInClient
    private lateinit var authManager: AuthManager

    private val googleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val credential = GoogleAuthProvider.getCredential(account.idToken, null)
            auth.signInWithCredential(credential)
                .addOnCompleteListener { t ->
                    if (t.isSuccessful) {
                        Log.d("auth", "Google Sign-In Success")
                    } else {
                        Log.e("auth", "Google Sign-In Failed: ${t.exception?.message}")
                    }
                }
        } catch (e: ApiException) {
            Log.e("auth", "Google sign-in error: ${e.localizedMessage}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        FirebaseApp.initializeApp(this)
        auth = FirebaseAuth.getInstance()
        authManager = AuthManager(auth)

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken("332559489827-7rnp6uuepbvqlj56tofr30oqb29j6j9k.apps.googleusercontent.com")
            .requestEmail()
            .build()
        googleClient = GoogleSignIn.getClient(this, gso)

        enableEdgeToEdge()
        setContent {
            FirebaseAuthTheme {
                var user by remember { mutableStateOf(auth.currentUser) }
                var showForgotPassword by remember { mutableStateOf(false) }

                if (user != null) {
                    LoggedInScreen(
                        user = auth,
                        onLogout = {
                            auth.signOut()
                            user = null
                        }
                    )
                } else if (showForgotPassword) {
                    ForgotPasswordScreen(
                        onBack = { showForgotPassword = false },
                        auth = auth
                    )
                } else {
                    RegisterScreen(
                        onGoogleClick = { googleLauncher.launch(googleClient.signInIntent) },
                        authManager = authManager,
                        onForgotPassword = { showForgotPassword = true }
                    )

                    LaunchedEffect(Unit) {
                        auth.addAuthStateListener { firebaseAuth ->
                            user = firebaseAuth.currentUser
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun RegisterScreen(
    onGoogleClick: () -> Unit,
    authManager: AuthManager,
    onForgotPassword: () -> Unit
) {
    var emailValue by remember { mutableStateOf("") }
    var passwordValue by remember { mutableStateOf("") }

    var emailError by remember { mutableStateOf<String?>(null) }
    var passError by remember { mutableStateOf<String?>(null) }

    var isSigningUp by remember { mutableStateOf(false) }
    var isLoggingIn by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    fun isValidEmail(s: String): Boolean =
        android.util.Patterns.EMAIL_ADDRESS.matcher(s).matches()

    fun validate(isLogin: Boolean): Boolean {
        emailError = when {
            emailValue.isBlank() -> "Email is required"
            !isValidEmail(emailValue) -> "Invalid email format"
            else -> null
        }
        passError = when {
            passwordValue.isBlank() -> "Password is required"
            passwordValue.length < 6 -> "Minimum 6 characters"
            else -> null
        }
        // For login we still want same basic checks
        return emailError == null && passError == null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(black),
        contentAlignment = Alignment.TopCenter
    ) {
        Gradient()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(top = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RegisterHeader()
            Spacer(Modifier.height(40.dp))

            Button(
                onClick = onGoogleClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSigningUp && !isLoggingIn
            ) {
                Text("Sign in with Google", color = Color.Black)
            }

            Spacer(Modifier.height(20.dp))

            Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
                Text("Email", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                TextField(
                    value = emailValue,
                    onValueChange = {
                        emailValue = it
                        emailError = null
                    },
                    placeholder = { Text("john.doe@example.com", color = Color.White.copy(alpha = 0.7f)) },
                    shape = RoundedCornerShape(10.dp),
                    colors = TextFieldDefaults.colors(
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = darkGray,
                        unfocusedContainerColor = darkGray
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (emailError != null) {
                    Text(emailError!!, color = Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(16.dp))

            Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
                Text("Password", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                TextField(
                    value = passwordValue,
                    onValueChange = {
                        passwordValue = it
                        passError = null
                    },
                    placeholder = { Text("Enter your password", color = Color.White.copy(alpha = 0.7f)) },
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(10.dp),
                    colors = TextFieldDefaults.colors(
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = darkGray,
                        unfocusedContainerColor = darkGray
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (passError != null) {
                    Text(passError!!, color = Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(26.dp))

            Button(
                onClick = {
                    if (!validate(isLogin = false)) return@Button
                    infoMessage = null
                    isSigningUp = true
                    authManager.signUpWithEmail(emailValue.trim(), passwordValue.trim())
                        .onEach {
                            isSigningUp = false
                            when (it) {
                                is AuthResponse.Success -> infoMessage = "Registered successfully!"
                                is AuthResponse.Error -> infoMessage = it.message ?: "Registration failed"
                            }
                        }
                        .launchIn(scope)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSigningUp && !isLoggingIn
            ) {
                if (isSigningUp) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.Black
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Sign up", color = Color.Black)
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (!validate(isLogin = true)) return@Button
                    infoMessage = null
                    isLoggingIn = true
                    authManager.signInWithEmail(emailValue.trim(), passwordValue.trim())
                        .onEach {
                            isLoggingIn = false
                            when (it) {
                                is AuthResponse.Success -> infoMessage = "Logged in!"
                                is AuthResponse.Error -> infoMessage = it.message ?: "Login failed"
                            }
                        }
                        .launchIn(scope)
                },
                colors = ButtonDefaults.buttonColors(containerColor = blue),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSigningUp && !isLoggingIn
            ) {
                if (isLoggingIn) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Log in", color = Color.White)
            }

            /* Info/Error line */
            infoMessage?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Color.White.copy(alpha = 0.9f))
            }

            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onForgotPassword) {
                Text("Forgot password?", color = Color.White)
            }
        }
    }
}

@Composable
fun Gradient() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.35f)
            .background(Brush.verticalGradient(listOf(blue, darkBlue, black)))
    )
}

@Composable
fun RegisterHeader() {
    Text(
        text = "Firebase Auth",
        style = MaterialTheme.typography.titleLarge,
        color = Color.White,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Register or log in using Firebase Authentication",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White
    )
}

@Composable
fun LoggedInScreen(user: FirebaseAuth, onLogout: () -> Unit) {
    val currentUser = user.currentUser

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(black),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Welcome!", color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("UID: ${currentUser?.uid}", color = Color.White)
            Text("Email: ${currentUser?.email}", color = Color.White)
            currentUser?.displayName?.let { Text("Name: $it", color = Color.White) }

            Spacer(Modifier.height(32.dp))

            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Logout", color = Color.White) }
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
    auth: FirebaseAuth
) {
    var email by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }

    fun isValidEmail(s: String): Boolean =
        android.util.Patterns.EMAIL_ADDRESS.matcher(s).matches()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
        ) {
            Text("Reset Password", color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            TextField(
                value = email,
                onValueChange = {
                    email = it
                    emailError = null
                },
                placeholder = {
                    Text("Enter your registered email", color = Color.White.copy(alpha = 0.7f))
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = darkGray,
                    unfocusedContainerColor = darkGray,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                singleLine = true
            )
            if (emailError != null) {
                Text(emailError!!, color = Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    if (email.isBlank()) {
                        emailError = "Email is required"
                        return@Button
                    }
                    if (!isValidEmail(email)) {
                        emailError = "Invalid email format"
                        return@Button
                    }
                    message = null
                    isSending = true
                    auth.sendPasswordResetEmail(email)
                        .addOnCompleteListener { task ->
                            isSending = false
                            message = if (task.isSuccessful)
                                "Password reset email sent!"
                            else
                                "Failed: ${task.exception?.message}"
                        }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = blue),
                enabled = !isSending
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Send Reset Link", color = Color.White)
            }

            Spacer(Modifier.height(12.dp))
            message?.let { Text(it, color = Color.White.copy(alpha = 0.9f)) }

            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onBack) { Text("Back to Login", color = blue) }
        }
    }
}


sealed interface AuthResponse {
    data object Success : AuthResponse
    data class Error(val message: String?) : AuthResponse
}

class AuthManager(private val auth: FirebaseAuth) {

    fun signUpWithEmail(email: String, password: String): Flow<AuthResponse> = flow {
        try {
            val ok = signUpSuspend(email, password)
            emit(if (ok) AuthResponse.Success else AuthResponse.Error("Registration failed"))
        } catch (e: Exception) {
            emit(AuthResponse.Error(e.localizedMessage))
        }
    }

    fun signInWithEmail(email: String, password: String): Flow<AuthResponse> = flow {
        try {
            val ok = signInSuspend(email, password)
            emit(if (ok) AuthResponse.Success else AuthResponse.Error("Login failed"))
        } catch (e: Exception) {
            emit(AuthResponse.Error(e.localizedMessage))
        }
    }

    private suspend fun signUpSuspend(email: String, password: String): Boolean =
        suspendCancellableCoroutine { cont ->
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener { cont.resume(it.isSuccessful) }
        }

    private suspend fun signInSuspend(email: String, password: String): Boolean =
        suspendCancellableCoroutine { cont ->
            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener { cont.resume(it.isSuccessful) }
        }
}
