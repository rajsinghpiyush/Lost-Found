package com.android_ca3.lostandfoundv2.util

import com.android_ca3.lostandfoundv2.data.model.TimetableItem
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Calendar
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

object TimetableParser {

    /**
     * Demo data string with the required subjects:
     * CSE226, CSE339, CSE476, CSES001, INT315, PEVS10
     */
    val DEMO_TABLE_TSV = """
Day	Subject	Classroom	Start Time	End Time	Belongings
Monday	CSE226	Room 34-601	09:00 AM	10:00 AM	Bag, Laptop, Charger, Notebook
Monday	CSE339	Room 33-202	11:00 AM	12:00 PM	Bag, Books, Notes, Pen Box
Tuesday	CSE476	Room 34-502	10:00 AM	11:00 AM	Bag, Water Bottle, Keys, Laptop
Wednesday	CSES001	Lab 3	02:00 PM	04:00 PM	Bag, Laptop, Mouse, ID Card, Notebook
Thursday	INT315	Room 38-301	01:00 PM	02:00 PM	Bag, Water Bottle, Books, Keys
Friday	PEVS10	Room 36-104	09:00 AM	10:00 AM	Bag, ID Card, Notebook, Glasses
""".trimIndent()

    val DEMO_TABLE_CSV = """
Day,Subject,Classroom,Start Time,End Time,Belongings
Monday,CSE226,Room 34-601,09:00 AM,10:00 AM,Bag; Laptop; Charger; Notebook
Monday,CSE339,Room 33-202,11:00 AM,12:00 PM,Bag; Books; Notes; Pen Box
Tuesday,CSE476,Room 34-502,10:00 AM,11:00 AM,Bag; Water Bottle; Keys; Laptop
Wednesday,CSES001,Lab 3,02:00 PM,04:00 PM,Bag; Laptop; Mouse; ID Card; Notebook
Thursday,INT315,Room 38-301,01:00 PM,02:00 PM,Bag; Water Bottle; Books; Keys
Friday,PEVS10,Room 36-104,09:00 AM,10:00 AM,Bag; ID Card; Notebook; Glasses
""".trimIndent()

    /**
     * Returns pre-built TimetableItem objects for the demo subjects.
     */
    fun getDemoTimetableItems(): List<TimetableItem> {
        return parseTableText(DEMO_TABLE_TSV)
    }

    /**
     * Parses raw table text copied from Excel (tab-separated), CSV (comma-separated),
     * pipe-separated markdown, or extracted from a PDF.
     */
    fun parseTableText(rawText: String): List<TimetableItem> {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (lines.isEmpty()) return emptyList()

        val results = mutableListOf<TimetableItem>()

        for (line in lines) {
            // Skip markdown separator lines like |---|---|
            if (line.matches(Regex("^[|\\-\\s:]+$"))) continue

            // Determine delimiter: tab, pipe, comma, or semicolon
            val cols = splitColumns(line)
            if (cols.size < 2) continue

            // Check if this is a header line (e.g. "Day", "Subject", "Class")
            val firstColLower = cols[0].lowercase()
            val secondColLower = cols.getOrNull(1)?.lowercase() ?: ""
            if (firstColLower.contains("day") ||
                secondColLower.contains("subject") ||
                firstColLower.contains("subject") ||
                secondColLower.contains("course")
            ) {
                continue
            }

            // Expected formats:
            // 1. Day, Subject, Classroom, StartTime, EndTime, Belongings
            // 2. Subject, Classroom, Day, StartTime, EndTime, Belongings
            // 3. Day, Subject, StartTime, EndTime, Classroom, Belongings
            val parsed = parseRow(cols)
            if (parsed != null) {
                results.add(parsed)
            }
        }

        return results
    }

    private fun splitColumns(line: String): List<String> {
        return when {
            line.contains("\t") -> line.split("\t")
            line.contains("|") -> line.split("|").filter { it.isNotBlank() }
            line.contains(";") -> line.split(";")
            line.contains(",") -> splitCsvLine(line)
            else -> line.split(Regex("\\s{2,}")) // 2 or more spaces
        }.map { it.trim().trim('"', '\'') }
    }

    private fun splitCsvLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var insideQuotes = false

