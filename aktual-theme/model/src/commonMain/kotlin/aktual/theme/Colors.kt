package aktual.theme

import aktual.core.model.ThemeId
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
@Suppress("ComplexInterface")
sealed interface Colors {
  val id: ThemeId
  val isLight: Boolean

  val accent: Color
  val accentContrast: Color
  val accentHover: Color
  val accentText: Color
  val accentBorder: Color
  val accentSubtle: Color
  val accentSubtleText: Color

  val backgroundPage: Color
  val background: Color
  val backgroundRaised: Color
  val backgroundHover: Color
  val backgroundSelected: Color
  val border: Color
  val borderStrong: Color
  val text: Color
  val textSecondary: Color
  val textTertiary: Color

  val success: Color
  val warning: Color
  val error: Color
  val info: Color

  val pageBackground: Color
  val pageBackgroundTopLeft: Color
  val pageBackgroundBottomRight: Color
  val pageBackgroundLineTop: Color
  val pageBackgroundLineMid: Color
  val pageBackgroundLineBottom: Color
  val pageText: Color
  val pageTextLight: Color
  val pageTextSubdued: Color
  val pageTextDark: Color
  val pageTextPositive: Color
  val pageTextLink: Color
  val pageTextLinkLight: Color

  val cardBackground: Color
  val cardBorder: Color
  val cardShadow: Color

  val tableBackground: Color
  val tableRowBackgroundAlternate: Color
  val tableRowBackgroundHover: Color
  val tableText: Color
  val tableTextItemAdded: Color
  val tableTextLight: Color
  val tableTextSubdued: Color
  val tableTextSelected: Color
  val tableTextInactive: Color
  val tableHeaderText: Color
  val tableHeaderBackground: Color
  val tableBorder: Color
  val tableBorderSelected: Color
  val tableBorderHover: Color
  val tableBorderSeparator: Color
  val tableRowBackgroundHighlight: Color
  val tableRowBackgroundHighlightText: Color
  val tableRowHeaderBackground: Color
  val tableRowHeaderText: Color

  val numberPositive: Color
  val numberNegative: Color
  val numberNeutral: Color
  val budgetNumberNegative: Color
  val budgetNumberZero: Color
  val budgetNumberNeutral: Color
  val budgetNumberPositive: Color
  val templateNumberFunded: Color
  val templateNumberUnderFunded: Color
  val toBudgetPositive: Color
  val toBudgetZero: Color
  val toBudgetNegative: Color

  val settingsCardBackground: Color
  val settingsCardBorder: Color
  val settingsCardText: Color
  val settingsCardTextSubdued: Color
  val settingsNavItemAccentSelected: Color
  val settingsNavItemBackgroundHover: Color
  val settingsNavItemBackgroundSelected: Color
  val settingsNavItemText: Color
  val settingsNavItemTextSelected: Color

  val sidebarBackground: Color
  val sidebarItemBackgroundPending: Color
  val sidebarItemBackgroundPositive: Color
  val sidebarItemBackgroundFailed: Color
  val sidebarItemBackgroundHover: Color
  val sidebarItemAccentSelected: Color
  val sidebarItemBackgroundSelected: Color
  val sidebarItemText: Color
  val sidebarItemTextSubdued: Color
  val sidebarItemTextUpdated: Color
  val sidebarItemTextSelected: Color
  val sidebarBudgetName: Color
  val sidebarHeaderText: Color
  val sidebarTextSubdued: Color
  val sidebarTextMuted: Color
  val sidebarTextPositive: Color
  val sidebarTextFailed: Color
  val sidebarBackgroundFailedSubtle: Color
  val sidebarBorder: Color
  val sidebarControlBackground: Color
  val sidebarBrand: Color

  val sidebarRedesignBackground: Color
  val sidebarRedesignItemText: Color
  val sidebarRedesignItemBackgroundHover: Color
  val sidebarRedesignItemAccentSelected: Color
  val sidebarRedesignItemTextSelected: Color
  val sidebarRedesignItemBackgroundSelected: Color
  val sidebarRedesignItemBackgroundFailed: Color
  val sidebarRedesignHeaderText: Color
  val sidebarRedesignTextSubdued: Color
  val sidebarRedesignTextMuted: Color
  val sidebarRedesignRightBorder: Color

  val menuBackground: Color
  val menuItemBackgroundHover: Color
  val menuItemText: Color
  val menuItemTextHover: Color
  val menuItemTextSelected: Color
  val menuItemTextHeader: Color
  val menuBorder: Color
  val menuKeybindingText: Color
  val menuAutoCompleteBackground: Color
  val menuAutoCompleteBackgroundHover: Color
  val menuAutoCompleteText: Color
  val menuAutoCompleteTextHover: Color
  val menuAutoCompleteTextHeader: Color
  val menuAutoCompleteItemTextHover: Color
  val menuAutoCompleteItemText: Color

  val modalBackground: Color
  val modalBorder: Color
  val mobileHeaderBackground: Color
  val mobileHeaderText: Color
  val mobileHeaderTextSubdued: Color
  val mobileHeaderTextHover: Color
  val mobilePageBackground: Color
  val mobileNavBackground: Color
  val mobileNavItem: Color
  val mobileNavItemSelected: Color
  val mobileAccountText: Color
  val mobileTransactionSelected: Color

