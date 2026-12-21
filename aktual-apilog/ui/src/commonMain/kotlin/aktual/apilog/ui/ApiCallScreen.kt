package aktual.apilog.ui

import aktual.apilog.ApiCallError
import aktual.apilog.ApiCallId
import aktual.apilog.ApiHeader
import aktual.apilog.ApiLogLimits
import aktual.apilog.vm.ApiBodyContent
import aktual.apilog.vm.ApiCallDetails
import aktual.apilog.vm.ApiCallState
import aktual.apilog.vm.ApiCallViewModel
import aktual.apilog.vm.ApiMessageDetails
import aktual.core.icons.AktualIcons
import aktual.core.icons.Code
import aktual.core.icons.Copy
import aktual.core.icons.ViewShow
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Save
import aktual.core.icons.material.SearchOff
import aktual.core.icons.material.Share
import aktual.core.l10n.Strings
import aktual.core.model.Bytes
import aktual.core.model.bytes
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardColumn
import aktual.core.ui.Chip
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.ExportFile
import aktual.core.ui.ExportTargetRow
import aktual.core.ui.ListMaxWidth
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SearchMessage
import aktual.core.ui.SectionLabel
import aktual.core.ui.SheetPage
import aktual.core.ui.WarningBanner
import aktual.core.ui.WavyBackground
import aktual.core.ui.disambiguated
import aktual.core.ui.horizontalScrollWithBar
import aktual.core.ui.limitContentWidth
import aktual.core.ui.plainTextClipEntry
import aktual.core.ui.rememberFileExportHandler
import aktual.core.ui.tabular
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues.Companion.Zero
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily.Companion.Monospace
import androidx.compose.ui.text.font.FontStyle.Companion.Italic
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime

@Composable
fun ApiCallScreen(
  id: Long,
  back: BackNavigator,
  viewModel: ApiCallViewModel =
    assistedMetroViewModel<ApiCallViewModel, ApiCallViewModel.Factory>(
      key = id.toString(),
      createViewModel = { create(ApiCallId(id)) },
    ),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()
  val handler =
    rememberFileExportHandler(mimeType = "text/plain", saveTitle = Strings.commonSaveToFile)

  ApiCallScaffold(
    state = state,
    canShare = handler.canShare,
    onAction = { action ->
      val call = (state as? Loaded)?.call
      when (action) {
        NavBack -> back()
        is CopyText -> scope.launch { clipboard.setClipEntry(plainTextClipEntry(action.text)) }
        ShareCall -> call?.let { handler.share(it.toExportFile()) }
        SaveCall -> call?.let { handler.save(it.toExportFile()) }
        RevealValues -> viewModel.reveal()
      }
    },
  )
}

private fun ApiCallDetails.toExportFile() =
  ExportFile(
    fileName = "aktual-api-call-${id.value}.txt",
    write = { output -> output.write(text.encodeToByteArray()) },
  )

@Composable
internal fun ApiCallScaffold(
  state: ApiCallState,
  canShare: Boolean,
  onAction: OnAction<ApiCallAction>,
  modifier: Modifier = Modifier,
) {
  var showExport by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(text = Strings.apiCallToolbar, maxLines = 1, overflow = Ellipsis) },
        actions = {
          if (state is Loaded) {
            if (state.canReveal && !state.revealed) {
              AktualIconButton(
                imageVector = AktualIcons.ViewShow,
                contentDescription = Strings.apiCallShowValues,
                onClick = { onAction(RevealValues) },
              )
            }
            AktualIconButton(
              imageVector = MaterialIcons.Share,
              contentDescription = Strings.commonExport,
              onClick = { showExport = true },
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      WavyBackground()
      when (state) {
        Loading -> Unit
        Missing -> SearchMessage(text = Strings.apiCallMissing, icon = MaterialIcons.SearchOff)
        is Loaded -> ApiCallContent(state.call, onAction)
      }
    }
  }

  if (showExport && state is Loaded) {
    ApiCallExportSheet(
      call = state.call,
      canShare = canShare,
      onAction = { action ->
        onAction(action)
        showExport = false
      },
      onDismiss = { showExport = false },
    )
  }
}

private enum class ApiCallTab {
  Overview,
  Request,
  Response,
}

@Composable
private fun ApiCallTab.label(): String =
  when (this) {
    Overview -> Strings.apiCallTabOverview
    Request -> Strings.apiCallTabRequest
    Response -> Strings.apiCallTabResponse
  }

