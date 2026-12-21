package aktual.budget.home.ui

import aktual.budget.banksync.domain.LastBankSync
import aktual.budget.banksync.domain.LinkedTransactions
import aktual.budget.home.vm.BankSyncCardState
import aktual.budget.home.vm.BankSyncCardState.Loaded
import aktual.budget.home.vm.BankSyncHeadline
import aktual.budget.home.vm.STALE_DAYS
import aktual.budget.home.vm.SyncResult
import aktual.budget.home.vm.SyncStatus
import aktual.budget.home.vm.SyncedAccount
import aktual.budget.home.vm.SyncingProgress
import aktual.budget.model.AccountId
import aktual.budget.model.BankSyncStatus
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheckCircle1
import aktual.core.icons.Refresh
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.Chip
import aktual.core.ui.ChipDefaults
import aktual.core.ui.ChipSize
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.persistentListOf

private val RowMinHeight = 48.dp
private val RowEndPadding = Dimens.Medium
private val SyncButtonGap = Dimens.Medium
private val DotSize = 8.dp
private val StatusIconSize = 16.dp
private val ProgressBarHeight = 4.dp
private const val SHIMMER_ROWS = 3

// Where the tonal button's visible square sits inside its 40dp touch target
private val ShimmerButtonInset = 6.dp

// Shows nothing when no account is linked to a bank
@Composable
internal fun BankSyncCard(
  state: BankSyncCardState,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
) {
  if (state == Empty) return

  HomeCard(modifier = modifier) {
    when (state) {
      Empty -> Unit
      Loading -> ShimmerBankSync()
      Failed -> CardError(message = Strings.homeBankSyncFailed, onAction = onAction)
      is Loaded -> BankSyncContent(state, onAction)
    }
  }
}

/** Keep in sync with [ShimmerBankSync] */
@Composable
private fun BankSyncContent(
  state: Loaded,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = CardPadding),
      verticalArrangement = spacedBy(Dimens.Medium),
    ) {
      Row(
        horizontalArrangement = spacedBy(Dimens.VeryLarge),
        verticalAlignment = CenterVertically,
      ) {
        CardTitle(modifier = Modifier.weight(1f), text = Strings.bankSyncTitle)
        CardLink(text = Strings.homeReportsManage, onClick = { onAction(OpenBankSync) })
      }

      Headline(state.summary)

      state.syncing?.let { SyncingBar(it, Modifier.padding(top = Dimens.Large)) }
    }

    Spacer(Modifier.height(Dimens.Large))

    state.accounts.fastForEach { account ->
      SyncedAccountRow(
        account = account,
        canSync = state.canSync,
        isSyncing = state.syncing != null,
        onClick = { onAction(OpenAccount(account.id)) },
        onSync = { onAction(SyncAccount(account.id)) },
      )
    }

    if (state.hiddenCount > 0) {
      Text(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .clickable(role = Button, onClick = { onAction(OpenBankSync) })
            .padding(horizontal = CardPadding)
            .padding(top = Dimens.VeryLarge),
        text = Plurals.homeBankSyncMore(state.hiddenCount, state.hiddenCount),
        style = typography.bodyMedium,
        color = colors.pageTextLink,
      )
    }

    state.result?.let { result ->
      ResultRow(
        modifier = Modifier.padding(horizontal = CardPadding).padding(top = Dimens.Large),
        result = result,
        onView = { linked -> onAction(ViewSynced(linked)) },
      )
    }

    if (!state.canSync) {
      Text(
        modifier = Modifier.padding(horizontal = CardPadding).padding(top = Dimens.Large),
        text = Strings.homeBankSyncNoServer,
        style = typography.bodyMedium,
        color = colors.textTertiary,
      )
    }
  }
}

