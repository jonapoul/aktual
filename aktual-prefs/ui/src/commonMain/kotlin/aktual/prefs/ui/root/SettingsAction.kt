package aktual.prefs.ui.root

internal sealed interface SettingsAction

internal data object NavBack : SettingsAction

internal data object OpenSearch : SettingsAction

internal data object NavToThemeSettings : SettingsAction

internal data object NavToSystemUiSettings : SettingsAction

internal data object NavToSecuritySettings : SettingsAction

internal data object NavToTrustedCertificatesSettings : SettingsAction

internal data object NavToFormatSettings : SettingsAction

internal data object NavToTransactionSettings : SettingsAction

internal data object NavToAppIconSettings : SettingsAction

internal data object NavToAmountSettings : SettingsAction

internal data object NavToDateSettings : SettingsAction

internal data object NavToUpdateSettings : SettingsAction

internal data object NavToDiagnosticsSettings : SettingsAction

internal data object NavToAdvancedSettings : SettingsAction

internal data object NavToExperimentalSettings : SettingsAction
