package aktual.prefs.ui.certificates

import aktual.core.icons.AktualIcons
import aktual.core.icons.Badge
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.SettingsHighlight
import aktual.core.tls.CertificateFingerprint
import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.FailureCard
import aktual.core.ui.LocalRowActions
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.disambiguated
import aktual.core.ui.localDate
import aktual.core.ui.stringShort
import aktual.prefs.components.BasicPreferenceItem
import aktual.prefs.ui.SettingsListScaffold
import aktual.prefs.vm.certificates.CertificateExpiry
import aktual.prefs.vm.certificates.TrustedCertificateItem
import aktual.prefs.vm.certificates.TrustedCertificatesSettingsState
import aktual.prefs.vm.certificates.TrustedCertificatesSettingsViewModel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf

@Composable
fun TrustedCertificatesSettingsScreen(
  back: BackNavigator,
  highlight: SettingsHighlight?,
  viewModel: TrustedCertificatesSettingsViewModel =
    metroViewModel<TrustedCertificatesSettingsViewModel>(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  TrustedCertificatesSettingsScaffold(
    state = state,
    highlight = highlight,
    onBack = back::invoke,
    onRemove = viewModel::remove,
  )
}

@Composable
private fun TrustedCertificatesSettingsScaffold(
  state: TrustedCertificatesSettingsState,
  onBack: () -> Unit,
  onRemove: (HostAndPort) -> Unit,
  highlight: SettingsHighlight? = null,
) {
  // Only one row is swiped open at a time
  var openRow by remember { mutableStateOf<HostAndPort?>(null) }

  SettingsListScaffold(
    title = Strings.settingsTrustedCerts,
    description =
      when (LocalRowActions.current) {
        Swipe -> Strings.settingsTrustedCertsDesc
        Menu -> Strings.settingsTrustedCertsDescMenu
      },
    highlight = highlight,
    onBack = onBack,
  ) {
    if (state.certificates.isEmpty()) {
      item {
        FailureCard(
          title = Strings.settingsTrustedCertsEmpty,
          action = null,
          reason = null,
          icon = null,
          tone = Neutral,
        )
      }
    }

    items(state.certificates, key = { it.certificate.hostAndPort.toString() }) { item ->
      val hostAndPort = item.certificate.hostAndPort
      CertificateRow(
        modifier = Modifier.animateItem(),
        item = item,
        isOpen = openRow == hostAndPort,
        onOpenChange = { open ->
          openRow =
            when {
              open -> hostAndPort
              openRow == hostAndPort -> null
              else -> openRow
            }
        },
        onRemove = { onRemove(hostAndPort) },
      )
    }
  }
}

@Composable
private fun CertificateRow(
  item: TrustedCertificateItem,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onRemove: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val removeText = Strings.settingsTrustedCertsRemove
  val background = colors.errorText
  RowActionsBox(
    name = item.certificate.hostAndPort.toString(),
    modifier = modifier,
    actions =
      persistentListOf(
        RowAction(
          text = removeText,
          icon = AktualIcons.Trash,
          background = background,
          foreground = background.contrastingTextColor(),
          isDestructive = true,
          onClick = onRemove,
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
  ) { menuButton ->
    val certificate = item.certificate
    BasicPreferenceItem(
      title = certificate.hostAndPort.toString(),
      subtitle = null,
      icon = AktualIcons.Badge,
      onClick = null,
      rightContent = { menuButton() },
      bottomContent = {
        Column(
          modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = certificate.info.fingerprint.shortened(),
            style = typography.labelLarge.disambiguated(),
            color = colors.settingsCardTextSubdued,
          )
          Text(
            text =
              Strings.settingsTrustedCertsTrusted(certificate.trustedAt.localDate().stringShort()),
            style = typography.labelLarge,
            color = colors.settingsCardTextSubdued,
          )
          Expiry(certificate.info.expiresAt, item.expiry)
        }
      },
    )
  }
}

@Composable
private fun Expiry(expiresAt: Instant, expiry: CertificateExpiry) {
  val date = expiresAt.localDate().stringShort()
  Text(
    text =
      when (expiry) {
        Expired -> Strings.settingsTrustedCertsExpired(date)
        ExpiresSoon,
        Valid -> Strings.settingsTrustedCertsExpires(date)
      },
    style = typography.labelLarge,
    color =
      when (expiry) {
        Expired -> colors.errorText
        ExpiresSoon -> colors.warningText
        Valid -> colors.settingsCardTextSubdued
      },
  )
}

private fun CertificateFingerprint.shortened(): String =
  bytes.take(SHORT_BYTES).joinToString(separator = ":") + "…"

private const val SHORT_BYTES = 8

@PortraitPreview
@Composable
private fun PreviewTrustedCertificatesSettings(
  @PreviewParameter(TrustedCertificatesSettingsProvider::class)
  params: ColorParams<TrustedCertificatesSettingsState>,
) =
  PreviewWithColorParams(params) {
    TrustedCertificatesSettingsScaffold(state = this, onBack = {}, onRemove = {})
  }

private fun previewItem(
  host: String,
  port: Int,
  fingerprint: String,
  expiresAt: String,
  expiry: CertificateExpiry,
) =
  TrustedCertificateItem(
    certificate =
      TrustedCertificate(
        hostAndPort = HostAndPort(host, port),
        info =
          CertificateInfo(
            fingerprint = CertificateFingerprint(fingerprint),
            subject = host,
            issuer = host,
            isSelfSigned = true,
            expiresAt = Instant.parse(expiresAt),
          ),
        trustedAt = Instant.parse("2026-01-12T00:00:00Z"),
      ),
    expiry = expiry,
  )

private class TrustedCertificatesSettingsProvider :
  ColorParamsProvider<TrustedCertificatesSettingsState>(
    "Loaded" to
      TrustedCertificatesSettingsState(
        certificates =
          persistentListOf(
            previewItem(
              host = "budget.home.lan",
              port = 5006,
              fingerprint = "B74E0D91C26AF3185DE0279B44A1CC038F7216BDE9503AD4610CA8F72B95E47D",
              expiresAt = "2027-03-14T00:00:00Z",
              expiry = Valid,
            ),
            previewItem(
              host = "192.168.1.20",
              port = 443,
              fingerprint = "3FA29C017EB455D85CE01A9B42A1CC078F7216BDE9503AD4610CA8F72B95E47D",
              expiresAt = "2026-12-20T00:00:00Z",
              expiry = ExpiresSoon,
            ),
            previewItem(
              host = "nas.local",
              port = 8443,
              fingerprint = "0D9C7E21A4B3F58612CE0A7F33D9E1B4C5A6F7081920AB3C4D5E6F7A8B9C0D1E",
              expiresAt = "2025-06-01T00:00:00Z",
              expiry = Expired,
            ),
          ),
      ),
    "Empty" to TrustedCertificatesSettingsState(certificates = persistentListOf()),
  )
