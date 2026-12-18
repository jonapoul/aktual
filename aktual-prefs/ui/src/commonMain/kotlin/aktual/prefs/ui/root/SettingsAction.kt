package aktual.prefs.ui.root

internal sealed interface SettingsAction

internal value object NavBack : SettingsAction

internal value object OpenSearch : SettingsAction

internal value object NavToThemeSettings : SettingsAction

internal value object NavToSystemUiSettings : SettingsAction

internal value object NavToSecuritySettings : SettingsAction

internal value object NavToTrustedCertificatesSettings : SettingsAction

internal value object NavToFormatSettings : SettingsAction

internal value object NavToTransactionSettings : SettingsAction

internal value object NavToAppIconSettings : SettingsAction

internal value object NavToAmountSettings : SettingsAction

internal value object NavToDateSettings : SettingsAction

internal value object NavToUpdateSettings : SettingsAction

internal value object NavToAdvancedSettings : SettingsAction

internal value object NavToExperimentalSettings : SettingsAction
