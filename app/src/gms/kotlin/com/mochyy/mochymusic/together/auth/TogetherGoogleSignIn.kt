package com.mochyy.mochymusic.together.auth

import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.mochyy.mochymusic.R
import kotlinx.coroutines.tasks.await

/**
 * Google sign-in for Together. Google credentials are exchanged for a Firebase ID token;
 * the app uses Firebase UID as its stable identity and never treats an email as an account key.
 */
object TogetherGoogleSignIn {
    fun currentUser(): FirebaseUser? = FirebaseAuth.getInstance().currentUser

    suspend fun signIn(activity: Activity): FirebaseUser {
        val credentialManager = CredentialManager.create(activity)
        val googleOption = GetGoogleIdOption.Builder()
            .setServerClientId(activity.getString(R.string.default_web_client_id))
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        require(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) { "Google account selection did not return a Google ID token." }

        val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCredential = GoogleAuthProvider.getCredential(googleToken.idToken, null)
        return FirebaseAuth.getInstance()
            .signInWithCredential(firebaseCredential)
            .await()
            .user ?: error("Firebase sign-in completed without a user.")
    }

    suspend fun signOut(activity: Activity) {
        FirebaseAuth.getInstance().signOut()
        runCatching {
            CredentialManager.create(activity)
                .clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
