package dev.rollink.curhato

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.SecretBox
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.data.SessionSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CurhatoViewModelTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val secretBox = TestSecretBox()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        app.getSharedPreferences("curhato.profile", 0).edit().clear().commit()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
    }

    @Test
    fun loginLoadsIdentityAndConversationsThenLogoutClearsSession() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"id":"user-1","email":"qa@example.test"}"""))
        server.enqueue(MockResponse().setBody("""{"items":[]}"""))

        val prefs = SecurePrefs(app, secretBox)
        val api = OpenHandsApi(server.url("/").toString(), OkHttpClient())
        val viewModel = CurhatoViewModel(
            app,
            prefs,
            api,
            SessionSocket(OkHttpClient(), OpenHandsApi.defaultJson()),
        )

        viewModel.login("Bearer test-token-123456")

        val signedIn = withTimeout(10_000) {
            viewModel.state.first {
                it.screen == Screen.HOME && it.busy == null && !it.conversationsLoading
            }
        }
        assertEquals("qa@example.test", signedIn.email)
        assertEquals("test-token-123456", signedIn.token)
        assertEquals("test-token-123456", prefs.token)

        val identityRequest = server.takeRequest()
        assertEquals("/api/v1/users/me", identityRequest.path)
        assertEquals("Bearer test-token-123456", identityRequest.getHeader("Authorization"))
        val listRequest = server.takeRequest()
        assertEquals("/api/v1/app-conversations/search", listRequest.requestUrl?.encodedPath)

        viewModel.logout()

        assertEquals(Screen.AUTH, viewModel.state.value.screen)
        assertNull(prefs.token)
        assertNull(prefs.email)
    }
}

private class TestSecretBox : SecretBox {
    override fun seal(plain: String): String = "test-sealed:" + plain
    override fun open(sealed: String): String? =
        sealed.takeIf { it.startsWith("test-sealed:") }?.removePrefix("test-sealed:")
}
