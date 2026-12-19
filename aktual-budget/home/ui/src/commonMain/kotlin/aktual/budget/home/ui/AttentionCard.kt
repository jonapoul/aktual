package aktual.budget.home.ui

import aktual.budget.home.vm.AttentionCardState
import aktual.budget.home.vm.AttentionCardState.Loaded
import aktual.budget.home.vm.AttentionItem
import aktual.budget.home.vm.OverspentCategory
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.Calendar3
import aktual.core.icons.CheckCircle1
import aktual.core.icons.CheveronRight
import aktual.core.icons.CloudWarning
import aktual.core.icons.material.FormatListBulleted
import aktual.core.icons.material.MaterialIcons
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetPage
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private val RowMinHeight = 48.dp
private val IconSize = 20.dp
private const val SHIMMER_ROWS = 2

@Composable
internal fun AttentionCard(
  state: AttentionCardState,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
) {
  var showOverspent by rememberSaveable { mutableStateOf(false) }

  HomeCard(modifier = modifier) {
    when (state) {
      Empty -> AllClearContent()
      Loading -> ShimmerAttention()
      Failed -> CardError(message = Strings.homeAttentionFailed, onAction = onAction)
      is Loaded ->
        AttentionContent(
          state = state,
          onAction = onAction,
          onShowOverspent = { showOverspent = true },
        )
    }
  }

  val overspent = (state as? Loaded)?.items?.firstNotNullOfOrNull { it as? Overspent }
  if (showOverspent && overspent != null) {
    OverspentSheet(categories = overspent.categories, onDismiss = { showOverspent = false })
  }
}

/** Keep in sync with [ShimmerAttention] */
@Composable
private fun AttentionContent(
  state: Loaded,
  onAction: OnAction<HomeAction>,
  onShowOverspent: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    CardTitle(
      modifier = Modifier.padding(horizontal = CardPadding),
      text = Strings.homeAttentionTitle,
    )

    state.items.fastForEach { item ->
      AttentionRow(item = item, onAction = onAction, onShowOverspent = onShowOverspent)
    }
  }
}

@Composable
private fun AllClearContent(modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxWidth().padding(horizontal = CardPadding)) {
    CardTitle(text = Strings.homeAttentionTitle)

    Row(
      modifier = Modifier.fillMaxWidth().heightIn(min = RowMinHeight),
      horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      verticalAlignment = CenterVertically,
    ) {
      Icon(
        modifier = Modifier.size(IconSize),
        imageVector = AktualIcons.CheckCircle1,
        contentDescription = null,
        tint = colors.noticeText,
      )

      Text(
        modifier = Modifier.weight(1f),
        text = Strings.homeAttentionAllClear,
        style = typography.bodyLarge,
      )
    }
  }
}

/** Keep in sync with [AttentionContent] and [AttentionRow] */
@Composable
private fun ShimmerAttention(modifier: Modifier = Modifier) {
  Column(
    modifier =
      modifier.fillMaxWidth().padding(horizontal = CardPadding).shimmer(rememberShimmer(Window)),
  ) {
    ShimmerLine(typography.bodyLarge, Modifier.width(120.dp))

    repeat(SHIMMER_ROWS) {
      Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = RowMinHeight),
        horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
        verticalAlignment = CenterVertically,
      ) {
        ShimmerBlock(Modifier.size(IconSize), CircleShape)
        ShimmerLine(typography.bodyLarge, Modifier.width(160.dp))
        Spacer(Modifier.weight(1f))
        ShimmerLine(typography.bodyMedium, Modifier.width(48.dp))
      }
    }
  }
}

// These two can only be fixed by linking the account again
private fun AttentionItem.SyncFailed.fixAction(): HomeAction =
  when (status) {
    ReauthRequired,
    AccountMissing -> LinkBankAccount(account)
    else -> OpenBankSyncSettings(account)
  }

/** Keep in sync with [ShimmerAttention] */
@Composable
private fun AttentionRow(
  item: AttentionItem,
  onAction: OnAction<HomeAction>,
  onShowOverspent: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val onClick = {
    when (item) {
      is SyncFailed -> onAction(item.fixAction())
      is SyncFailedMany -> onAction(OpenBankSync)
      is Uncategorised -> onAction(ReviewUncategorised)
      is Overspent -> onShowOverspent()
      is OverdueSchedules -> onAction(OpenSchedules)
    }
  }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = RowMinHeight)
        .clickable(role = Button, onClick = onClick)
        .padding(horizontal = CardPadding),
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    Icon(
      modifier = Modifier.size(IconSize),
      imageVector = item.icon(),
      contentDescription = item.iconDescription(),
      tint = item.tint(),
    )

    Text(
      modifier = Modifier.weight(1f),
      text = item.label(),
      style = typography.bodyLarge,
      maxLines = 2,
      overflow = Ellipsis,
    )

    Row(
      horizontalArrangement = Arrangement.spacedBy(Dimens.Small),
      verticalAlignment = CenterVertically,
    ) {
      Text(text = item.actionLabel(), style = typography.bodyMedium, color = colors.pageTextLink)

      Icon(
        modifier = Modifier.size(16.dp),
        imageVector = AktualIcons.CheveronRight,
        contentDescription = null,
        tint = colors.pageTextLink,
      )
    }
  }
}