@Composable
private fun Headline(headline: BankSyncHeadline, modifier: Modifier = Modifier) {
  val [text, color] =
    when (headline) {
      is Syncing ->
        Plurals.homeBankSyncSyncing(
          headline.progress.total,
          headline.progress.done,
          headline.progress.total,
        ) to colors.textTertiary
      is NeedsAttention ->
        Plurals.homeBankSyncNeedsAttention(headline.count, headline.count) to colors.errorText
      is Stale ->
        Plurals.homeBankSyncStale(headline.count, headline.count, STALE_DAYS) to colors.warningText
      is LastSynced ->
        if (headline.lastSync == Never) {
          Strings.bankSyncNeverSynced to colors.textTertiary
        } else {
          Strings.homeBankSyncLastSynced(agoText(headline.lastSync)) to colors.textTertiary
        }
    }

  Text(modifier = modifier, text = text, style = typography.bodyMedium, color = color)
}

@Composable
private fun SyncingBar(progress: SyncingProgress, modifier: Modifier = Modifier) {
  val fraction = if (progress.total == 0) 0f else progress.done.toFloat() / progress.total

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(ProgressBarHeight)
        .clip(CircleShape)
        .background(colors.tableRowHeaderBackground)
        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth(fraction)
          .fillMaxHeight()
          .background(colors.buttonPrimaryBackground, CircleShape),
    )
  }
}

/** Keep in sync with [ShimmerBankSync] */
@Composable
private fun SyncedAccountRow(
  account: SyncedAccount,
  canSync: Boolean,
  isSyncing: Boolean,
  onClick: () -> Unit,
  onSync: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = RowMinHeight)
        .clickable(onClick = onClick)
        .padding(end = if (canSync) RowEndPadding else CardPadding),
    verticalAlignment = CenterVertically,
  ) {
    RowDot { StatusDot(account.status) }

    Text(
      modifier = Modifier.weight(1f).padding(end = Dimens.VeryLarge),
      text = account.name,
      style = typography.bodyLarge,
      maxLines = 1,
      overflow = Ellipsis,
    )

    RowStatus(account.status)

    if (canSync) {
      TonalRowButton(
        modifier = Modifier.padding(start = SyncButtonGap),
        imageVector = AktualIcons.Refresh,
        contentDescription = Strings.bankSyncSyncAccount(account.name),
        isEnabled = !isSyncing,
        onClick = onSync,
      )
    }
  }
}

@Composable
private fun StatusDot(status: SyncStatus, modifier: Modifier = Modifier) {
  val [color, description] =
    when (status) {
      is Failed -> colors.sidebarItemBackgroundFailed to Strings.bankSyncIndicatorFailed
      is Synced,
      Syncing,
      Waiting -> colors.sidebarItemBackgroundPositive to Strings.bankSyncIndicatorOk
    }

  Box(
    modifier =
      modifier.size(DotSize).background(color, CircleShape).semantics {
        contentDescription = description
      },
  )
}

@Composable
private fun RowStatus(status: SyncStatus, modifier: Modifier = Modifier) {
  when (status) {
    is Synced if status.lastSync == JustNow ->
      Row(
        modifier = modifier,
        horizontalArrangement = spacedBy(Dimens.Medium),
        verticalAlignment = CenterVertically,
      ) {
        Icon(
          modifier = Modifier.size(StatusIconSize),
          imageVector = AktualIcons.CheckCircle1,
          contentDescription = null,
          tint = colors.noticeText,
        )
        StatusText(Strings.homeBankSyncJustNow, colors.noticeText)
      }

    is Synced ->
      StatusText(
        modifier = modifier,
        text = agoText(status.lastSync),
        color = if (status.isStale) colors.warningText else colors.textTertiary,
      )

    is Failed ->
      Chip(
        modifier = modifier,
        text = status.status.label(),
        colors = ChipDefaults.colors(colors.errorBackground, colors.errorTextDarker),
        size = Small,
        textStyle = typography.labelSmall,
      )

    Syncing ->
      Row(
        modifier = modifier,
        horizontalArrangement = spacedBy(Dimens.Large),
        verticalAlignment = CenterVertically,
      ) {
        AktualProgressIndicator(size = StatusIconSize, color = colors.pageTextPositive)
        StatusText(Strings.commonSyncing, colors.textTertiary)
      }

    Waiting ->
      StatusText(
        modifier = modifier,
        text = Strings.homeBankSyncWaiting,
        color = colors.textTertiary,
      )
  }
}

