package aktual.core.ui

import aktual.budget.model.Amount
import aktual.budget.model.Currency
import aktual.budget.model.CurrencyConfig
import aktual.budget.model.CurrencySymbolPosition
import aktual.budget.model.DateFormat
import aktual.budget.model.NumberFormat
import aktual.budget.model.NumberFormatConfig
import aktual.core.l10n.Res
import aktual.core.l10n.redacted_script
import aktual.core.model.DistanceUnit
import aktual.core.model.RowActions
import aktual.theme.BottomBarThemeAttrs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.util.fastForEach
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.format.DateTimeFormat
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.Font

val LocalPrivacyEnabled = compositionLocalOf { false }

// The colour of the surface content is drawn on, or null for the page background
val LocalSurfaceColor = compositionLocalOf<Color?> { null }

@Composable
fun ProvideSurfaceColor(color: Color, content: @Composable () -> Unit) =
  CompositionLocalProvider(LocalSurfaceColor provides color, content = content)

// Opens the budget nav drawer, or null when the current layout has no drawer
val LocalNavDrawerOpener = compositionLocalOf<(() -> Unit)?> { null }

// Pops the budget nav stack the screen is in, or null when the screen is that stack's root
val LocalNavBack = compositionLocalOf<(() -> Unit)?> { null }

// Content drawn at the app root, above the bottom status bar. Later content is drawn on top
@Stable
class RootOverlay {
  private val contents = mutableStateListOf<@Composable () -> Unit>()

  fun add(content: @Composable () -> Unit) {
    contents.add(content)
  }

  fun remove(content: @Composable () -> Unit) {
    contents.remove(content)
  }

  @Composable fun Content() = contents.fastForEach { it() }
}

val LocalRootOverlay =
  staticCompositionLocalOf<RootOverlay> { error("No RootOverlay value provided") }

// Draws content in the root overlay for as long as the caller stays composed
@Composable
fun RootOverlayContent(content: @Composable () -> Unit) {
  val overlay = LocalRootOverlay.current
  val latestContent by rememberUpdatedState(content)
  DisposableEffect(overlay) {
    val entry: @Composable () -> Unit = { latestContent() }
    overlay.add(entry)
    onDispose { overlay.remove(entry) }
  }
}

internal val DefaultBottomBarThemeAttrs =
  BottomBarThemeAttrs(
    shouldHazeOnRootLevel = true,
    background = { cardBackground },
    foreground = { pageText },
  )

@Stable
class BottomBarThemeAttrsStack {
  private val overrides = mutableStateListOf<BottomBarThemeAttrs>()

  val current: BottomBarThemeAttrs by computedStateOf {
    overrides.lastOrNull() ?: DefaultBottomBarThemeAttrs
  }

  fun push(attrs: BottomBarThemeAttrs) {
    overrides.add(attrs)
  }

  fun pop(attrs: BottomBarThemeAttrs) {
    // remove from the top so nested push/pop pairs stay LIFO even when the same attrs
    // instance is pushed multiple times
    val index = overrides.lastIndexOf(attrs)
    if (index >= 0) overrides.removeAt(index)
  }
}

val LocalBottomBarThemeAttrs =
  staticCompositionLocalOf<BottomBarThemeAttrsStack> {
    error("No BottomBarThemeAttrsStack value provided")
  }

val LocalDateFormat = compositionLocalOf<DateFormat> { error("No DateFormat value provided") }

val LocalDateFormatter =
  compositionLocalOf<DateTimeFormat<LocalDate>> { error("No LocalDateFormat value provided") }

@Stable
@Composable
@ReadOnlyComposable
fun LocalDate.formatted(formatter: DateTimeFormat<LocalDate> = LocalDateFormatter.current): String =
  formatter.format(this)

val LocalTimeZone = staticCompositionLocalOf { TimeZoneContext.System.currentTimeZone() }

@Stable
@Composable
@ReadOnlyComposable
fun Instant.localDate(timeZone: TimeZone = LocalTimeZone.current): LocalDate =
  toLocalDateTime(timeZone).date

val LocalNumberFormatConfig =
  compositionLocalOf<NumberFormatConfig> { error("No NumberFormatConfig value provided") }

val LocalDistanceUnit = compositionLocalOf { DistanceUnit.Default }

// Not RowActions.Default, so previews and README screenshots show the same thing on any platform
val LocalRowActions = compositionLocalOf { RowActions.Swipe }

val LocalCurrencyConfig =
  compositionLocalOf<CurrencyConfig> { error("No CurrencyConfig value provided") }

