package aktual.account.ui.url

import aktual.account.vm.CertificatePrompt
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.Copy
import aktual.core.l10n.Strings
import aktual.core.tls.CertificateFingerprint
import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RounderCardShape
import aktual.core.ui.disambiguated
import aktual.core.ui.formatted
import aktual.core.ui.highlighted
import aktual.core.ui.padding
import aktual.core.ui.plainTextClipEntry
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Alignment.Companion.Top
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlin.time.Instant
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Composable
internal fun CertificateSheet(prompt: CertificatePrompt, onAction: OnAction<ServerUrlAction>) {
  AktualModalBottomSheet(
    onDismissRequest = { onAction(DismissCertificate) },
    isDismissible = !prompt.isTrusting,
  ) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    CertificateSheetContent(
      prompt = prompt,
      onAction = onAction,
      onCopy = { text -> scope.launch { clipboard.setClipEntry(plainTextClipEntry(text)) } },
    )
  }
}

@Composable
private fun CertificateSheetContent(
  prompt: CertificatePrompt,
  onAction: OnAction<ServerUrlAction>,
  onCopy: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val previous = prompt.previous
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .verticalScrollWithBar()
        .padding(horizontal = Dimens.Huge)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    Header(isChanged = previous != null)

    Text(
      text =
        if (previous == null) {
          Strings.serverCertMessageNew(prompt.hostAndPort.toString())
        } else {
          Strings.serverCertMessageChanged(
            prompt.hostAndPort.toString(),
            previous.trustedAt.localDate().formatted(),
          )
        },
      style = typography.bodyMedium,
    )

    DetailsCard(
      certificate = prompt.certificate,
      isExpired = prompt.isExpired,
      previous = previous,
      onCopy = onCopy,
    )

    Text(
      text = Strings.serverCertAdvice,
      style = typography.bodyMedium,
      color = colors.textSecondary,
    )

    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.serverCertCancel,
        isEnabled = !prompt.isTrusting,
        onClick = { onAction(DismissCertificate) },
      )

      if (previous == null) {
        AktualButton(
          modifier = Modifier.weight(1f),
          text = Strings.serverCertTrust,
          kind = Primary,
          isLoading = prompt.isTrusting,
          onClick = { onAction(TrustCertificate) },
        )
      } else {
        AktualButton(
          modifier = Modifier.weight(1f),
          text = Strings.serverCertTrustNew,
          kind = Destructive,
          variant = Secondary,
          isLoading = prompt.isTrusting,
          onClick = { onAction(TrustCertificate) },
        )
      }
    }
  }
}

@Composable
private fun Header(isChanged: Boolean) {
  val tint = if (isChanged) colors.errorText else colors.warningText
  Row(
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.size(BADGE_SIZE)
          .background(
            if (isChanged) colors.errorBackground else colors.warningBackground,
            CircleShape,
          )
          .padding(Dimens.Medium.padding),
      contentAlignment = Center,
    ) {
      Icon(imageVector = AktualIcons.AlertTriangle, contentDescription = null, tint = tint)
    }

    Text(
      modifier = Modifier.semantics { heading() },
      text = if (isChanged) Strings.serverCertTitleChanged else Strings.serverCertTitleNew,
      style = typography.headlineSmall,
      color = if (isChanged) colors.errorText else colors.text,
    )
  }
}

