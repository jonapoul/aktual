package aktual.core.nav

import aktual.core.model.ThemeId
import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable value object SettingsNavRoute : NavKey

@Serializable value object SearchSettingsNavRoute : NavKey

@Serializable value class ThemeSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable value class InspectThemeNavRoute(val id: ThemeId) : NavKey

@Serializable value class SearchThemeNavRoute(val id: ThemeId) : NavKey

@Serializable
value class SystemUiSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable
value class SecuritySettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable value class FormatSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable value class AppIconSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable value class AmountSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable value class BarSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable value class DialogSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable value class UpdateSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable value class DateSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable
value class TransactionSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable
value class AdvancedSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable
value class ExperimentalSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

@Serializable
value class TrustedCertificatesSettingsNavRoute(val highlight: SettingsHighlight? = null) : NavKey

// A setting to scroll to and flash on opening a settings page. group is the title of the card
// holding it, or null for a card or setting at the top level of the page
@Immutable @Serializable value class SettingsHighlight(val group: String?, val title: String)
