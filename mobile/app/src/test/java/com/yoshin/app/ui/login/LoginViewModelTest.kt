package com.yoshin.app.ui.login

import com.yoshin.app.data.repository.AuthRepository
import com.yoshin.app.data.repository.LoginResult
import com.yoshin.app.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val auth = mockk<AuthRepository>()
    private val vm = LoginViewModel(auth)

    @Test fun `sends the normalised phone number`() {
        coEvery { auth.login(any(), any()) } returns LoginResult.Success
        vm.onPhoneChange("01700000001")
        vm.onPinChange("1234")
        vm.submit()
        coVerify { auth.login("+8801700000001", "1234") }
        assertNull(vm.state.value.error)
        assertEquals("", vm.state.value.pin)
    }

    @Test fun `invalid phone is caught before calling the server`() {
        vm.onPhoneChange("123")
        vm.onPinChange("1234")
        vm.submit()
        assertEquals(LoginError.INVALID_PHONE, vm.state.value.error)
        coVerify(exactly = 0) { auth.login(any(), any()) }
    }

    @Test fun `short pin is caught before calling the server`() {
        vm.onPhoneChange("01700000001")
        vm.onPinChange("12")
        vm.submit()
        assertEquals(LoginError.INVALID_PIN, vm.state.value.error)
    }

    @Test fun `pin keeps digits only, at most six`() {
        vm.onPinChange("12a345678")
        assertEquals("123456", vm.state.value.pin)
    }

    @Test fun `server answers map to messages`() {
        val cases = mapOf(
            LoginResult.InvalidCredentials to LoginError.WRONG_CREDENTIALS,
            LoginResult.TooManyAttempts to LoginError.TOO_MANY_ATTEMPTS,
            LoginResult.NotAPatient to LoginError.NOT_A_PATIENT,
            LoginResult.Offline to LoginError.OFFLINE,
            LoginResult.ServerError to LoginError.SERVER,
        )
        vm.onPhoneChange("01700000001")
        cases.forEach { (result, error) ->
            coEvery { auth.login(any(), any()) } returns result
            vm.onPinChange("1234")
            vm.submit()
            assertEquals(error, vm.state.value.error)
            assertEquals("1234", vm.state.value.pin) // kept so the patient can fix the phone instead
        }
    }

    @Test fun `typing clears the error`() {
        vm.onPhoneChange("1")
        vm.submit()
        vm.onPhoneChange("01")
        assertNull(vm.state.value.error)
    }
}
