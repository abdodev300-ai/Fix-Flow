package com.example.data.ora

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteStatement
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Strictly isolated SQLiteOpenHelper for Open Repair Alliance (CC BY-SA 4.0) data.
 * Uses its own database file (`open_repair_kb.db`) completely separated from Room's `fixflow_workshop.db`.
 */
class OraDatabaseHelper(private val context: Context) :
  SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

  companion object {
    const val DB_NAME = "open_repair_kb.db"
    const val DB_VERSION = 1

    private const val INSERT_EEE_SQL = """
      INSERT OR IGNORE INTO ora_eee_repairs (
        id, data_provider, country, partner_product_category,
        product_category, product_category_id, brand, brand_is_unknown,
        year_of_manufacture, year_anomaly_flag, product_age, age_anomaly_flag,
        repair_status, repair_barrier_if_end_of_life, group_identifier,
        event_date, problem, problem_is_missing, record_sha256
      ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
    """

    private const val INSERT_NON_EEE_SQL = """
      INSERT OR IGNORE INTO ora_non_eee_repairs (
        id, data_provider, country, partner_product_category,
        product_category, product_category_id, brand, brand_is_unknown,
        year_of_manufacture, year_anomaly_flag, product_age, age_anomaly_flag,
        repair_status, repair_barrier_if_end_of_life, group_identifier,
        event_date, problem, problem_is_missing, record_sha256
      ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
    """

    fun parseCsvLine(line: String): List<String> {
      val result = ArrayList<String>(16)
      val sb = StringBuilder()
      var inQuotes = false
      var i = 0
      while (i < line.length) {
        val c = line[i]
        if (inQuotes) {
          if (c == '"') {
            if (i + 1 < line.length && line[i + 1] == '"') {
              sb.append('"')
              i++
            } else {
              inQuotes = false
            }
          } else {
            sb.append(c)
          }
        } else {
          when (c) {
            '"' -> inQuotes = true
            ',' -> {
              result.add(sb.toString())
              sb.setLength(0)
            }
            else -> sb.append(c)
          }
        }
        i++
      }
      result.add(sb.toString())
      return result
    }
  }

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL(
      """
      CREATE TABLE IF NOT EXISTS ora_dataset_meta (
        id INTEGER PRIMARY KEY CHECK (id = 1),
        dataset_name TEXT NOT NULL,
        dataset_version TEXT NOT NULL,
        license_code TEXT NOT NULL,
        source_url TEXT NOT NULL,
        imported_eee_count INTEGER NOT NULL DEFAULT 0,
        imported_non_eee_count INTEGER NOT NULL DEFAULT 0,
        last_import_at TEXT NOT NULL DEFAULT ''
      )
      """.trimIndent(),
    )

    createRepairTable(db, "ora_eee_repairs")
    createRepairTable(db, "ora_non_eee_repairs")

    db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_eee_cat_status ON ora_eee_repairs(product_category, repair_status)")
    db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_eee_brand ON ora_eee_repairs(brand)")
    db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_eee_country ON ora_eee_repairs(country)")
    db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_eee_date ON ora_eee_repairs(event_date)")

    db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_noneee_cat_status ON ora_non_eee_repairs(product_category, repair_status)")
    db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_noneee_brand ON ora_non_eee_repairs(brand)")
    db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_noneee_country ON ora_non_eee_repairs(country)")
    db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_noneee_date ON ora_non_eee_repairs(event_date)")

    db.execSQL(
      """
      CREATE VIRTUAL TABLE IF NOT EXISTS ora_eee_repairs_fts USING fts4(
        content="ora_eee_repairs",
        product_category,
        partner_product_category,
        brand,
        country,
        repair_status,
        repair_barrier_if_end_of_life,
        problem,
        tokenize=unicode61
      )
      """.trimIndent(),
    )
    db.execSQL(
      """
      CREATE VIRTUAL TABLE IF NOT EXISTS ora_non_eee_repairs_fts USING fts4(
        content="ora_non_eee_repairs",
        product_category,
        partner_product_category,
        brand,
        country,
        repair_status,
        problem,
        tokenize=unicode61
      )
      """.trimIndent(),
    )
  }

  private fun createRepairTable(db: SQLiteDatabase, tableName: String) {
    db.execSQL(
      """
      CREATE TABLE IF NOT EXISTS $tableName (
        id TEXT PRIMARY KEY,
        data_provider TEXT NOT NULL,
        country TEXT NOT NULL,
        partner_product_category TEXT NOT NULL DEFAULT '',
        product_category TEXT NOT NULL,
        product_category_id INTEGER NOT NULL DEFAULT 0,
        brand TEXT NOT NULL DEFAULT '',
        brand_is_unknown INTEGER NOT NULL DEFAULT 0,
        year_of_manufacture TEXT NOT NULL DEFAULT '',
        year_anomaly_flag INTEGER NOT NULL DEFAULT 0,
        product_age TEXT NOT NULL DEFAULT '',
        age_anomaly_flag INTEGER NOT NULL DEFAULT 0,
        repair_status TEXT NOT NULL,
        repair_barrier_if_end_of_life TEXT NOT NULL DEFAULT '',
        group_identifier TEXT NOT NULL DEFAULT '',
        event_date TEXT NOT NULL,
        problem TEXT NOT NULL DEFAULT '',
        problem_is_missing INTEGER NOT NULL DEFAULT 0,
        record_sha256 TEXT NOT NULL
      )
      """.trimIndent(),
    )
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

  fun getStatus(): OraLocalDbStatus {
    val dbFile: File = context.getDatabasePath(DB_NAME)
    if (!dbFile.exists()) return OraLocalDbStatus()
    return runCatching {
      val db = readableDatabase
      val eee = countRows(db, "ora_eee_repairs")
      val neee = countRows(db, "ora_non_eee_repairs")
      var lastImport = ""
      db.rawQuery("SELECT last_import_at FROM ora_dataset_meta WHERE id = 1", null).use { c ->
        if (c.moveToFirst()) lastImport = c.getString(0) ?: ""
      }
      OraLocalDbStatus(
        localDbExists = true,
        localEeeCount = eee,
        localNonEeeCount = neee,
        lastImportAt = lastImport,
        localDbBytes = dbFile.length(),
      )
    }.getOrDefault(OraLocalDbStatus())
  }

  fun clearLocalOraData() {
    val db = writableDatabase
    db.beginTransaction()
    try {
      db.execSQL("DELETE FROM ora_eee_repairs")
      db.execSQL("DELETE FROM ora_non_eee_repairs")
      db.execSQL("DELETE FROM ora_eee_repairs_fts")
      db.execSQL("DELETE FROM ora_non_eee_repairs_fts")
      db.execSQL("DELETE FROM ora_dataset_meta")
      db.setTransactionSuccessful()
    } finally {
      db.endTransaction()
    }
  }

  private fun countRows(db: SQLiteDatabase, table: String): Int {
    db.rawQuery("SELECT COUNT(*) FROM $table", null).use { c ->
      return if (c.moveToFirst()) c.getInt(0) else 0
    }
  }

  /**
   * Streams an OpenRepairData_v0.3_*.zip package in bounded memory chunks.
   * Preserves all records (including missing/odd year/age flagged), prevents duplicate IDs,
   * and strictly isolates EEE from Non-EEE.
   */
  fun importOraZipStream(
    inputStream: InputStream,
    chunkSize: Int = 2500,
    onProgress: (eeeProcessed: Int, nonEeeProcessed: Int) -> Unit = { _, _ -> },
  ): OraImportResult {
    val startMs = System.currentTimeMillis()
    val db = writableDatabase

    var eeeProc = 0
    var eeeIns = 0
    var eeeSkip = 0
    var neeeProc = 0
    var neeeIns = 0
    var neeeSkip = 0
    var anomalies = 0
    var foundOraCsv = false

    ZipInputStream(inputStream.buffered(64 * 1024)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        val name = entry.name
        val isEee = name.endsWith("_eee.csv") && !name.contains("Product_Categories", ignoreCase = true)
        val isNonEee = name.endsWith("_non-eee.csv")

        if (isEee || isNonEee) {
          foundOraCsv = true
          val reader = BufferedReader(InputStreamReader(zis, Charsets.UTF_8), 64 * 1024)
          val headerLine = reader.readLine()?.removePrefix("\uFEFF")
          if (headerLine != null) {
            val cols = parseCsvLine(headerLine).map { it.trim() }
            require(cols.size >= 14 && cols[0] == "id" && cols[4] == "product_category" && cols[9] == "repair_status") {
              "Invalid ORDS CSV header in $name"
            }

            val sql = if (isEee) INSERT_EEE_SQL else INSERT_NON_EEE_SQL
            val batch = ArrayList<List<String>>(chunkSize)

            var pending = StringBuilder()
            var line = reader.readLine()
            while (line != null) {
              if (pending.isNotEmpty()) pending.append('\n')
              pending.append(line)
              if (isBalancedQuotes(pending)) {
                val parsed = parseCsvLine(pending.toString())
                pending.setLength(0)
                if (parsed.size >= 14 && parsed[0].isNotBlank()) {
                  batch.add(parsed)
                  if (batch.size >= chunkSize) {
                    val (ins, sk, anom) = flushChunk(db, sql, batch)
                    if (isEee) {
                      eeeProc += batch.size
                      eeeIns += ins
                      eeeSkip += sk
                    } else {
                      neeeProc += batch.size
                      neeeIns += ins
                      neeeSkip += sk
                    }
                    anomalies += anom
                    batch.clear()
                    onProgress(eeeProc, neeeProc)
                  }
                }
              }
              line = reader.readLine()
            }
            if (batch.isNotEmpty()) {
              val (ins, sk, anom) = flushChunk(db, sql, batch)
              if (isEee) {
                eeeProc += batch.size
                eeeIns += ins
                eeeSkip += sk
              } else {
                neeeProc += batch.size
                neeeIns += ins
                neeeSkip += sk
              }
              anomalies += anom
              batch.clear()
              onProgress(eeeProc, neeeProc)
            }
          }
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }

    require(foundOraCsv) { "No Open Repair Alliance EEE / Non-EEE CSV files found in ZIP archive." }

    db.beginTransaction()
    try {
      db.execSQL("INSERT INTO ora_eee_repairs_fts(ora_eee_repairs_fts) VALUES('rebuild')")
      db.execSQL("INSERT INTO ora_non_eee_repairs_fts(ora_non_eee_repairs_fts) VALUES('rebuild')")

      val totalEee = countRows(db, "ora_eee_repairs")
      val totalNonEee = countRows(db, "ora_non_eee_repairs")
      db.execSQL(
        """
        INSERT OR REPLACE INTO ora_dataset_meta (
          id, dataset_name, dataset_version, license_code, source_url,
          imported_eee_count, imported_non_eee_count, last_import_at
        ) VALUES (
          1, 'Open Repair Data v0.3', 'ORDS v0.3', 'CC-BY-SA-4.0',
          'https://openrepair.org/open-data/downloads/', ?, ?, strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
        )
        """.trimIndent(),
        arrayOf<Any>(totalEee, totalNonEee),
      )
      db.setTransactionSuccessful()
    } finally {
      db.endTransaction()
    }

    return OraImportResult(
      eeeProcessed = eeeProc,
      eeeInserted = eeeIns,
      eeeSkippedDuplicate = eeeSkip,
      nonEeeProcessed = neeeProc,
      nonEeeInserted = neeeIns,
      nonEeeSkippedDuplicate = neeeSkip,
      anomaliesFlagged = anomalies,
      elapsedMs = System.currentTimeMillis() - startMs,
    )
  }

  private fun isBalancedQuotes(sb: CharSequence): Boolean {
    var quotes = 0
    for (i in 0 until sb.length) {
      if (sb[i] == '"') quotes++
    }
    return quotes % 2 == 0
  }

  private fun flushChunk(
    db: SQLiteDatabase,
    insertSql: String,
    batch: List<List<String>>,
  ): Triple<Int, Int, Int> {
    var inserted = 0
    var skipped = 0
    var anomalies = 0
    val digest = MessageDigest.getInstance("SHA-256")
    db.beginTransaction()
    try {
      val stmt: SQLiteStatement = db.compileStatement(insertSql)
      for (r in batch) {
        val id = r[0].trim()
        val provider = r[1].trim()
        val country = r[2].trim()
        val partnerCat = r[3].trim()
        val prodCat = r[4].trim()
        val prodCatId = r[5].trim().toLongOrNull() ?: 0L
        val brand = r[6].trim()
        val brandUnknown = if (brand.isEmpty() || brand.equals("unknown", ignoreCase = true)) 1L else 0L

        val yom = r[7].trim()
        val yomInt = yom.toIntOrNull()
        val yomAnom = if (yom.isNotEmpty() && (yomInt == null || yomInt < 1900 || yomInt > 2026)) 1L else 0L

        val age = r[8].trim()
        val ageNum = age.toDoubleOrNull()
        val ageAnom = if (age.isNotEmpty() && (ageNum == null || ageNum < 0.0 || ageNum > 120.0)) 1L else 0L

        if (yomAnom == 1L || ageAnom == 1L) anomalies++

        val status = r[9].trim().ifEmpty { "Unknown" }
        val barrier = r[10].trim()
        val group = r[11].trim()
        val eventDate = r[12].trim()
        val problem = r[13].trim()
        val probMissing = if (problem.isEmpty()) 1L else 0L

        digest.reset()
        val hashBytes = digest.digest(r.take(14).joinToString("\u001f").toByteArray(Charsets.UTF_8))
        val shaHex = hashBytes.joinToString("") { "%02x".format(it) }

        stmt.clearBindings()
        stmt.bindString(1, id)
        stmt.bindString(2, provider)
        stmt.bindString(3, country)
        stmt.bindString(4, partnerCat)
        stmt.bindString(5, prodCat)
        stmt.bindLong(6, prodCatId)
        stmt.bindString(7, brand)
        stmt.bindLong(8, brandUnknown)
        stmt.bindString(9, yom)
        stmt.bindLong(10, yomAnom)
        stmt.bindString(11, age)
        stmt.bindLong(12, ageAnom)
        stmt.bindString(13, status)
        stmt.bindString(14, barrier)
        stmt.bindString(15, group)
        stmt.bindString(16, eventDate)
        stmt.bindString(17, problem)
        stmt.bindLong(18, probMissing)
        stmt.bindString(19, shaHex)

        val rowId = stmt.executeInsert()
        if (rowId == -1L) skipped++ else inserted++
      }
      stmt.close()
      db.setTransactionSuccessful()
    } finally {
      db.endTransaction()
    }
    return Triple(inserted, skipped, anomalies)
  }

  fun searchLocal(filter: OraSearchFilter): OraSearchResult? {
    val status = getStatus()
    val hasData = when (filter.scope) {
      OraScope.EEE -> status.localEeeCount > 0
      OraScope.NON_EEE -> status.localNonEeeCount > 0
    }
    if (!hasData) return null

    val db = readableDatabase
    val table = if (filter.scope == OraScope.EEE) "ora_eee_repairs" else "ora_non_eee_repairs"
    val ftsTable = if (filter.scope == OraScope.EEE) "ora_eee_repairs_fts" else "ora_non_eee_repairs_fts"

    val where = ArrayList<String>()
    val args = ArrayList<String>()

    val cleanTokens = filter.query.trim()
      .replace(Regex("[^\\p{L}\\p{N}_\\-\\s]+"), " ")
      .split(Regex("\\s+"))
      .filter { it.isNotBlank() }

    val fromSql = if (cleanTokens.isNotEmpty()) {
      where.add("$ftsTable MATCH ?")
      args.add(cleanTokens.joinToString(" ") { "$it*" })
      "FROM $ftsTable JOIN $table r ON r.rowid = $ftsTable.docid"
    } else {
      "FROM $table r"
    }

    filter.productCategory?.takeIf { it.isNotBlank() }?.let {
      where.add("r.product_category = ?")
      args.add(it)
    }
    filter.brand?.takeIf { it.isNotBlank() }?.let {
      where.add("LOWER(r.brand) = LOWER(?)")
      args.add(it.trim())
    }
    filter.country?.takeIf { it.isNotBlank() }?.let {
      where.add("UPPER(r.country) = UPPER(?)")
      args.add(it.trim())
    }
    filter.repairStatus?.takeIf { it.isNotBlank() }?.let {
      where.add("r.repair_status = ?")
      args.add(it)
    }
    filter.repairBarrier?.takeIf { it.isNotBlank() }?.let {
      where.add("r.repair_barrier_if_end_of_life = ?")
      args.add(it)
    }

    val whereClause = if (where.isEmpty()) "" else "WHERE ${where.joinToString(" AND ")}"
    val argsArr = args.toTypedArray()

    var totalMatched = 0
    var fixed = 0
    var repairable = 0
    var eol = 0
    var unknown = 0
    var unkBrand = 0
    var missingProb = 0

    db.rawQuery(
      """
      SELECT
        COUNT(*),
        SUM(CASE WHEN r.repair_status = 'Fixed' THEN 1 ELSE 0 END),
        SUM(CASE WHEN r.repair_status = 'Repairable' THEN 1 ELSE 0 END),
        SUM(CASE WHEN r.repair_status = 'End of life' THEN 1 ELSE 0 END),
        SUM(CASE WHEN r.repair_status = 'Unknown' THEN 1 ELSE 0 END),
        SUM(CASE WHEN r.brand_is_unknown = 1 THEN 1 ELSE 0 END),
        SUM(CASE WHEN r.problem_is_missing = 1 THEN 1 ELSE 0 END)
      $fromSql
      $whereClause
      """.trimIndent(),
      argsArr,
    ).use { c ->
      if (c.moveToFirst()) {
        totalMatched = c.getInt(0)
        fixed = c.getInt(1)
        repairable = c.getInt(2)
        eol = c.getInt(3)
        unknown = c.getInt(4)
        unkBrand = c.getInt(5)
        missingProb = c.getInt(6)
      }
    }

    val records = ArrayList<OraRepairRecord>()
    val limit = filter.limit.coerceIn(1, 100)
    db.rawQuery(
      """
      SELECT
        r.id, r.data_provider, r.country, r.partner_product_category,
        r.product_category, r.product_category_id, r.brand, r.brand_is_unknown,
        r.year_of_manufacture, r.year_anomaly_flag, r.product_age, r.age_anomaly_flag,
        r.repair_status, r.repair_barrier_if_end_of_life, r.event_date, r.problem
      $fromSql
      $whereClause
      ORDER BY r.event_date DESC
      LIMIT $limit
      """.trimIndent(),
      argsArr,
    ).use { c ->
      while (c.moveToNext()) {
        records.add(
          OraRepairRecord(
            id = c.getString(0),
            dataProvider = c.getString(1),
            country = c.getString(2),
            partnerProductCategory = c.getString(3),
            productCategory = c.getString(4),
            productCategoryId = c.getInt(5),
            fixflowCategoryCode = "",
            brand = c.getString(6),
            brandIsUnknown = c.getInt(7) == 1,
            yearOfManufacture = c.getString(8),
            yearAnomalyFlag = c.getInt(9) == 1,
            productAge = c.getString(10),
            ageAnomalyFlag = c.getInt(11) == 1,
            repairStatus = c.getString(12),
            repairBarrier = c.getString(13),
            eventDate = c.getString(14),
            problem = c.getString(15),
          ),
        )
      }
    }

    val scopeTotal = if (filter.scope == OraScope.EEE) status.localEeeCount else status.localNonEeeCount
    val fixedRate = if (totalMatched > 0) kotlin.math.round((fixed * 10000.0) / totalMatched) / 100.0 else 0.0
    val recRate = if (totalMatched > 0) kotlin.math.round(((fixed + repairable) * 10000.0) / totalMatched) / 100.0 else 0.0

    return OraSearchResult(
      scope = filter.scope,
      usingFullLocalSqlite = true,
      totalDatasetRowsInScope = scopeTotal,
      matchedCount = totalMatched,
      fixedCount = fixed,
      repairableCount = repairable,
      endOfLifeCount = eol,
      unknownCount = unknown,
      fixedRatePct = fixedRate,
      recoverableRatePct = recRate,
      unknownBrandCount = unkBrand,
      missingProblemCount = missingProb,
      records = records,
    )
  }
}
