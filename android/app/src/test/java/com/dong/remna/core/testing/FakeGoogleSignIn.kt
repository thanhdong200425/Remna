package com.dong.remna.core.testing

import com.dong.remna.core.domain.auth.GoogleSignIn
import com.dong.remna.core.domain.auth.GoogleSignInResult

class FakeGoogleSignIn : GoogleSignIn {
    var result: GoogleSignInResult = GoogleSignInResult.Token("id-token")
    var calls = 0

    override suspend fun request(): GoogleSignInResult {
        calls++
        return result
    }
}