@Composable
private fun StatusText(text: String, color: Color, modifier: Modifier = Modifier) =
  Text(
    modifier = modifier,
    text = text,
    style = typography.bodyMedium.tabular(),
    color = color,
    maxLines = 1,
  )

@Composable
private fun ResultRow(
  result: SyncResult,
  onView: (LinkedTransactions) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(ChipSize.Small.shape)
        .background(colors.noticeBackgroundLight.copy(alpha = ResultBackgroundAlpha))
        .padding(horizontal = Dimens.VeryLarge, vertical = Dimens.Large),
    horizontalArrangement = spacedBy(Dimens.Large),
    verticalAlignment = CenterVertically,
  ) {
    Icon(
      modifier = Modifier.size(StatusIconSize),
      imageVector = AktualIcons.CheckCircle1,
      contentDescription = null,
      tint = colors.noticeText,
    )

    Text(
      modifier = Modifier.weight(1f),
      text = result.text(),
      style = typography.bodyMedium,
    )

    result.linked?.let { linked ->
      CardLink(text = Strings.bankSyncResultView, onClick = { onView(linked) })
    }
  }
}

private const val ResultBackgroundAlpha = 0.25f

@Composable
private fun SyncResult.text(): String {
  val new = Plurals.bankSyncNewTransactions(added, added)
  return when {
    added == 0 && updated == 0 -> Strings.homeBankSyncResultNothing
    updated == 0 -> new
    else -> Strings.homeBankSyncResult(new, updated)
  }
}

@Composable
private fun agoText(lastSync: LastBankSync): String =
  when (lastSync) {
    Never -> Strings.bankSyncNeverSynced
    JustNow -> Strings.homeBankSyncJustNow
    is MinutesAgo -> Plurals.bankSyncMinutesAgo(lastSync.minutes, lastSync.minutes)
    is HoursAgo -> Plurals.bankSyncHoursAgo(lastSync.hours, lastSync.hours)
    is DaysAgo -> Plurals.bankSyncDaysAgo(lastSync.days, lastSync.days)
  }

@Composable
private fun BankSyncStatus.label(): String =
  when (this) {
    ReauthRequired -> Strings.bankSyncStatusReauthRequired
    AttentionRequired -> Strings.bankSyncStatusAttentionRequired
    RateLimitExceeded -> Strings.bankSyncStatusRateLimited
    TimedOut -> Strings.bankSyncStatusTimedOut
    AccountMissing -> Strings.bankSyncStatusAccountMissing
    else -> Strings.commonFailed
  }

/** Keep in sync with [BankSyncContent] and [SyncedAccountRow] */
@Composable
private fun ShimmerBankSync(modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxWidth().shimmer(rememberShimmer(Window))) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = CardPadding),
      verticalArrangement = spacedBy(Dimens.Medium),
    ) {
      Row(verticalAlignment = CenterVertically) {
        ShimmerLine(typography.bodyLarge, Modifier.width(96.dp))
        Spacer(Modifier.weight(1f))
        ShimmerBlock(Modifier.width(72.dp).height(24.dp), ChipSize.Small.shape)
      }
      ShimmerLine(typography.bodyMedium, Modifier.width(180.dp))
    }

    Spacer(Modifier.height(Dimens.Large))

    repeat(SHIMMER_ROWS) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .padding(end = RowEndPadding + ShimmerButtonInset),
        verticalAlignment = CenterVertically,
      ) {
        RowDot { ShimmerBlock(Modifier.size(DotSize), CircleShape) }
        ShimmerLine(typography.bodyLarge, Modifier.width(140.dp))
        Spacer(Modifier.weight(1f))
        ShimmerLine(typography.bodyMedium, Modifier.width(72.dp))
        ShimmerBlock(
          Modifier.padding(start = SyncButtonGap + ShimmerButtonInset).size(28.dp),
          ChipSize.Small.shape,
        )
      }
    }
  }
}

private const val CURRENT = "Current account"
private const val SAVINGS = "Joint savings"
private const val CARD = "Credit card"

