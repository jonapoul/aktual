package aktual.app.android

import aktual.core.nav.BudgetShortcut
import aktual.core.nav.BudgetShortcuts
import aktual.test.TestCoroutineContexts
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY
import android.net.Uri
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class HomeScreenShortcutsTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val pending = BudgetShortcuts()
  private val shortcuts =
    HomeScreenShortcuts(
      context = context,
      strings = { it.key },
      shortcuts = pending,
      contexts = TestCoroutineContexts(EmptyCoroutineContext),
    )

  @Test
  fun `Published shortcuts open their screens`() = runTest {
    shortcuts.publish()

    val published = ShortcutManagerCompat.getDynamicShortcuts(context).sortedBy { it.rank }
    val ids = published.map { it.id }
    assertThat(ids).containsExactly("new-transaction", "reports", "accounts")
    // For launchers that ignore the rank
    assertThat(ids.sortedByDescending { it.hashCode() }).isEqualTo(ids)

    val requested = published.map { info ->
      shortcuts.onIntent(info.intent)
      pending.pending.value
    }
    assertThat(requested)
      .containsExactly(
        BudgetShortcut.AddTransaction,
        BudgetShortcut.Reports,
        BudgetShortcut.Accounts,
      )
  }

  @Test
  fun `Ignore other URLs`() {
    shortcuts.onIntent(null)
    shortcuts.onIntent(Intent(Intent.ACTION_MAIN))
    shortcuts.onIntent(intent("actualbudget://shortcut/settings"))
    shortcuts.onIntent(intent("actualbudget://localhost/accounts"))
    shortcuts.onIntent(intent("https://shortcut/accounts"))
    assertThat(pending.pending.value).isNull()
  }

  @Test
  fun `Don't repeat a shortcut when reopened from recents`() {
    val intent = intent("actualbudget://shortcut/accounts")
    shortcuts.onIntent(Intent(intent).addFlags(FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))
    assertThat(pending.pending.value).isNull()

    shortcuts.onIntent(intent)
    assertThat(pending.pending.value).isEqualTo(Accounts)
  }

  private fun intent(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))
}