@Composable
private fun DetailsCard(
  certificate: CertificateInfo,
  isExpired: Boolean,
  previous: TrustedCertificate?,
  onCopy: (String) -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(colors.highlighted(colors.modalBackground), RounderCardShape)
        .padding(Dimens.Huge.padding),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    Row(verticalAlignment = Top) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(Dimens.Small),
      ) {
        Label(Strings.serverCertFingerprint)
        Text(
          text = certificate.fingerprint.inRows(),
          style = typography.bodyMedium.disambiguated(),
        )
      }

      AktualIconButton(
        kind = Bare,
        onClick = { onCopy(certificate.fingerprint.toString()) },
        imageVector = AktualIcons.Copy,
        contentDescription = Strings.serverCertCopy,
      )
    }

    Detail(Strings.serverCertIssuedTo, certificate.subject)

    Detail(
      label = Strings.serverCertIssuedBy,
      value =
        if (certificate.isSelfSigned) {
          Strings.serverCertSelfSigned(certificate.issuer)
        } else {
          certificate.issuer
        },
    )

    Detail(
      label = if (isExpired) Strings.serverCertExpired else Strings.serverCertExpires,
      value = certificate.expiresAt.localDate().formatted(),
      isError = isExpired,
    )

    if (previous != null) {
      HorizontalDivider(color = colors.tableBorder)
      Column(verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
        Label(Strings.serverCertPrevious)
        Text(
          text = previous.info.fingerprint.inRows(),
          style = typography.bodyMedium.disambiguated(),
          color = colors.textSecondary,
        )
      }
    }
  }
}

@Composable
private fun Detail(label: String, value: String, isError: Boolean = false) {
  Column(verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
    Label(label, isError)
    Text(
      text = value,
      style = typography.bodyMedium,
      color = if (isError) colors.errorText else colors.text,
    )
  }
}

@Composable
private fun Label(text: String, isError: Boolean = false) {
  Text(
    text = text,
    style = typography.labelMedium,
    fontWeight = Medium,
    color = if (isError) colors.errorText else colors.textSecondary,
  )
}

private fun CertificateFingerprint.inRows(): String =
  bytes.chunked(BYTES_PER_ROW).joinToString(separator = "\n") { it.joinToString(":") }

private fun Instant.localDate(): LocalDate = toLocalDateTime(TimeZone.currentSystemDefault()).date

private const val BYTES_PER_ROW = 8
private val BADGE_SIZE = 40.dp

@Preview
@Composable
private fun PreviewCertificateSheet(
  @PreviewParameter(CertificateSheetProvider::class) params: ColorParams<CertificatePrompt>,
) =
  PreviewWithColorParams(params, isModal = true) {
    CertificateSheetContent(prompt = this, onAction = {}, onCopy = {})
  }

private val PreviewCertificate =
  CertificateInfo(
    fingerprint =
      CertificateFingerprint("B74E0D91C26AF3185DE0279B44A1CC038F7216BDE9503AD4610CA8F72B95E47D"),
    subject = "budget.home.lan",
    issuer = "budget.home.lan",
    isSelfSigned = true,
    expiresAt = Instant.parse("2027-03-14T00:00:00Z"),
  )

private val PreviewHost = HostAndPort("budget.home.lan", 5006)

private class CertificateSheetProvider :
  ColorParamsProvider<CertificatePrompt>(
    CertificatePrompt(
      hostAndPort = PreviewHost,
      certificate = PreviewCertificate,
      previous = null,
      isTrusting = false,
      isExpired = false,
    ),
    CertificatePrompt(
      hostAndPort = PreviewHost,
      certificate = PreviewCertificate,
      previous = null,
      isTrusting = true,
      isExpired = false,
    ),
    CertificatePrompt(
      hostAndPort = PreviewHost,
      certificate = PreviewCertificate.copy(expiresAt = Instant.parse("2028-12-02T00:00:00Z")),
      previous =
        TrustedCertificate(
          hostAndPort = PreviewHost,
          info =
            PreviewCertificate.copy(
              fingerprint =
                CertificateFingerprint(
                  "3FA29C017EB455D85CE01A9B42A1CC07" + "8F7216BDE9503AD4610CA8F72B95E47D",
                ),
            ),
          trustedAt = Instant.parse("2026-01-12T00:00:00Z"),
        ),
      isTrusting = false,
      isExpired = false,
    ),
    CertificatePrompt(
      hostAndPort = PreviewHost,
      certificate = PreviewCertificate.copy(expiresAt = Instant.parse("2025-03-14T00:00:00Z")),
      previous = null,
      isTrusting = false,
      isExpired = true,
    ),
  )
