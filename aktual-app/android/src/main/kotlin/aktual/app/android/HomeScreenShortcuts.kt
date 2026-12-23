package aktual.app.android

import aktual.core.l10n.Res
import aktual.core.l10n.StringLookup
import aktual.core.l10n.common_accounts
import aktual.core.l10n.common_reports
import aktual.core.l10n.transaction_create_title
import aktual.core.nav.BudgetShortcut
import aktual.core.nav.BudgetShortcuts
import aktual.core.utils.CoroutineContexts
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource

/**
 * Shortcuts shown when long-pressing the app's icon. Ported from upstream's
 * packages/mobile-client/android/app/src/main/java/org/actualbudget/MainActivity.java and
 * packages/desktop-client/src/hooks/useMobileAppUrlOpen.ts (actualbudget/actual#9986).
 */
@Inject
class HomeScreenShortcuts
internal constructor(
  private val context: Context,
  private val strings: StringLookup,
  private val shortcuts: BudgetShortcuts,
  private val contexts: CoroutineContexts,
) {
  // Not declared in the manifest, because launching a static shortcut clears the running task along
  // with any unsaved edits
  suspend fun publish() {
    val infos = BudgetShortcut.entries.map { shortcutInfo(it) }
    withContext(contexts.io) { ShortcutManagerCompat.setDynamicShortcuts(context, infos) }
  }

  fun onIntent(intent: Intent?) {
    // Reopened from recents, which repeats the intent that first started the app
    if (intent == null || intent.flags and FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
    val shortcut = BudgetShortcut.entries.firstOrNull { it.uri() == intent.data } ?: return
    shortcuts.request(shortcut)
  }

  private suspend fun shortcutInfo(shortcut: BudgetShortcut): ShortcutInfoCompat {
    val intent = Intent(Intent.ACTION_VIEW, shortcut.uri(), context, AktualActivity::class.java)
    return ShortcutInfoCompat.Builder(context, shortcut.id())
      .setShortLabel(strings[shortcut.label()])
      .setIcon(IconCompat.createWithResource(context, shortcut.icon()))
      .setIntent(intent)
      .setRank(shortcut.ordinal)
      .build()
  }
}

private fun BudgetShortcut.uri(): Uri = Uri.parse("actualbudget://shortcut/${path()}")

// Launchers remember pinned shortcuts by these, so don't change them. Some launchers ignore the
// rank and show shortcuts as Android lists them, by descending hash code of the ID, so these are
// picked to sort the same way
private fun BudgetShortcut.id(): String =
  when (this) {
    AddTransaction -> "new-transaction"
    Reports -> "reports"
    Accounts -> "accounts"
  }

private fun BudgetShortcut.path(): String =
  when (this) {
    AddTransaction -> "transactions/new"
    Accounts -> "accounts"
    Reports -> "reports"
  }

private fun BudgetShortcut.label(): StringResource =
  when (this) {
    AddTransaction -> Res.string.transaction_create_title
    Accounts -> Res.string.common_accounts
    Reports -> Res.string.common_reports
  }

@DrawableRes
private fun BudgetShortcut.icon(): Int =
  when (this) {
    AddTransaction -> R.drawable.shortcut_transaction
    Accounts -> R.drawable.shortcut_accounts
    Reports -> R.drawable.shortcut_reports
  }
