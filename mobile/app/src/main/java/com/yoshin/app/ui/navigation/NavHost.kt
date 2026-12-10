package com.yoshin.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import com.yoshin.app.data.repository.AuthRepository
import com.yoshin.app.ui.checkin.CheckInRoute
import com.yoshin.app.ui.emergency.EmergencyRoute
import com.yoshin.app.ui.home.HomeRoute
import com.yoshin.app.ui.login.LoginRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable object LoginNav
@Serializable object HomeNav
@Serializable object CheckInNav
@Serializable data class EmergencyNav(val fromCheckIn: Boolean = false)

enum class AuthState { LOADING, SIGNED_OUT, SIGNED_IN }

@HiltViewModel
class RootViewModel @Inject constructor(authRepository: AuthRepository) : ViewModel() {
    val authState: StateFlow<AuthState> = authRepository.session
        .map { if (it == null) AuthState.SIGNED_OUT else AuthState.SIGNED_IN }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AuthState.LOADING)
}

@Composable
fun YoshinNavHost(viewModel: RootViewModel = hiltViewModel()) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (authState == AuthState.LOADING) {
                CircularProgressIndicator(Modifier.align(Alignment.Center).padding(24.dp))
            } else {
                AppNavHost(signedIn = authState == AuthState.SIGNED_IN)
            }
        }
    }
}

@Composable
private fun AppNavHost(signedIn: Boolean, navController: NavHostController = rememberNavController()) {
    // Signing in, signing out or an expired session swaps the whole back stack.
    LaunchedEffect(signedIn) {
        val current = navController.currentDestination ?: return@LaunchedEffect
        if (signedIn && current.hasRoute<LoginNav>()) {
            navController.navigate(HomeNav) { popUpTo(0) { inclusive = true } }
        } else if (!signedIn && !current.hasRoute<LoginNav>() && !current.hasRoute<EmergencyNav>()) {
            navController.navigate(LoginNav) { popUpTo(0) { inclusive = true } }
        }
    }
    NavHost(navController = navController, startDestination = if (signedIn) HomeNav else LoginNav) {
        composable<LoginNav> {
            LoginRoute(onEmergency = { navController.navigate(EmergencyNav()) })
        }
        composable<HomeNav> {
            HomeRoute(
                onStartCheckIn = { navController.navigate(CheckInNav) },
                onEmergency = { navController.navigate(EmergencyNav()) },
            )
        }
        composable<CheckInNav> {
            CheckInRoute(
                onClose = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onEmergency = {
                    navController.navigate(EmergencyNav(fromCheckIn = true)) {
                        popUpTo<CheckInNav> { inclusive = true }
                    }
                },
            )
        }
        composable<EmergencyNav> { entry ->
            EmergencyRoute(
                fromCheckIn = entry.toRoute<EmergencyNav>().fromCheckIn,
                onDone = { navController.popBackStack() },
            )
        }
    }
}
