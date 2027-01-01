package com.anjo.spacetraders

import androidx.navigation.NavController
import com.anjo.spacetraders.auth.SignInBrowser

expect val sameOriginUrl: String

expect fun signInBrowser(): SignInBrowser

expect fun systemLanguage(): String

expect fun announceLanguage(code: String)

expect fun prefersReducedMotion(): Boolean

expect fun loadSetting(key: String): String?

expect fun saveSetting(
    key: String,
    value: String,
)

expect suspend fun bindHistory(navigation: NavController)

expect fun goBack(navigation: NavController)
