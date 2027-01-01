package com.anjo.spacetraders.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anjo.spacetraders.auth.Session
import com.anjo.spacetraders.auth.SignInException
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

data class LoginState(
    val inProgress: Boolean = false,
    val error: String? = null,
)

@KoinViewModel
class LoginViewModel(
    private val session: Session,
) : ViewModel() {
    private val mutableState = MutableStateFlow(LoginState())
    private var running: Job? = null

    val state: StateFlow<LoginState> = mutableState.asStateFlow()
    val requiresAccount = session.requiresAccount

    fun resume() = run { session.resume() }

    fun signIn() = run { session.signIn() }

    fun cancel() {
        running?.cancel()
        mutableState.value = LoginState()
    }

    private fun run(action: suspend () -> Unit) {
        if (mutableState.value.inProgress) return
        mutableState.value = LoginState(inProgress = true)
        running = viewModelScope.launch { mutableState.value = finish(action) }
    }

    private suspend fun finish(action: suspend () -> Unit) =
        try {
            action()
            LoginState()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SignInException) {
            LoginState(error = e.message)
        } catch (_: Exception) {
            LoginState(error = tr("Could not reach the identity provider. Check the connection and try again."))
        }
}