val LocalHazeState = compositionLocalOf<HazeState> { error("No HazeState value provided") }

val LocalHazeConfig = compositionLocalOf<HazeConfig> { error("No HazeConfig value provided") }

val LocalDialogBlurState = compositionLocalOf { DialogBlurState() }

/**
 * Tracks how many dialogs are currently showing, so the background blur can animate accordingly.
 */
@Stable
class DialogBlurState {
  var activeDialogCount by mutableIntStateOf(0)
    internal set

  val isActive: Boolean
    get() = activeDialogCount > 0

  // Bounds (in root coordinates) that should be punched out of the blur overlay.
  // Keyed by an identity token so multiple simultaneous anchors don't collide.
  internal val excludedFromBlur = mutableStateMapOf<Any, Rect>()
}

@Composable
@ReadOnlyComposable
fun Amount.formattedString(
  numberFormatConfig: NumberFormatConfig = LocalNumberFormatConfig.current,
  currencyConfig: CurrencyConfig = LocalCurrencyConfig.current,
  includeSign: Boolean = false,
  isPrivacyEnabled: Boolean = LocalPrivacyEnabled.current,
): String = toString(numberFormatConfig, currencyConfig, includeSign, isPrivacyEnabled)

// Same as formattedString, but draws the privacy mask as a scribble
@Composable
fun Amount.formattedText(
  numberFormatConfig: NumberFormatConfig = LocalNumberFormatConfig.current,
  currencyConfig: CurrencyConfig = LocalCurrencyConfig.current,
  includeSign: Boolean = false,
  isPrivacyEnabled: Boolean = LocalPrivacyEnabled.current,
): AnnotatedString =
  toString(numberFormatConfig, currencyConfig, includeSign, isPrivacyEnabled).redacted()

// Draws any privacy masks in the string as a scribble
@Composable fun String.redacted(): AnnotatedString = AnnotatedString(this).redacted()

@Composable
fun AnnotatedString.redacted(): AnnotatedString {
  if (Amount.PRIVACY_MASK !in text) return this
  return redacted(redactedFontFamily())
}

// For text built outside of composition, like chart axis labels
fun AnnotatedString.redacted(fontFamily: FontFamily): AnnotatedString {
  if (Amount.PRIVACY_MASK !in text) return this
  val style = SpanStyle(fontFamily = fontFamily)
  val masks =
    Regex.fromLiteral(Amount.PRIVACY_MASK).findAll(text).map { match ->
      AnnotatedString.Range(style, match.range.first, match.range.last + 1)
    }
  return AnnotatedString(
    text = text.replace(Amount.PRIVACY_MASK, REDACTED_MASK),
    annotations = spanStyles + paragraphStyles + getLinkAnnotations(0, length) + masks,
  )
}

@Composable
fun redactedFontFamily(): FontFamily {
  val font = Font(Res.font.redacted_script)
  return remember(font) { FontFamily(font) }
}

// The font only has scribbles for letters and digits. Same length as the mask it replaces, so
// existing spans still line up
const val REDACTED_MASK = "redac"

@Composable
fun WithCompositionLocals(
  isPrivacyEnabled: Boolean = false,
  format: NumberFormat = Default,
  hideFraction: Boolean = false,
  currency: Currency = Default,
  currencyPosition: CurrencySymbolPosition = Default,
  addCurrencySpace: Boolean = true,
  dateFormat: DateFormat = Default,
  distanceUnit: DistanceUnit = Default,
  rowActions: RowActions = Swipe,
  hazeState: HazeState = rememberHazeState(),
  hazeConfig: HazeConfig = remember { HazeConfig() },
  dialogBlurState: DialogBlurState = remember { DialogBlurState() },
  bottomBarThemeAttrs: BottomBarThemeAttrsStack = remember { BottomBarThemeAttrsStack() },
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(
    LocalDateFormat provides dateFormat,
    LocalDateFormatter provides dateFormat.formatter(),
    LocalNumberFormatConfig provides NumberFormatConfig(format, hideFraction),
    LocalCurrencyConfig provides CurrencyConfig(currency, currencyPosition, addCurrencySpace),
    LocalPrivacyEnabled provides isPrivacyEnabled,
    LocalDistanceUnit provides distanceUnit,
    LocalRowActions provides rowActions,
    LocalHazeState provides hazeState,
    LocalHazeConfig provides hazeConfig,
    LocalDialogBlurState provides dialogBlurState,
    LocalBottomBarThemeAttrs provides bottomBarThemeAttrs,
    content = content,
  )
}