  // Mobile view themes (for the top bar)
  val mobileViewTheme: Color
  val mobileConfigServerViewTheme: Color

  val markdownNormal: Color
  val markdownDark: Color
  val markdownLight: Color

  // Button
  val buttonMenuText: Color
  val buttonMenuTextHover: Color
  val buttonMenuBackground: Color
  val buttonMenuBackgroundHover: Color
  val buttonMenuBorder: Color
  val buttonMenuSelectedText: Color
  val buttonMenuSelectedTextHover: Color
  val buttonMenuSelectedBackground: Color
  val buttonMenuSelectedBackgroundHover: Color
  val buttonMenuSelectedBorder: Color

  val buttonPrimaryText: Color
  val buttonPrimaryTextHover: Color
  val buttonPrimaryBackground: Color
  val buttonPrimaryBackgroundHover: Color
  val buttonPrimaryBorder: Color
  val buttonPrimaryShadow: Color
  val buttonPrimaryDisabledText: Color
  val buttonPrimaryDisabledBackground: Color
  val buttonPrimaryDisabledBorder: Color

  val buttonNormalText: Color
  val buttonNormalTextHover: Color
  val buttonNormalBackground: Color
  val buttonNormalBackgroundHover: Color
  val buttonNormalBorder: Color
  val buttonNormalShadow: Color
  val buttonNormalSelectedText: Color
  val buttonNormalSelectedBackground: Color
  val buttonNormalDisabledText: Color
  val buttonNormalDisabledBackground: Color
  val buttonNormalDisabledBorder: Color

  val calendarText: Color
  val calendarBackground: Color
  val calendarItemText: Color
  val calendarItemBackground: Color
  val calendarSelectedBackground: Color
  val calendarSelectedText: Color
  val calendarCellBackground: Color
  val datePickerRangeBackground: Color

  val buttonBareText: Color
  val buttonBareTextHover: Color
  val buttonBareBackground: Color
  val buttonBareBackgroundHover: Color
  val buttonBareBackgroundActive: Color
  val buttonBareDisabledText: Color
  val buttonBareDisabledBackground: Color

  val noticeBackground: Color
  val noticeBackgroundLight: Color
  val noticeText: Color
  val noticeTextLight: Color
  val noticeTextDark: Color
  val noticeTextMenu: Color
  val noticeBorder: Color
  val warningBackground: Color
  val warningText: Color
  val warningTextDark: Color
  val warningBorder: Color
  val errorBackground: Color
  val errorText: Color
  val errorTextDark: Color
  val errorTextDarker: Color
  val errorTextMenu: Color
  val errorBorder: Color
  val infoBackground: Color
  val infoText: Color
  val upcomingBackground: Color
  val upcomingText: Color

  val formLabelText: Color
  val formLabelBackground: Color
  val formInputBackground: Color
  val formInputBackgroundSelected: Color
  val formInputBackgroundSelection: Color
  val formInputBorder: Color
  val formInputBorderSelected: Color
  val formInputText: Color
  val formInputTextPlaceholder: Color
  val formInputTextPlaceholderSelected: Color
  val formInputTextReadOnlySelection: Color
  val formInputShadowSelected: Color
  val formInputTextHighlight: Color
  val checkboxText: Color
  val checkboxBackgroundSelected: Color
  val checkboxBorderSelected: Color
  val checkboxShadowSelected: Color
  val checkboxToggleBackground: Color
  val checkboxToggleBackgroundSelected: Color
  val checkboxToggleDisabled: Color

  val pillBackground: Color
  val pillBackgroundLight: Color
  val pillText: Color
  val pillTextHighlighted: Color
  val pillBorder: Color
  val pillBorderDark: Color
  val pillBackgroundSelected: Color
  val pillTextSelected: Color
  val pillBorderSelected: Color

  val reportsRed: Color
  val reportsBlue: Color
  val reportsGreen: Color
  val reportsGray: Color
  val reportsLabel: Color
  val reportsInnerLabel: Color
  val reportsNumberPositive: Color
  val reportsNumberNegative: Color
  val reportsNumberNeutral: Color
  val reportsChartFill: Color

  val noteTagBackground: Color
  val noteTagBackgroundHover: Color
  val noteTagText: Color

  val budgetCurrentMonth: Color
  val budgetOtherMonth: Color
  val budgetHeaderCurrentMonth: Color
  val budgetHeaderOtherMonth: Color

  val floatingActionBarBackground: Color
  val floatingActionBarBorder: Color
  val floatingActionBarText: Color

  val tooltipText: Color
  val tooltipBackground: Color
  val tooltipBorder: Color

  val overlayBackground: Color

  val chartQual1: Color
  val chartQual2: Color
  val chartQual3: Color
  val chartQual4: Color
  val chartQual5: Color
  val chartQual6: Color
  val chartQual7: Color
  val chartQual8: Color
  val chartQual9: Color

  companion object {
    val Fallback = LightColors
    val Defaults = setOf(LightColors, DarkColors, MidnightColors)
  }
}

// The built-in themes set the alternate row colour to the table background, so only some custom
// themes shade every other row
val Colors.hasAlternateRowColour: Boolean
  get() = tableRowBackgroundAlternate != tableBackground
