package com.example.security

import com.example.data.local.AuditLogEntity

data class ChainedAuditRecord(
  val index: Int,
  val entryId: String,
  val timestampMillis: Long,
  val prevHash: String,
  val entryHash: String,
  val canonicalPayload: String,
)

sealed interface ChainVerificationResult {
  data class Valid(
    val checkedCount: Int,
    val headHash: String,
    val merkleRoot: String,
  ) : ChainVerificationResult

  data class Tampered(
    val brokenIndex: Int,
    val entryId: String,
    val reason: String,
    val expectedHash: String,
    val actualHash: String,
  ) : ChainVerificationResult
}

object AuditHashChain {

  const val GENESIS_HASH: String = DeterministicMerkleDigest.GENESIS_HASH

  fun canonicalPayload(entry: AuditLogEntity): String = buildString {
    append(entry.id).append('|')
    append(entry.tenantId).append('|')
    append(entry.branchId).append('|')
    append(entry.actorUserId).append('|')
    append(entry.actorRole).append('|')
    append(entry.action).append('|')
    append(entry.targetType).append('|')
    append(entry.targetId).append('|')
    append(entry.severity).append('|')
    append(entry.timestampMillis).append('|')
    append(entry.summary.replace("\n", "\\n")).append('|')
    append(entry.metadataJson.replace("\n", "\\n"))
  }

  fun hashEntry(prevHash: String, canonicalPayload: String): String =
    sha256Hex("$prevHash|$canonicalPayload")

  fun seal(entities: List<AuditLogEntity>): List<ChainedAuditRecord> {
    if (entities.isEmpty()) return emptyList()
    val ordered = entities.sortedWith(compareBy<AuditLogEntity> { it.timestampMillis }.thenBy { it.id })
    val result = ArrayList<ChainedAuditRecord>(ordered.size)
    var prev = GENESIS_HASH
    ordered.forEachIndexed { idx, entity ->
      val payload = canonicalPayload(entity)
      val hash = hashEntry(prev, payload)
      result.add(
        ChainedAuditRecord(
          index = idx,
          entryId = entity.id,
          timestampMillis = entity.timestampMillis,
          prevHash = prev,
          entryHash = hash,
          canonicalPayload = payload,
        ),
      )
      prev = hash
    }
    return result
  }

  fun verifyChain(records: List<ChainedAuditRecord>): ChainVerificationResult {
    if (records.isEmpty()) {
      return ChainVerificationResult.Valid(
        checkedCount = 0,
        headHash = GENESIS_HASH,
        merkleRoot = GENESIS_HASH,
      )
    }
    var expectedPrev = GENESIS_HASH
    records.forEachIndexed { idx, rec ->
      if (!DeterministicMerkleDigest.constantTimeEquals(rec.prevHash, expectedPrev)) {
        return ChainVerificationResult.Tampered(
          brokenIndex = idx,
          entryId = rec.entryId,
          reason = "prevHash link mismatch",
          expectedHash = expectedPrev,
          actualHash = rec.prevHash,
        )
      }
      val recomputed = hashEntry(rec.prevHash, rec.canonicalPayload)
      if (!DeterministicMerkleDigest.constantTimeEquals(recomputed, rec.entryHash)) {
        return ChainVerificationResult.Tampered(
          brokenIndex = idx,
          entryId = rec.entryId,
          reason = "entryHash digest mismatch",
          expectedHash = recomputed,
          actualHash = rec.entryHash,
        )
      }
      expectedPrev = rec.entryHash
    }
    return ChainVerificationResult.Valid(
      checkedCount = records.size,
      headHash = expectedPrev,
      merkleRoot = computeMerkleRoot(records.map { it.entryHash }),
    )
  }

  fun computeMerkleRoot(leafHashes: List<String>): String =
    DeterministicMerkleDigest.computeMerkleRoot(leafHashes)

  fun sha256Hex(input: String): String =
    DeterministicMerkleDigest.sha256Hex(input)

  fun crc32Hex(payload: String): String =
    DeterministicMerkleDigest.crc32Hex(payload)

  fun dualFrameTag(payload: String): String =
    DeterministicMerkleDigest.dualFrameTag(payload)
}
