@file:Suppress("MagicNumber") // Byte offsets and sizes from the DER format

package aktual.core.tls

import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant
import okio.ByteString
import okio.ByteString.Companion.toByteString

/**
 * Reads what the UI shows about a certificate out of its DER bytes, because iOS has no API for the
 * issuer's name, or for the expiry date before iOS 18. See RFC 5280 section 4.1. Throws
 * [IllegalArgumentException] if the bytes aren't a certificate.
 *
 * Unlike the JVM version, this doesn't check the signature before calling it self-signed.
 */
internal fun parseCertificate(der: ByteString): CertificateInfo {
  val fields = DerReader(der).children().first().children()
  // The version is optional, and the only field here with this tag
  val start = if (fields.first().tag == TAG_VERSION) 1 else 0
  // serial number, signature algorithm, issuer, validity, subject
  require(fields.size >= start + 5) { "Only ${fields.size} fields in certificate" }
  val issuer = fields[start + 2]
  val validity = fields[start + 3].children()
  require(validity.size == 2) { "Expected two dates, got ${validity.size}" }
  val subject = fields[start + 4]
  return CertificateInfo(
    fingerprint = CertificateFingerprint(der.sha256().hex().uppercase()),
    subject = subject.displayName(),
    issuer = issuer.displayName(),
    isSelfSigned = issuer.content == subject.content,
    expiresAt = validity[1].instant(),
  )
}

private data class DerElement(val tag: Int, val content: ByteString) {
  fun children(): List<DerElement> = DerReader(content).all()
}

private class DerReader(private val bytes: ByteString) {
  private var position = 0

  fun children(): List<DerElement> = all().first().children()

  fun all(): List<DerElement> = buildList {
    while (position < bytes.size) add(next())
    require(isNotEmpty()) { "Nothing to read" }
  }

  private fun next(): DerElement {
    val tag = byte()
    val length = length()
    require(length <= bytes.size - position) { "Element runs past the end" }
    val content = bytes.substring(position, position + length)
    position += length
    return DerElement(tag, content)
  }

  // Under 128 it's one byte. Otherwise the first byte says how many hold the length
  private fun length(): Int {
    val first = byte()
    if (first < 0x80) return first
    val count = first and 0x7F
    require(count in 1..3) { "Unsupported length of $count bytes" }
    return (1..count).fold(0) { length, _ -> length shl 8 or byte() }
  }

  private fun byte(): Int {
    require(position < bytes.size) { "Ran out of bytes" }
    return bytes[position++].toInt() and 0xFF
  }
}

// The common name if there is one, otherwise the whole name. The most specific part is last
private fun DerElement.displayName(): String {
  if (content.size == 0) return ""
  val parts =
    children()
      .flatMap { it.children() }
      .map { attribute ->
        val pair = attribute.children()
        require(pair.size == 2) { "Expected a type and value, got ${pair.size}" }
        pair[0].content to pair[1].text()
      }
      .asReversed()
  return parts.firstOrNull { it.first == COMMON_NAME }?.second
    ?: parts.joinToString(separator = ",") { [type, value] ->
      "${ATTRIBUTE_NAMES[type] ?: type.hex()}=$value"
    }
}

private fun DerElement.text(): String =
  if (tag == TAG_BMP_STRING) {
    // Two bytes per character
    (0 until content.size - 1 step 2).joinToString(separator = "") { i ->
      val high = content[i].toInt() and 0xFF
      val low = content[i + 1].toInt() and 0xFF
      (high * 256 + low).toChar().toString()
    }
  } else {
    content.utf8()
  }

private fun DerElement.instant(): Instant {
  val text = content.utf8()
  val year =
    when (tag) {
      // Two digits, where 50 and over are in the 1900s
      TAG_UTC_TIME -> text.digits(0, 2).let { if (it >= 50) 1900 + it else 2000 + it }
      TAG_GENERALIZED_TIME -> text.digits(0, 4)
      else -> throw IllegalArgumentException("Unexpected date tag $tag")
    }
  val rest = if (tag == TAG_UTC_TIME) 2 else 4
  require(text.length == rest + 11 && text.endsWith('Z')) { "Unexpected date $text" }
  return LocalDateTime(
      year = year,
      month = text.digits(rest, 2),
      day = text.digits(rest + 2, 2),
      hour = text.digits(rest + 4, 2),
      minute = text.digits(rest + 6, 2),
      second = text.digits(rest + 8, 2),
    )
    .toInstant(UtcOffset.ZERO)
}

private fun String.digits(start: Int, count: Int): Int {
  val digits = drop(start).take(count)
  return requireNotNull(digits.toIntOrNull()) { "Unexpected date $this" }
}

private const val TAG_VERSION = 0xA0
private const val TAG_UTC_TIME = 0x17
private const val TAG_GENERALIZED_TIME = 0x18
private const val TAG_BMP_STRING = 0x1E

// 2.5.4.x
private fun attribute(type: Int): ByteString = byteArrayOf(0x55, 0x04, type.toByte()).toByteString()

private val COMMON_NAME = attribute(3)
private val ATTRIBUTE_NAMES =
  mapOf(
    attribute(6) to "C",
    attribute(7) to "L",
    attribute(8) to "ST",
    attribute(10) to "O",
    attribute(11) to "OU",
  )
