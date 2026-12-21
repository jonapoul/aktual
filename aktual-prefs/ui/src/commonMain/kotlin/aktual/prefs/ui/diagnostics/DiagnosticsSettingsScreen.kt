package aktual.prefs.ui.diagnostics

import aktual.core.icons.AktualIcons
import aktual.core.icons.ArrowsSynchronize
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.ReceiptLong
import aktual.core.icons.material.SwapHoriz
import aktual.core.l10n.Strings
import aktual.core.nav.ApiCallsNavigator
import aktual.core.nav.BackNavigator
import aktual.core.nav.SettingsHighlight
import aktual.core.ui.ColorParameters
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColors
import aktual.prefs.ui.BooleanPreferenceItem
import aktual.prefs.ui.SettingsListScaffold
import aktual.prefs.ui.root.SubSettingsItem
import aktual.prefs.vm.BooleanPreference
import aktual.prefs.vm.diagnostics.DiagnosticsSettingsState
import aktual.prefs.vm.diagnostics.DiagnosticsSettingsViewModel
import aktual.theme.Colors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel

@Composable
fun DiagnosticsSettingsScreen(
  back: BackNavigator,
  toApiCalls: ApiCallsNavigator,
  highlight: SettingsHighlight?,
  viewModel: DiagnosticsSettingsViewModel = metroViewModel<DiagnosticsSettingsViewModel>(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  DiagnosticsSettingsScaffold(
    state = state,
    highlight = highlight,
    onBack = back::invoke,
    onViewApiCalls = toApiCalls::invoke,
  )
}

@Composable
private fun DiagnosticsSettingsScaffold(
  state: DiagnosticsSettingsState,
  onBack: () -> Unit,
  onViewApiCalls: () -> Unit,
  highlight: SettingsHighlight? = null,
) {
  SettingsListScaffold(
    title = Strings.settingsDiagnostics,
    description = Strings.settingsDiagnosticsDesc,
    highlight = highlight,
    onBack = onBack,
  ) {
    item {
      BooleanPreferenceItem(
        preference = state.recordApiCalls,
        title = Strings.settingsDiagnosticsRecordApiCalls,
        subtitle = Strings.settingsDiagnosticsRecordApiCallsDesc,
        icon = MaterialIcons.SwapHoriz,
      )
    }

    item {
      BooleanPreferenceItem(
        preference = state.recordSyncData,
        title = Strings.settingsDiagnosticsRecordSyncData,
        subtitle = Strings.settingsDiagnosticsRecordSyncDataDesc,
        icon = AktualIcons.ArrowsSynchronize,
      )
    }

    item {
      SubSettingsItem(
        title = Strings.settingsDiagnosticsViewApiCalls,
        icon = MaterialIcons.ReceiptLong,
        onClick = onViewApiCalls,
      )
    }
  }
}

@PortraitPreview
@Composable
private fun PreviewDiagnosticsSettingsScaffold(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    DiagnosticsSettingsScaffold(
      state =
        DiagnosticsSettingsState(
          recordApiCalls = BooleanPreference(true),
          recordSyncData = BooleanPreference(false),
        ),
      onBack = {},
      onViewApiCalls = {},
    )
  }
