package aktual.account.vm

sealed interface LoginEvent {
  value object Timeout : LoginEvent

  @JvmInline value class Redirect(val url: String) : LoginEvent
}
