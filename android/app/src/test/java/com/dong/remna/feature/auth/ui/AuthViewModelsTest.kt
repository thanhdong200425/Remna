package com.dong.remna.feature.auth.ui

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthFields
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.domain.auth.CodeSent
import com.dong.remna.core.domain.auth.EmailNext
import com.dong.remna.core.domain.auth.GoogleSignInResult
import com.dong.remna.core.testing.FakeAuthCodeRejection
import com.dong.remna.core.testing.FakeAuthRepository
import com.dong.remna.core.testing.FakeGoogleSignIn
import com.dong.remna.core.testing.FakeSignUpPasswordStore
import com.dong.remna.feature.auth.ui.code.EnterCodeEvent
import com.dong.remna.feature.auth.ui.code.EnterCodeViewModel
import com.dong.remna.feature.auth.ui.google.GoogleAccountEvent
import com.dong.remna.feature.auth.ui.google.GoogleAccountViewModel
import com.dong.remna.feature.auth.ui.password.EnterPasswordEvent
import com.dong.remna.feature.auth.ui.password.EnterPasswordViewModel
import com.dong.remna.feature.auth.ui.reset.NewPasswordEvent
import com.dong.remna.feature.auth.ui.reset.NewPasswordViewModel
import com.dong.remna.feature.auth.ui.signup.CreatePasswordEvent
import com.dong.remna.feature.auth.ui.signup.CreatePasswordViewModel
import com.dong.remna.feature.auth.ui.welcome.WelcomeEvent
import com.dong.remna.feature.auth.ui.welcome.WelcomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuthRepository()
    private val google = FakeGoogleSignIn()
    private val passwords = FakeSignUpPasswordStore()
    private val rejections = FakeAuthCodeRejection()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `email check routes on next`() = runTest {
        val viewModel = WelcomeViewModel(auth, google)
        viewModel.onEmailChange(" An@Example.com ")

        viewModel.events.test {
            auth.checkResult = AppResult.Success(EmailNext.Password)
            viewModel.onContinue()
            advanceUntilIdle()
            assertEquals(WelcomeEvent.Password("an@example.com"), awaitItem())

            auth.checkResult = AppResult.Success(EmailNext.Google)
            viewModel.onContinue()
            advanceUntilIdle()
            assertEquals(WelcomeEvent.Google("an@example.com"), awaitItem())

            auth.checkResult = AppResult.Success(EmailNext.Signup)
            viewModel.onContinue()
            advanceUntilIdle()
            assertEquals(WelcomeEvent.SignUp("an@example.com"), awaitItem())
        }
    }

    /** The value can turn up a moment after the screen opens, so the screen follows it. */
    @Test
    fun `welcome shows that the account was deleted once`() = runTest {
        val viewModel = WelcomeViewModel(auth, google)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.notice)

        auth.setPendingNotice(AuthNotice.AccountDeleted)
        advanceUntilIdle()
        assertEquals(AuthNotice.AccountDeleted, viewModel.uiState.value.notice)

        viewModel.onNoticeShown(AuthNotice.AccountDeleted)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.notice)
        assertNull(auth.pendingNotice.value)

        val again = WelcomeViewModel(auth, google)
        advanceUntilIdle()
        assertNull(again.uiState.value.notice)
    }

    @Test
    fun `welcome shows sign out once and ignores a created account`() = runTest {
        auth.setPendingNotice(AuthNotice.SignedOut)
        val viewModel = WelcomeViewModel(auth, google)
        advanceUntilIdle()
        assertEquals(AuthNotice.SignedOut, viewModel.uiState.value.notice)

        viewModel.onNoticeShown(AuthNotice.SignedOut)
        advanceUntilIdle()
        assertNull(auth.pendingNotice.value)

        auth.setPendingNotice(AuthNotice.AccountCreated)
        val signedInNotice = WelcomeViewModel(auth, google)
        advanceUntilIdle()
        assertNull(signedInNotice.uiState.value.notice)
        assertEquals(AuthNotice.AccountCreated, auth.pendingNotice.value)
    }

    @Test
    fun `a new google user leaves a created-account notice and an existing one does not`() = runTest {
        auth.googleIsNewUser = true
        val created = WelcomeViewModel(auth, google)
        created.onGoogle()
        advanceUntilIdle()
        assertEquals(AuthNotice.AccountCreated, auth.pendingNotice.value)

        auth.googleIsNewUser = false
        auth.setPendingNotice(null)
        val existing = WelcomeViewModel(auth, google)
        existing.onGoogle()
        advanceUntilIdle()
        assertNull(auth.pendingNotice.value)
    }

    @Test
    fun `a verified sign-up leaves a created-account notice and a code login does not`() = runTest {
        passwords.remember("an@example.com", "correct horse")
        val signUp = EnterCodeViewModel(
            email = "an@example.com",
            purpose = CodePurpose.Signup,
            resendAfterSeconds = 60,
            auth = auth,
            passwords = passwords,
            rejections = rejections,
        )
        signUp.onCodeChange("482913")
        advanceUntilIdle()
        assertEquals(AuthNotice.AccountCreated, auth.pendingNotice.value)

        auth.setPendingNotice(null)
        val login = EnterCodeViewModel(
            email = "an@example.com",
            purpose = CodePurpose.Login,
            resendAfterSeconds = 60,
            auth = auth,
            passwords = passwords,
            rejections = rejections,
        )
        login.onCodeChange("482913")
        advanceUntilIdle()
        assertNull(auth.pendingNotice.value)
    }

    @Test
    fun `a rate limit stays on the welcome screen`() = runTest {
        auth.checkResult = AppResult.Failure(
            DomainError.Api(429, AuthErrorCodes.RATE_LIMITED, "later", retryAfterSeconds = 60),
        )
        val viewModel = WelcomeViewModel(auth, google)
        viewModel.onEmailChange("an@example.com")
        viewModel.onContinue()
        advanceUntilIdle()

        assertEquals(AuthErrorCodes.RATE_LIMITED, (viewModel.uiState.value.error as DomainError.Api).code)
    }

    @Test
    fun `google without a client id does not call the server`() = runTest {
        google.result = GoogleSignInResult.NotConfigured
        val viewModel = WelcomeViewModel(auth, google)
        viewModel.onGoogle()
        advanceUntilIdle()

        assertEquals(DomainError.GoogleSignInNotConfigured, viewModel.uiState.value.googleError)
        assertNull(viewModel.uiState.value.error)
        assertTrue(auth.googleTokens.isEmpty())
    }

    @Test
    fun `a google error on welcome is cleared when the toast is over`() = runTest {
        google.result = GoogleSignInResult.Failed
        val viewModel = WelcomeViewModel(auth, google)
        viewModel.onGoogle()
        advanceUntilIdle()
        assertEquals(
            AuthErrorCodes.GOOGLE_TOKEN_INVALID,
            (viewModel.uiState.value.googleError as DomainError.Api).code,
        )

        viewModel.onGoogleErrorShown()

        assertNull(viewModel.uiState.value.googleError)
    }

    @Test
    fun `a google error on the google account screen goes to the toast`() = runTest {
        google.result = GoogleSignInResult.NotConfigured
        val viewModel = GoogleAccountViewModel("an@example.com", auth, google)
        viewModel.onGoogle()
        advanceUntilIdle()

        assertEquals(DomainError.GoogleSignInNotConfigured, viewModel.uiState.value.googleError)
        assertNull(viewModel.uiState.value.error)

        viewModel.onGoogleErrorShown()

        assertNull(viewModel.uiState.value.googleError)
    }

    @Test
    fun `wrong password stays on the password screen`() = runTest {
        auth.loginResult = AppResult.Failure(
            DomainError.Api(401, AuthErrorCodes.INVALID_CREDENTIALS, "no"),
        )
        val viewModel = EnterPasswordViewModel("an@example.com", auth)
        viewModel.onPasswordChange("nope")
        viewModel.onSignIn()
        advanceUntilIdle()

        assertEquals(AuthErrorCodes.INVALID_CREDENTIALS, (viewModel.uiState.value.error as DomainError.Api).code)
        assertTrue(viewModel.uiState.value.busy.not())
    }

    @Test
    fun `email code and forgot password ask for different purposes`() = runTest {
        val viewModel = EnterPasswordViewModel("an@example.com", auth)
        viewModel.events.test {
            viewModel.onEmailCode()
            advanceUntilIdle()
            assertEquals(EnterPasswordEvent.Code(CodePurpose.Login, 60), awaitItem())

            auth.requestCodeResult = AppResult.Success(CodeSent(30))
            viewModel.onForgotPassword()
            advanceUntilIdle()
            assertEquals(EnterPasswordEvent.Code(CodePurpose.PasswordReset, 30), awaitItem())
        }
        assertEquals(
            listOf("an@example.com" to CodePurpose.Login, "an@example.com" to CodePurpose.PasswordReset),
            auth.codeRequests,
        )
    }

    @Test
    fun `a weak password is the server field message`() = runTest {
        auth.signUpResult = AppResult.Failure(
            DomainError.Api(
                status = 400,
                code = AuthErrorCodes.WEAK_PASSWORD,
                message = "Choose a different password.",
                fieldErrors = mapOf(AuthFields.PASSWORD to "Use at least 8 characters."),
            ),
        )
        val viewModel = CreatePasswordViewModel("an@example.com", auth, passwords)
        viewModel.onPasswordChange("short")
        viewModel.onCreateAccount()
        advanceUntilIdle()

        assertEquals("Use at least 8 characters.", viewModel.uiState.value.error?.passwordFieldMessage())
        assertTrue(passwords.passwordFor("an@example.com") == null)
    }

    @Test
    fun `creating an account remembers the password for the code screen`() = runTest {
        val viewModel = CreatePasswordViewModel("an@example.com", auth, passwords)
        viewModel.onPasswordChange("correct horse")
        viewModel.events.test {
            viewModel.onCreateAccount()
            advanceUntilIdle()
            assertEquals(CreatePasswordEvent(60), awaitItem())
        }
        assertEquals("correct horse", passwords.passwordFor("an@example.com"))
    }

    @Test
    fun `the resend countdown reaches zero and resend repeats the request`() = runTest {
        val viewModel = EnterCodeViewModel(
            email = "an@example.com",
            purpose = CodePurpose.Login,
            resendAfterSeconds = 2,
            auth = auth,
            passwords = passwords,
            rejections = rejections,
        )
        advanceTimeBy(2_000)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.secondsRemaining)

        auth.requestCodeResult = AppResult.Success(CodeSent(60))
        viewModel.onResend()
        runCurrent()
        assertEquals(60, viewModel.uiState.value.secondsRemaining)
        assertEquals(listOf("an@example.com" to CodePurpose.Login), auth.codeRequests)
    }

    @Test
    fun `reset keeps the code locally and does not call the server`() = runTest {
        val viewModel = EnterCodeViewModel(
            email = "an@example.com",
            purpose = CodePurpose.PasswordReset,
            resendAfterSeconds = 60,
            auth = auth,
            passwords = passwords,
            rejections = rejections,
        )
        viewModel.events.test {
            viewModel.onCodeChange("482913")
            advanceUntilIdle()
            assertEquals(EnterCodeEvent.NewPassword("482913"), awaitItem())
        }
        assertTrue(auth.resets.isEmpty())
        assertTrue(auth.codeLogins.isEmpty())
    }

    @Test
    fun `an invalid reset code returns to the code screen with the code rejected`() = runTest {
        auth.resetResult = AppResult.Failure(DomainError.Api(400, AuthErrorCodes.INVALID_CODE, "no"))
        val viewModel = NewPasswordViewModel("an@example.com", "482913", auth, rejections)
        viewModel.onPasswordChange("a new password")
        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(NewPasswordEvent.InvalidCode, awaitItem())
        }
        assertEquals(listOf(Triple("an@example.com", "482913", "a new password")), auth.resets)
        assertEquals(listOf("an@example.com"), rejections.invalidated)
    }

    @Test
    fun `a weak new password stays on the screen`() = runTest {
        auth.resetResult = AppResult.Failure(
            DomainError.Api(
                status = 400,
                code = AuthErrorCodes.WEAK_PASSWORD,
                message = "Choose a different password.",
                fieldErrors = mapOf(AuthFields.NEW_PASSWORD to "Use at most 128 characters."),
            ),
        )
        val viewModel = NewPasswordViewModel("an@example.com", "482913", auth, rejections)
        viewModel.onPasswordChange("x")
        viewModel.onSave()
        advanceUntilIdle()

        assertEquals("Use at most 128 characters.", viewModel.uiState.value.error?.passwordFieldMessage())
        assertNull(viewModel.uiState.value.error?.emailFieldMessage())
        assertTrue(rejections.invalidated.isEmpty())
    }

    @Test
    fun `google-only email can still ask for a login code`() = runTest {
        val viewModel = GoogleAccountViewModel("an@example.com", auth, google)
        viewModel.events.test {
            viewModel.onEmailCode()
            advanceUntilIdle()
            assertEquals(GoogleAccountEvent.Code(60), awaitItem())
        }
        assertEquals(listOf("an@example.com" to CodePurpose.Login), auth.codeRequests)
    }
}
