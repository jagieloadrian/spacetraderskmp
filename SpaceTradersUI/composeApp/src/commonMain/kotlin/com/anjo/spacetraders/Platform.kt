package com.anjo.spacetraders

import com.anjo.spacetraders.auth.SignInBrowser

expect val sameOriginUrl: String

expect fun signInBrowser(): SignInBrowser