@Composable
private fun ApiCallContent(call: ApiCallDetails, onAction: OnAction<ApiCallAction>) {
  var tab by rememberSaveable { mutableStateOf(ApiCallTab.Overview) }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .verticalScrollWithBar(rememberScrollState(), contentPadding = Zero)
        .padding(Dimens.Large)
        .limitContentWidth(ListMaxWidth),
    verticalArrangement = spacedBy(Dimens.Large),
  ) {
    AktualSlidingToggleButton(
      selected = tab,
      options = remember { ApiCallTab.entries.toImmutableList() },
      onSelect = { tab = it },
      string = { it.label() },
    )

    when (tab) {
      Overview -> ApiCallOverview(call)
      Request -> ApiMessageSection(call.request, onAction)
      Response ->
        call.response?.let { ApiMessageSection(it, onAction) }
          ?: SearchMessage(text = Strings.apiCallNoResponse)
    }

    BottomSpacing()
  }
}

@Composable
private fun ApiCallOverview(call: ApiCallDetails) {
  CardColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = spacedBy(Dimens.Medium)) {
    Row(verticalAlignment = CenterVertically, horizontalArrangement = spacedBy(Dimens.Large)) {
      Chip(
        text = call.statusCode?.toString() ?: Strings.commonFailed,
        colors = call.outcome.chipColors(),
        size = Small,
        textStyle = typography.labelMedium.tabular(),
      )
      Text(
        modifier = Modifier.weight(1f),
        text = "${call.method} ${call.endpoint}",
        style = typography.bodyMedium,
      )
    }
    ApiCallDetail(Strings.apiCallUrl, call.url, typography.labelMedium.disambiguated())
    ApiCallDetail(Strings.apiCallClient, call.client.label())
    ApiCallDetail(Strings.apiCallStatus, call.outcome.label())
    ApiCallDetail(Strings.apiCallTime, call.time.label(), typography.labelMedium.tabular())
    ApiCallDetail(Strings.apiCallDuration, call.duration.label(), typography.labelMedium.tabular())
    call.request.body.size()?.let {
      ApiCallDetail(Strings.apiCallRequestSize, it.toString(), typography.labelMedium.tabular())
    }
    call.response?.body?.size()?.let {
      ApiCallDetail(Strings.apiCallResponseSize, it.toString(), typography.labelMedium.tabular())
    }
  }

  call.error?.let { ApiCallErrorCard(it) }
}

@Composable
private fun ApiCallErrorCard(error: ApiCallError) {
  Column {
    SectionLabel(Strings.commonError, Modifier.padding(top = Dimens.Large))
    CardColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = spacedBy(Dimens.Medium)) {
      SelectionContainer {
        Column(verticalArrangement = spacedBy(Dimens.Medium)) {
          Text(text = error.type, style = typography.bodyMedium, color = colors.errorText)
          error.message?.let { Text(text = it, style = typography.labelMedium) }
        }
      }
    }
  }
}

@Composable
private fun ApiCallDetail(
  label: String,
  value: String,
  style: TextStyle = typography.labelMedium,
) =
  Row(horizontalArrangement = spacedBy(Dimens.Large)) {
    Text(
      modifier = Modifier.width(LabelWidth),
      text = label,
      style = typography.labelMedium,
      color = colors.textSecondary,
    )
    SelectionContainer(modifier = Modifier.weight(1f)) { Text(text = value, style = style) }
  }

@Composable
private fun ApiMessageSection(message: ApiMessageDetails, onAction: OnAction<ApiCallAction>) {
  CopyableSection(
    label = Strings.apiCallHeaders,
    copyText = message.headers.takeIf { it.isNotEmpty() }?.joinToString("\n") { it.line() },
    onAction = onAction,
  ) {
    if (message.headers.isEmpty()) {
      MissingValue(Strings.apiCallNoHeaders)
    } else {
      SelectionContainer {
        Column(verticalArrangement = spacedBy(Dimens.Medium)) {
          for (header in message.headers) {
            Column(verticalArrangement = spacedBy(2.dp)) {
              Text(
                text = header.name,
                style = typography.labelSmall,
                color = colors.textSecondary,
              )
              Text(text = header.value, style = typography.labelMedium.disambiguated())
            }
          }
        }
      }
    }
  }

  val body = message.body
  CopyableSection(
    label = Strings.apiCallBody,
    copyText = (body as? ApiBodyContent.Text)?.takeIf { it.copyable }?.text,
    onAction = onAction,
  ) {
    ApiBodyText(body)
  }
}

@Composable
private fun ApiBodyText(body: ApiBodyContent) {
  when (body) {
    Empty -> MissingValue(Strings.apiCallNoBody)
    is Binary -> MissingValue(Strings.apiCallBodyBinary(body.size.toString()))
    is NotStored ->
      MissingValue(
        body.size?.let { Strings.apiCallBodyNotStored(it.toString()) }
          ?: Strings.apiCallBodyNotStoredUnknown,
      )
    is ApiBodyContent.Text -> {
      if (body.truncated) {
        WarningBanner(
          modifier = Modifier.padding(bottom = Dimens.Large),
          text = Strings.apiCallBodyTruncated(MaxBodySize.toString(), body.size.toString()),
        )
      }
      // Revealed budget data can't be selected, so it can't be copied out
      if (body.copyable) SelectionContainer { BodyText(body.text) } else BodyText(body.text)
    }
  }
}