        for (ch in line) {
            when {
                ch == '"' -> insideQuotes = !insideQuotes
                ch == ',' && !insideQuotes -> {
                    tokens.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        tokens.add(sb.toString().trim())
        return tokens
    }

    private fun parseRow(cols: List<String>): TimetableItem? {
        if (cols.size < 2) return null

        var dayOfWeek = 2 // Default Monday
        var subject = ""
        var classroom = ""
        var startHour = 9
        var startMinute = 0
        var endHour = 10
        var endMinute = 0
        var belongings = listOf("Bag", "Bottle", "Books", "Keys")

        // Look for Day in columns
        var dayFoundIndex = -1
        for (i in cols.indices) {
            val d = parseDayOfWeek(cols[i])
            if (d != null) {
                dayOfWeek = d
                dayFoundIndex = i
                break
            }
        }

        // Look for time columns
        val timeIndices = mutableListOf<Pair<Int, Pair<Int, Int>>>() // colIndex -> (hour, minute)
        for (i in cols.indices) {
            if (i == dayFoundIndex) continue
            // Check for combined range: "09:00 AM - 10:00 AM" or "9:00-10:00"
            val combined = parseTimeRange(cols[i])
            if (combined != null) {
                startHour = combined.first.first
                startMinute = combined.first.second
                endHour = combined.second.first
                endMinute = combined.second.second
                timeIndices.add(i to combined.first)
                timeIndices.add(i to combined.second)
                break
            }
            val single = parseTime(cols[i])
            if (single != null) {
                timeIndices.add(i to single)
            }
        }

        if (timeIndices.size >= 2) {
            startHour = timeIndices[0].second.first
            startMinute = timeIndices[0].second.second
            endHour = timeIndices[1].second.first
            endMinute = timeIndices[1].second.second
        } else if (timeIndices.size == 1) {
            startHour = timeIndices[0].second.first
            startMinute = timeIndices[0].second.second
            endHour = (startHour + 1) % 24
            endMinute = startMinute
        }

        val usedIndices = mutableSetOf<Int>()
        if (dayFoundIndex != -1) usedIndices.add(dayFoundIndex)
        timeIndices.forEach { usedIndices.add(it.first) }

        // Remaining columns are Subject, Classroom, Belongings
        val remaining = cols.indices.filter { it !in usedIndices }.map { cols[it] }

        if (remaining.isNotEmpty()) {
            subject = remaining[0]
        }
        if (remaining.size >= 2) {
            // Check if second remaining is classroom or belongings
            if (looksLikeBelongings(remaining[1]) && remaining.size == 2) {
                belongings = parseBelongings(remaining[1])
            } else {
                classroom = remaining[1]
            }
        }
        if (remaining.size >= 3) {
            belongings = parseBelongings(remaining[2])
        }

        if (subject.isBlank()) return null

        return TimetableItem(
            id = "",
            userId = "",
            subject = subject,
            classroom = classroom,
            dayOfWeek = dayOfWeek,
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            belongings = belongings.ifEmpty { listOf("Bag", "Bottle", "Books", "Keys") },
            notifyOnEnd = true,
            notifyOnStart = true,
            isActive = true
        )
    }

    private fun looksLikeBelongings(str: String): Boolean {
        val lower = str.lowercase()
        return lower.contains("bag") || lower.contains("bottle") ||
                lower.contains("book") || lower.contains("key") ||
                lower.contains("laptop") || lower.contains(";") ||
                lower.contains(",")
    }

    private fun parseBelongings(str: String): List<String> {
        val delimiters = if (str.contains(";")) ";" else ","
        val list = str.split(delimiters)
            .map { it.trim().trim('"', '\'') }
            .filter { it.isNotBlank() }
        return list.ifEmpty { listOf("Bag", "Bottle", "Books", "Keys") }
    }

    fun parseDayOfWeek(str: String): Int? {
        val clean = str.trim().lowercase()
        return when {
            clean.startsWith("mon") || clean == "1" -> Calendar.MONDAY
            clean.startsWith("tue") || clean == "2" -> Calendar.TUESDAY
            clean.startsWith("wed") || clean == "3" -> Calendar.WEDNESDAY
            clean.startsWith("thu") || clean == "4" -> Calendar.THURSDAY
            clean.startsWith("fri") || clean == "5" -> Calendar.FRIDAY
            clean.startsWith("sat") || clean == "6" -> Calendar.SATURDAY
            clean.startsWith("sun") || clean == "7" || clean == "0" -> Calendar.SUNDAY
            else -> null
        }
    }

    /**
     * Parses time strings like "09:00 AM", "9:00am", "14:30", "9 AM", "9"
     */
    fun parseTime(str: String): Pair<Int, Int>? {
        val clean = str.trim().uppercase()
        val regex = Regex("""^(\d{1,2})(?::(\d{2}))?\s*(AM|PM)?$""")
        val match = regex.find(clean) ?: return null

        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val amPm = match.groupValues.getOrNull(3)

        if (amPm == "PM" && hour < 12) hour += 12
        if (amPm == "AM" && hour == 12) hour = 0

        if (hour in 0..23 && minute in 0..59) {
            return hour to minute
        }
        return null
    }

    /**
     * Parses combined range e.g. "09:00 AM - 10:00 AM" or "9:00-10:00"
     */
    fun parseTimeRange(str: String): Pair<Pair<Int, Int>, Pair<Int, Int>>? {
        val parts = str.split(Regex("""\s*[-–—to]+\s*""", RegexOption.IGNORE_CASE))
        if (parts.size == 2) {
            val start = parseTime(parts[0])
            val end = parseTime(parts[1])
            if (start != null && end != null) {
                return start to end
            }
        }
        return null
    }

    // ============================================================
    // PDF Text Extraction (Pure Kotlin - No heavy dependencies)
    // ============================================================

    /**
     * Extracts text from a PDF InputStream.
     * Decodes uncompressed and FlateDecode streams to extract text tokens.
     */
    fun extractTextFromPdf(inputStream: InputStream): String {
        val bytes = inputStream.readBytes()
        val sb = StringBuilder()

        try {
            // Find all stream ... endstream blocks in PDF
            var index = 0
            val streamMarker = "stream".toByteArray(Charsets.ISO_8859_1)
            val endstreamMarker = "endstream".toByteArray(Charsets.ISO_8859_1)

            while (index < bytes.size) {
                val streamStart = indexOfBytes(bytes, streamMarker, index)
                if (streamStart == -1) break

                var dataStart = streamStart + streamMarker.size
                // Skip CRLF
                if (dataStart < bytes.size && bytes[dataStart] == '\r'.code.toByte()) dataStart++
                if (dataStart < bytes.size && bytes[dataStart] == '\n'.code.toByte()) dataStart++

                val streamEnd = indexOfBytes(bytes, endstreamMarker, dataStart)
                if (streamEnd == -1) break

                val streamLength = streamEnd - dataStart
                if (streamLength > 0) {
                    val streamBytes = bytes.copyOfRange(dataStart, streamEnd)
                    val decompressed = tryDecompressFlate(streamBytes) ?: streamBytes
                    val streamText = extractTextFromStream(decompressed)
                    if (streamText.isNotBlank()) {
                        sb.append(streamText).append("\n")
                    }
                }

                index = streamEnd + endstreamMarker.size
            }
        } catch (_: Exception) {
        }

        // If stream parsing yielded very little, attempt ASCII string scan
        if (sb.length < 20) {
            val raw = String(bytes, Charsets.ISO_8859_1)
            val literalRegex = Regex("""\(([^()]{2,100})\)\s*Tj""")
            for (match in literalRegex.findAll(raw)) {
                sb.append(match.groupValues[1]).append(" ")
            }
        }

        return sb.toString().trim()
    }

    private fun tryDecompressFlate(data: ByteArray): ByteArray? {
        return try {
            val inflater = Inflater(false)
            val iis = InflaterInputStream(ByteArrayInputStream(data), inflater)
            val baos = ByteArrayOutputStream()
            val buffer = ByteArray(1024)
            var len: Int
            while (iis.read(buffer).also { len = it } > 0) {
                baos.write(buffer, 0, len)
            }
            baos.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTextFromStream(data: ByteArray): String {
        val text = String(data, Charsets.ISO_8859_1)
        val sb = StringBuilder()

        // 1. Match (text) Tj
        val tjRegex = Regex("""\(((?:\\\(|\\\)|[^()])*)\)\s*Tj""")
        for (m in tjRegex.findAll(text)) {
            val decoded = unescapePdfString(m.groupValues[1])
            sb.append(decoded).append("\t")
        }

        // 2. Match [(text) -20 (more)] TJ
        val arrayTjRegex = Regex("""\[((?:[^\]])*)\]\s*TJ""")
        for (m in arrayTjRegex.findAll(text)) {
            val inner = m.groupValues[1]
            val subStrings = Regex("""\(((?:\\\(|\\\)|[^()])*)\)""").findAll(inner)
            for (sub in subStrings) {
                sb.append(unescapePdfString(sub.groupValues[1]))
            }
            sb.append("\t")
        }

        // Detect new lines (T*, ', ")
        val lines = sb.toString().split(Regex("""[\r\n]+"""))
            .filter { it.isNotBlank() }
            .joinToString("\n")

        return lines
    }

    private fun unescapePdfString(str: String): String {
        return str.replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\\", "\\")
    }

    private fun indexOfBytes(source: ByteArray, target: ByteArray, fromIndex: Int): Int {
        if (target.isEmpty() || fromIndex >= source.size) return -1
        outer@ for (i in fromIndex..(source.size - target.size)) {
            for (j in target.indices) {
                if (source[i + j] != target[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
