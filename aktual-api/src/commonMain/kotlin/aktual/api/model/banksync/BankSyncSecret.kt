package aktual.api.model.banksync

import aktual.api.model.account.FailureReason

/**
 * A bank sync provider's credential, which the server keeps and only admins can set.
 *
 * See SecretName in packages/sync-server/src/services/secrets-service.ts
 */
enum class BankSyncSecret(val value: String) {
  GoCardlessSecretId("gocardless_secretId"),
  GoCardlessSecretKey("gocardless_secretKey"),
  SimpleFinToken("simplefin_token"),
  SimpleFinAccessKey("simplefin_accessKey"),
  PluggyAiClientId("pluggyai_clientId"),
  PluggyAiClientSecret("pluggyai_clientSecret"),
  PluggyAiItemIds("pluggyai_itemIds"),
  AkahuUserToken("akahu_userToken"),
  AkahuAppToken("akahu_appToken"),
  EnableBankingApplicationId("enablebanking_applicationId"),
  EnableBankingSecretKey("enablebanking_secretKey"),
}

sealed interface SecretResponse {
  value object Success : SecretResponse

  value class Failed(val reason: FailureReason?, val details: String?) : SecretResponse
}