private fun AttentionItem.icon(): ImageVector =
  when (this) {
    is SyncFailed,
    is SyncFailedMany -> AktualIcons.CloudWarning
    is Uncategorised -> MaterialIcons.FormatListBulleted
    is Overspent -> AktualIcons.AlertTriangle
    is OverdueSchedules -> AktualIcons.Calendar3
  }

@Composable
private fun AttentionItem.iconDescription(): String =
  when (this) {
    is SyncFailed,
    is SyncFailedMany -> Strings.homeAttentionIconSync
    is Uncategorised -> Strings.homeAttentionIconUncategorised
    is Overspent -> Strings.homeAttentionIconOverspent
    is OverdueSchedules -> Strings.homeAttentionIconOverdue
  }

@Composable
@ReadOnlyComposable
private fun AttentionItem.tint(): Color =
  when (this) {
    is SyncFailed,
    is SyncFailedMany,
    is OverdueSchedules -> colors.errorText
    is Uncategorised,
    is Overspent -> colors.warningText
  }

@Composable
private fun AttentionItem.label(): String =
  when (this) {
    is SyncFailed -> label()
    is SyncFailedMany -> Plurals.homeAttentionSyncFailedMany(count, count)
    is Uncategorised -> Plurals.homeAttentionUncategorised(count, count)
    is Overspent -> Plurals.homeAttentionOverspent(categories.size, categories.size)
    is OverdueSchedules -> Plurals.homeAttentionOverdue(count, count)
  }

@Composable
private fun AttentionItem.SyncFailed.label(): String =
  when (status) {
    ReauthRequired -> Strings.homeAttentionSyncReauth(name)
    AttentionRequired -> Strings.homeAttentionSyncAttention(name)
    RateLimitExceeded -> Strings.homeAttentionSyncRateLimited(name)
    TimedOut -> Strings.homeAttentionSyncTimedOut(name)
    AccountMissing -> Strings.homeAttentionSyncAccountMissing(name)
    else -> Strings.homeAttentionSyncFailed(name)
  }

@Composable
private fun AttentionItem.actionLabel(): String =
  when (this) {
    is SyncFailed,
    is SyncFailedMany -> Strings.homeAttentionFix
    is Uncategorised,
    is Overspent,
    is OverdueSchedules -> Strings.commonReview
  }

@Composable
private fun OverspentSheet(
  categories: ImmutableList<OverspentCategory>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualModalBottomSheet(
    modifier = modifier,
    onDismissRequest = onDismiss,
  ) {
    OverspentContent(categories)
  }
}

@Composable
private fun OverspentContent(
  categories: ImmutableList<OverspentCategory>,
  modifier: Modifier = Modifier,
) {
  SheetPage(modifier = modifier, title = Strings.homeAttentionOverspentSheetTitle) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
      categories.fastForEach { category ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
          verticalAlignment = CenterVertically,
        ) {
          Text(
            modifier = Modifier.weight(1f),
            text = category.name,
            style = typography.bodyLarge,
            maxLines = 1,
            overflow = Ellipsis,
          )

          AmountText(
            amount = category.balance,
            style = typography.bodyLarge,
            color = colors.numberNegative,
          )
        }
      }
    }
  }
}

@Preview
@Composable
private fun PreviewAttentionCard(
  @PreviewParameter(AttentionCardStateProvider::class) params: ColorParams<AttentionCardState>,
) =
  PreviewWithColorParams(params) {
    AttentionCard(
      modifier = Modifier.padding(Dimens.Huge),
      state = this,
      onAction = {},
    )
  }

@Preview
@Composable
private fun PreviewOverspentContent(
  @PreviewParameter(OverspentProvider::class) params: ColorParams<AttentionItem.Overspent>,
) =
  PreviewWithColorParams(params, isModal = true) {
    OverspentContent(categories)
  }

private val PREVIEW_OVERSPENT =
  AttentionItem.Overspent(
    persistentListOf(
      OverspentCategory(CategoryId("food"), "Food", Amount(-42.18)),
      OverspentCategory(CategoryId("fuel"), "Fuel", Amount(-12.00)),
    ),
  )

internal val PREVIEW_ATTENTION =
  Loaded(
    persistentListOf(
      AttentionItem.SyncFailed(AccountId("card"), "Credit Card", ReauthRequired),
      AttentionItem.Uncategorised(count = 7),
      PREVIEW_OVERSPENT,
      AttentionItem.OverdueSchedules(count = 1),
    ),
  )

private class AttentionCardStateProvider :
  ColorParamsProvider<AttentionCardState>(
    "Loaded" to PREVIEW_ATTENTION,
    "One item" to Loaded(persistentListOf(AttentionItem.Uncategorised(count = 1))),
    "Two items" to
      Loaded(
        persistentListOf(
          AttentionItem.SyncFailedMany(count = 4),
          AttentionItem.OverdueSchedules(count = 3),
        ),
      ),
    "Empty" to Empty,
    "Loading" to Loading,
    "Failed" to Failed,
  )

private class OverspentProvider : ColorParamsProvider<AttentionItem.Overspent>(PREVIEW_OVERSPENT)
