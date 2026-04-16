package com.elsharif.deliverytracker.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.elsharif.deliverytracker.data.repository.FirebaseRepository
import com.elsharif.deliverytracker.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class AuthState {
    object Loading   : AuthState()
    object SignedOut : AuthState()
    data class SignedIn(val user: UserProfile) : AuthState()
    data class Error(val message: String)      : AuthState()
}

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = FirebaseRepository()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        val current = repo.currentUser
        if (current == null) {
            _authState.value = AuthState.SignedOut
        } else {
            viewModelScope.launch {
                val profile = repo.fetchUserProfile(current.uid)
                _authState.value = if (profile != null) AuthState.SignedIn(profile)
                else AuthState.SignedOut
            }
        }
    }

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            repo.signInWithGoogle(idToken)
                .onSuccess { _authState.value = AuthState.SignedIn(it) }
                .onFailure { _authState.value = AuthState.Error(it.message ?: "Sign-in failed") }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repo.signOut()
            _authState.value = AuthState.SignedOut
        }
    }

    val currentUserId: String? get() = repo.currentUser?.uid

    val currentUserProfile: UserProfile? get() {
        val u = repo.currentUser ?: return null
        return UserProfile(
            uid      = u.uid,
            name     = u.displayName.orEmpty(),
            email    = u.email.orEmpty(),
            photoUrl = u.photoUrl?.toString().orEmpty()
        )
    }
}
