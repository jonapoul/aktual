package aktual.core.model

enum class PingState {
  Unknown,
  Failure,
  Success,
}

class PingStateHolder : StateHolder<PingState>(initialState = Unknown)