// Raw payload, like a log message, so it keeps its indentation lined up
@Composable
private fun BodyText(text: String) =
  Text(
    modifier =
      Modifier.horizontalScrollWithBar(rememberScrollState()).padding(bottom = Dimens.Large),
    text = text,
    style = typography.labelSmall,
    fontFamily = Monospace,
    softWrap = false,
  )

@Composable
private fun CopyableSection(
  label: String,
  copyText: String?,
  onAction: OnAction<ApiCallAction>,
  content: @Composable () -> Unit,
) = Column {
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = CenterVertically) {
    SectionLabel(label, Modifier.weight(1f).padding(top = Dimens.Large))
    if (copyText != null) {
      AktualIconButton(
        imageVector = AktualIcons.Copy,
        contentDescription = Strings.commonCopy,
        onClick = { onAction(CopyText(copyText)) },
      )
    }
  }
  CardColumn(modifier = Modifier.fillMaxWidth()) { content() }
}

@Composable
private fun MissingValue(text: String) =
  Text(text = text, style = typography.labelMedium, fontStyle = Italic, color = colors.textTertiary)

@Composable
private fun ApiCallExportSheet(
  call: ApiCallDetails,
  canShare: Boolean,
  onAction: OnAction<ApiCallAction>,
  onDismiss: () -> Unit,
) {
  AktualModalBottomSheet(onDismissRequest = onDismiss) {
    SheetPage(title = Strings.apiCallExportTitle) {
      Column(verticalArrangement = spacedBy(Dimens.Medium)) {
        if (canShare) {
          ExportTargetRow(
            icon = MaterialIcons.Share,
            text = Strings.commonShare,
            onClick = { onAction(ShareCall) },
          )
        }
        ExportTargetRow(
          icon = MaterialIcons.Save,
          text = Strings.commonSaveToFile,
          onClick = { onAction(SaveCall) },
        )
        ExportTargetRow(
          icon = AktualIcons.Copy,
          text = Strings.logsExportCopy,
          onClick = { onAction(CopyText(call.text)) },
        )
        ExportTargetRow(
          icon = AktualIcons.Code,
          text = Strings.apiCallCopyCurl,
          onClick = { onAction(CopyText(call.curl)) },
        )
      }
    }
  }
}

private fun ApiHeader.line() = "$name: $value"

private fun ApiBodyContent.size(): Bytes? =
  when (this) {
    Empty -> null
    is ApiBodyContent.Text -> size
    is Binary -> size
    is NotStored -> size
  }

private val MaxBodySize = ApiLogLimits.MAX_BODY_BYTES.bytes
private val LabelWidth = 96.dp

@PortraitPreview
@Composable
private fun PreviewApiCall(
  @PreviewParameter(ApiCallProvider::class) params: ColorParams<ApiCallState>,
) = PreviewWithColorParams(params) { ApiCallScaffold(state = this, canShare = true, onAction = {}) }

private val PreviewDetails =
  ApiCallDetails(
    id = ApiCallId(1),
    client = Actual,
    method = "POST",
    url = "https://actual.example.com/account/login",
    endpoint = "/account/login",
    time = LocalDateTime(2026, 12, 20, 14, 30, 12),
    duration = 184.milliseconds,
    outcome = Success,
    statusCode = 200,
    error = null,
    request =
      ApiMessageDetails(
        headers = persistentListOf(ApiHeader("Content-Type", "application/json")),
        contentType = "application/json",
        body =
          ApiBodyContent.Text(
            text =
              """
              {
                "loginMethod": "password",
                "password": "<redacted>"
              }
              """
                .trimIndent(),
            size = 56.bytes,
            truncated = false,
          ),
      ),
    response =
      ApiMessageDetails(
        headers = persistentListOf(),
        contentType = "application/octet-stream",
        body = ApiBodyContent.Binary(12_345.bytes),
      ),
    text = "",
    curl = "",
  )

private class ApiCallProvider :
  ColorParamsProvider<ApiCallState>(
    "Loaded" to ApiCallState.Loaded(PreviewDetails),
    "Failed" to
      ApiCallState.Loaded(
        PreviewDetails.copy(
          outcome = Failure,
          statusCode = null,
          error = ApiCallError("SocketTimeoutException", "Request timed out after 30000 ms"),
          response = null,
        ),
      ),
    "Missing" to Missing,
  )
