package aktual.budget.db

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.number
import okio.Buffer
import okio.BufferedSink
import okio.ByteString
import okio.ByteString.Companion.encodeUtf8
import okio.Deflater
import okio.DeflaterSink
import okio.Sink
import okio.Source
import okio.Timeout
import okio.use

/**
 * Writes a zip file to [sink], since Okio can only read them. Call [finish] after the last entry.
 * Doesn't support ZIP64, so nothing can be over 4 GB.
 *
 * Format: https://pkware.cachefly.net/webdocs/casestudies/APPNOTE.TXT
 */
internal class ZipWriter(private val sink: BufferedSink, modified: LocalDateTime) {
  private val dosTime = dosTime(modified)
  private val dosDate = dosDate(modified)

  private val entries = mutableListOf<Entry>()
  private var offset = 0L

  private data class Entry(
    val name: ByteString,
    val offset: Long,
    val crc: Int,
    val compressedSize: Long,
    val size: Long,
  )

  fun write(name: String, contents: Source) {
    val nameBytes = name.encodeUtf8()
    val start = offset
    writeRecord {
      writeIntLe(LOCAL_HEADER)
      writeSharedHeader(crc = 0, compressedSize = 0L, size = 0L, nameBytes)
      write(nameBytes)
    }

    val compressed = CountingSink(sink)
    val crc = Crc32()
    var size = 0L
    DeflaterSink(compressed, Deflater(DEFAULT_COMPRESSION, NO_ZLIB_HEADER)).use { deflated ->
      val buffer = Buffer()
      while (true) {
        val count = contents.read(buffer, CHUNK_SIZE)
        if (count == -1L) break
        crc.update(buffer.snapshot())
        size += count
        deflated.write(buffer, count)
      }
    }
    offset += compressed.count

    val entry = Entry(nameBytes, start, crc.value, compressed.count, size)
    writeRecord {
      writeIntLe(DATA_DESCRIPTOR)
      writeIntLe(entry.crc)
      writeSize(entry.compressedSize)
      writeSize(entry.size)
    }
    entries += entry
  }

  fun finish() {
    val start = offset
    entries.forEach { entry ->
      writeRecord {
        writeIntLe(CENTRAL_HEADER)
        writeShortLe(VERSION)
        writeSharedHeader(entry.crc, entry.compressedSize, entry.size, entry.name)
        writeShortLe(0) // comment length
        writeShortLe(0) // disk number
        writeShortLe(0) // internal attributes
        writeIntLe(0) // external attributes
        writeSize(entry.offset)
        write(entry.name)
      }
    }

    val directorySize = offset - start
    writeRecord {
      writeIntLe(END_OF_DIRECTORY)
      writeShortLe(0) // this disk
      writeShortLe(0) // disk with the directory
      writeShortLe(entries.size) // entries on this disk
      writeShortLe(entries.size)
      writeSize(directorySize)
      writeSize(start)
      writeShortLe(0) // comment length
    }
  }

  // The part of the header that's the same next to each file and in the directory at the end
  private fun Buffer.writeSharedHeader(
    crc: Int,
    compressedSize: Long,
    size: Long,
    name: ByteString,
  ) {
    writeShortLe(VERSION)
    writeShortLe(FLAGS)
    writeShortLe(METHOD_DEFLATED)
    writeShortLe(dosTime)
    writeShortLe(dosDate)
    writeIntLe(crc)
    writeSize(compressedSize)
    writeSize(size)
    writeShortLe(name.size)
    writeShortLe(0) // extra field length
  }

  private fun Buffer.writeSize(size: Long) {
    check(size < MAX_SIZE) { "Too big for a zip file: $size bytes" }
    writeIntLe(size.toInt())
  }

  private fun writeRecord(block: Buffer.() -> Unit) {
    val record = Buffer().apply(block)
    offset += record.size
    sink.write(record, record.size)
  }

  // Closing this leaves the zip open for the next entry
  private class CountingSink(private val delegate: Sink) : Sink {
    var count = 0L
      private set

    override fun write(source: Buffer, byteCount: Long) {
      delegate.write(source, byteCount)
      count += byteCount
    }

    override fun flush() = Unit

    override fun timeout(): Timeout = delegate.timeout()

    override fun close() = Unit
  }

  private companion object {
    const val LOCAL_HEADER = 0x04034b50
    const val DATA_DESCRIPTOR = 0x08074b50
    const val CENTRAL_HEADER = 0x02014b50
    const val END_OF_DIRECTORY = 0x06054b50

    const val VERSION = 20 // 2.0, the first with deflate
    const val METHOD_DEFLATED = 8

    // Sizes come after the contents (bit 3), names are UTF-8 (bit 11)
    const val FLAGS = 0x0808

    const val DEFAULT_COMPRESSION = -1
    const val NO_ZLIB_HEADER = true
    const val CHUNK_SIZE = 8192L
    const val MAX_SIZE = 0xFFFF_FFFFL
  }
}

// Seconds are halved to fit in 5 bits
@Suppress("MagicNumber")
private fun dosTime(time: LocalDateTime): Int {
  val hours = time.hour shl 11
  val minutes = time.minute shl 5
  return hours or minutes or time.second / 2
}

@Suppress("MagicNumber")
private fun dosDate(date: LocalDateTime): Int {
  val years = date.year - 1980 shl 9
  val months = date.month.number shl 5
  return years or months or date.day
}