private fun account(name: String, status: SyncStatus) =
  SyncedAccount(AccountId(name.lowercase()), name, status)

internal val PREVIEW_BANK_SYNC =
  Loaded(
    accounts =
      persistentListOf(
        account(CURRENT, SyncStatus.Synced(LastBankSync.MinutesAgo(5))),
        account(SAVINGS, SyncStatus.Synced(LastBankSync.MinutesAgo(5))),
        account(CARD, SyncStatus.Failed(ReauthRequired)),
        account("Stocks ISA", SyncStatus.Synced(LastBankSync.HoursAgo(1))),
      ),
    hiddenCount = 2,
    summary = BankSyncHeadline.NeedsAttention(1),
    syncing = null,
    result = null,
    canSync = true,
  )

private val PREVIEW_IDLE =
  PREVIEW_BANK_SYNC.copy(
    accounts =
      persistentListOf(
        account(CURRENT, SyncStatus.Synced(LastBankSync.MinutesAgo(5))),
        account(SAVINGS, SyncStatus.Synced(LastBankSync.MinutesAgo(5))),
        account(CARD, SyncStatus.Synced(LastBankSync.HoursAgo(1))),
      ),
    hiddenCount = 0,
    summary = BankSyncHeadline.LastSynced(LastBankSync.MinutesAgo(5)),
  )

private val PREVIEW_STALE =
  PREVIEW_BANK_SYNC.copy(
    accounts =
      persistentListOf(
        account(CURRENT, SyncStatus.Synced(LastBankSync.DaysAgo(4))),
        account(SAVINGS, SyncStatus.Synced(LastBankSync.MinutesAgo(5))),
      ),
    hiddenCount = 0,
    summary = BankSyncHeadline.Stale(1),
  )

private val PREVIEW_PROGRESS = SyncingProgress(done = 2, total = 6)

private val PREVIEW_SYNCING =
  PREVIEW_BANK_SYNC.copy(
    accounts =
      persistentListOf(
        account(CURRENT, SyncStatus.Synced(JustNow)),
        account(SAVINGS, SyncStatus.Synced(JustNow)),
        account(CARD, SyncStatus.Syncing),
        account("Stocks ISA", SyncStatus.Waiting),
      ),
    summary = BankSyncHeadline.Syncing(PREVIEW_PROGRESS),
    syncing = PREVIEW_PROGRESS,
  )

private val PREVIEW_FINISHED =
  PREVIEW_BANK_SYNC.copy(
    accounts =
      persistentListOf(
        account(CURRENT, SyncStatus.Synced(JustNow)),
        account(SAVINGS, SyncStatus.Synced(JustNow)),
      ),
    hiddenCount = 0,
    summary = BankSyncHeadline.LastSynced(JustNow),
    result =
      SyncResult(added = 12, updated = 3, linked = LinkedTransactions(emptyList(), total = 12)),
  )

private val PREVIEW_NO_SERVER =
  PREVIEW_BANK_SYNC.copy(
    accounts = persistentListOf(account(CURRENT, SyncStatus.Synced(LastBankSync.DaysAgo(12)))),
    hiddenCount = 0,
    summary = BankSyncHeadline.LastSynced(LastBankSync.DaysAgo(12)),
    canSync = false,
  )

private class BankSyncCardProvider :
  ColorParamsProvider<BankSyncCardState>(
    "Idle" to PREVIEW_IDLE,
    "Failed" to PREVIEW_BANK_SYNC,
    "Stale" to PREVIEW_STALE,
    "Syncing" to PREVIEW_SYNCING,
    "Finished" to PREVIEW_FINISHED,
    "No server" to PREVIEW_NO_SERVER,
    "Loading" to Loading,
    "Failed to load" to Failed,
  )

@Preview
@Composable
private fun PreviewBankSyncCard(
  @PreviewParameter(BankSyncCardProvider::class) params: ColorParams<BankSyncCardState>,
) =
  PreviewWithColorParams(params) {
    BankSyncCard(modifier = Modifier.padding(Dimens.Large), state = this, onAction = {})
  }
