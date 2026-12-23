package aktual.app.ios

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

internal class IosViewModelStoreOwner : ViewModelStoreOwner {
  override val viewModelStore = ViewModelStore()
}
