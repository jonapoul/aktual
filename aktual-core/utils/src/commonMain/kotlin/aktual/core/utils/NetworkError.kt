package aktual.core.utils

import kotlinx.io.IOException as KtorIOException
import okio.IOException as OkioIOException

/**
 * True for failed connections, dropped responses, timeouts and other I/O failures during a request.
 * Always use this instead of checking for an `IOException`: Ktor's and Okio's are the same class on
 * the JVM, but unrelated on native targets, so checking for one there misses the other.
 */
fun Throwable.isNetworkError(): Boolean = this is KtorIOException || this is OkioIOException
