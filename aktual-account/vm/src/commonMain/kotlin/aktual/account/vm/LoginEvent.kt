package aktual.account.vm

import kotlin.jvm.JvmInline

sealed interface LoginEvent {
  data object Timeout : LoginEvent

  @JvmInline value class Redirect(val url: String) : LoginEvent
}
