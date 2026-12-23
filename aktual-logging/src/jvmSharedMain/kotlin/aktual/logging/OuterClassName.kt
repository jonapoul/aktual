package aktual.logging

@PublishedApi
internal actual fun Any.outerClassName(): String =
  javaClass.name
    .substringBefore('$')
    .substringAfterLast('.')
    .removeSuffix("Kt")
    // Dynamic proxies are named like "jdk.proxy1.$Proxy12"
    .ifEmpty { javaClass.name }
