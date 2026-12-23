package aktual.logging

import platform.Foundation.NSLog
import platform.Foundation.NSString

// Shows up in Xcode's console and the Console app
class NSLogLogger(override val minPriority: LogPriority) : MinPriorityLogger {
  // Always a constant format, so a % in the message isn't read as a placeholder. A plain String
  // would be passed as a C string, which %s garbles outside ASCII
  @Suppress("CAST_NEVER_SUCCEEDS")
  override fun log(priority: LogPriority, tag: String, message: String) =
    NSLog("%@", "${priority.name.first()}/$tag: $message" as NSString)
}
