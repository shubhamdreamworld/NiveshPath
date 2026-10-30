package com.biofield.investplanner.calc

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.time.temporal.ChronoField
import java.util.Locale

/**
 * Parses a simple, documented CSV of mutual-fund transactions (the user transcribes or exports it from a CAS).
 * Documented layout (header row, any order, case-insensitive):
 *   scheme | folio | isin | date | type | amount | units | nav
 * Tolerates CAMS/KFintech-style headers ("Scheme Name", "Transaction Date", "Transaction Type", "Price", "Unit Balance").
 * Malformed rows are skipped and counted. Pure Kotlin.
 */
object CasCsvParser {
    enum class TxnType { BUY, SELL, OTHER }

    data class Txn(
        val schemeName: String,
        val folio: String?,
        val isin: String?,
        val date: LocalDate,
        val type: TxnType,
        val rawType: String,
        val amount: Double,
        val units: Double,
        val nav: Double,
    )

    data class Result(val transactions: List<Txn>, val statementDate: LocalDate?, val skippedRows: Int, val errors: List<String>, val layout: String)

    private val dateFormats: List<DateTimeFormatter> = listOf(
        "dd-MMM-yyyy", "dd-MMM-yy", "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "dd MMM yyyy", "MM/dd/yyyy",
    ).map { p ->
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(p).toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.SMART)
    }

    fun parse(text: String): Result {
        // Excel and many exporters prefix UTF-8 files with a BOM; strip it so the first header/statement cell matches.
        val lines = text.removePrefix("\uFEFF").lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return Result(emptyList(), null, 0, listOf("Empty file"), "unknown")
        var statementDate: LocalDate? = null
        var headerIdx = -1
        for ((idx, line) in lines.withIndex()) {
            val low = line.lowercase()
            if (low.startsWith("statement date")) {
                statementDate = parseDate(line.substringAfter(':', line.substringAfter(',')).trim().trim('"'))
                continue
            }
            val cells = splitCsv(line).map { it.lowercase() }
            if (cells.any { it.contains("scheme") } && cells.any { it.contains("date") } && cells.any { it.contains("unit") }) { headerIdx = idx; break }
        }
        if (headerIdx < 0) return Result(emptyList(), statementDate, lines.size, listOf("No header row with scheme/date/units columns found"), "unknown")
        val header = splitCsv(lines[headerIdx]).map { it.lowercase().trim() }
        fun col(vararg keys: String): Int {
            for (k in keys) {
                val exact = header.indexOfFirst { it == k }
                if (exact >= 0) return exact
                val partial = header.indexOfFirst { it.contains(k) && !it.contains("date") }
                if (partial >= 0) return partial
            }
            return -1
        }
        val cScheme = col("scheme")
        val cFolio = col("folio")
        val cIsin = col("isin")
        val cDate = header.indexOfFirst { it.contains("date") && !it.contains("statement") }
        val cType = col("transaction type", "type", "description", "transaction")
        val cAmount = col("amount")
        val cUnits = header.indexOfFirst { it.contains("unit") && !it.contains("balance") }
        val cNav = col("nav", "price")
        val layout = when {
            header.any { it.contains("transaction type") } && header.any { it.contains("unit balance") } -> "rta-style"
            else -> "simple"
        }
        val txns = mutableListOf<Txn>()
        val errors = mutableListOf<String>()
        var skipped = 0
        var maxDate: LocalDate? = null
        for (i in headerIdx + 1 until lines.size) {
            val cells = splitCsv(lines[i])
            if (cells.size < 3) { skipped++; continue }
            fun cell(c: Int): String? = if (c in cells.indices) cells[c].trim().trim('"') else null
            val scheme = cell(cScheme)?.takeIf { it.isNotBlank() } ?: run { skipped++; errors += "Row ${i + 1}: missing scheme"; continue }
            val date = cell(cDate)?.let { parseDate(it) } ?: run { skipped++; errors += "Row ${i + 1}: bad date"; continue }
            val rawType = cell(cType) ?: ""
            val units = cell(cUnits)?.let { num(it) }
            val amount = cell(cAmount)?.let { num(it) }
            val nav = cell(cNav)?.let { num(it) }
            val type = classify(rawType, units, amount)
            val u = units ?: if (amount != null && nav != null && nav != 0.0) amount / nav else null
            val a = amount ?: if (units != null && nav != null) units * nav else null
            val n = nav ?: if (units != null && amount != null && units != 0.0) amount / units else null
            if (u == null || a == null || n == null || n <= 0) { skipped++; errors += "Row ${i + 1}: need two of amount/units/nav"; continue }
            txns += Txn(scheme, cell(cFolio)?.takeIf { it.isNotBlank() }, cell(cIsin)?.takeIf { it.isNotBlank() }, date, type, rawType, kotlin.math.abs(a), kotlin.math.abs(u), n)
            if (maxDate == null || date.isAfter(maxDate)) maxDate = date
        }
        return Result(txns, statementDate ?: maxDate, skipped, errors.take(50), layout)
    }

    private fun classify(raw: String, units: Double?, amount: Double?): TxnType {
        val t = raw.lowercase()
        return when {
            t.contains("redem") || t.contains("sell") || t.contains("switch out") || t.contains("switch-out") || t.contains("swp") -> TxnType.SELL
            t.contains("purchase") || t.contains("buy") || t.contains("sip") || t.contains("switch in") || t.contains("switch-in") || t.contains("stp in") || t.contains("reinvest") -> TxnType.BUY
            t.contains("dividend") || t.contains("idcw") || t.contains("stamp") || t.contains("tds") -> TxnType.OTHER
            (units ?: 0.0) < 0 || (amount ?: 0.0) < 0 -> TxnType.SELL
            t.isBlank() -> TxnType.BUY
            else -> TxnType.OTHER
        }
    }

    fun parseDate(s: String): LocalDate? {
        val t = s.trim().trim('"')
        for (f in dateFormats) {
            try { return LocalDate.parse(t, f) } catch (_: Exception) { }
        }
        // two-digit year variants like 12-Jan-24 handled above; try epoch-like yyyyMMdd
        return try {
            if (t.length == 8 && t.all { it.isDigit() }) LocalDate.of(t.substring(0, 4).toInt(), t.substring(4, 6).toInt(), t.substring(6, 8).toInt()) else null
        } catch (_: Exception) { null }
    }

    fun num(s: String): Double? {
        val cleaned = s.replace("₹", "").replace("Rs.", "", true).replace(",", "").replace("\"", "").trim()
        if (cleaned.isEmpty()) return null
        val neg = cleaned.startsWith("(") && cleaned.endsWith(")")
        val core = cleaned.trim('(', ')')
        return core.toDoubleOrNull()?.let { if (neg) -it else it }
    }

    /** RFC-4180-ish split handling quoted fields with commas and doubled quotes. */
    fun splitCsv(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') { sb.append('"'); i++ } else inQuotes = !inQuotes
                }
                (c == ',' || c == ';') && !inQuotes -> { out += sb.toString(); sb.setLength(0) }
                else -> sb.append(c)
            }
            i++
        }
        out += sb.toString()
        return out
    }
}
