package com.anjo.spacetraders

import com.anjo.spacetraders.auth.SignInBrowser

expect val sameOriginUrl: String

expect fun signInBrowser(): SignInBrowser

expect fun systemLanguage(): String

expect fun loadSetting(key: String): String?

expect fun saveSetting(
    key: String,
    value: String,
)
