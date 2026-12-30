package com.mochyy.mochymusic.together.auth

import android.app.Activity
import com.google.firebase.auth.FirebaseUser

/**
 * Google account selection is unavailable in FOSS builds without Google Play Services.
 * Together can still show its unavailable state without linking GMS-only libraries.
 */
object TogetherGoogleSignIn {
    fun currentUser(): FirebaseUser? = null

    suspend fun signIn(activity: Activity): FirebaseUser {
        throw UnsupportedOperationException("Google sign-in is available in the GMS build only.")
    }

    suspend fun signOut(activity: Activity) = Unit
}
