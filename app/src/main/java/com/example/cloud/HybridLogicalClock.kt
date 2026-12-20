package com.example.cloud

data class HlcTimestamp(
  val wallTimeMillis: Long,
  val logical: Int,
  val nodeId: String,
) : Comparable<HlcTimestamp> {

  override fun compareTo(other: HlcTimestamp): Int {
    val wallCmp = wallTimeMillis.compareTo(other.wallTimeMillis)
    if (wallCmp != 0) return wallCmp
    val logCmp = logical.compareTo(other.logical)
    if (logCmp != 0) return logCmp
    return nodeId.compareTo(other.nodeId)
  }

  fun serialize(): String = "$wallTimeMillis:$logical:$nodeId"

  companion object {
    fun parse(raw: String): HlcTimestamp? {
      val parts = raw.split(':', limit = 3)
      if (parts.size != 3) return null
      val wall = parts[0].toLongOrNull() ?: return null
      val logical = parts[1].toIntOrNull() ?: return null
      val node = parts[2].ifBlank { return null }
      return HlcTimestamp(wall, logical, node)
    }
  }
}

/**
 * Hybrid Logical Clock providing monotonic causal ordering across offline
 * devices without relying on synchronized system wall clocks.
 */
class HybridLogicalClock(
  private val nodeId: String,
  private val clock: () -> Long = { System.currentTimeMillis() },
) {
  private var lastWall: Long = 0L
  private var lastLogical: Int = 0

  @Synchronized
  fun tick(): HlcTimestamp {
    val physicalNow = clock()
    if (physicalNow > lastWall) {
      lastWall = physicalNow
      lastLogical = 0
    } else {
      lastLogical++
    }
    return HlcTimestamp(lastWall, lastLogical, nodeId)
  }

  @Synchronized
  fun receive(remote: HlcTimestamp): HlcTimestamp {
    val physicalNow = clock()
    val maxWall = maxOf(physicalNow, lastWall, remote.wallTimeMillis)
    lastLogical = when {
      maxWall == lastWall && maxWall == remote.wallTimeMillis -> maxOf(lastLogical, remote.logical) + 1
      maxWall == lastWall -> lastLogical + 1
      maxWall == remote.wallTimeMillis -> remote.logical + 1
      else -> 0
    }
    lastWall = maxWall
    return HlcTimestamp(lastWall, lastLogical, nodeId)
  }

  @Synchronized
  fun current(): HlcTimestamp = HlcTimestamp(lastWall, lastLogical, nodeId)
}

object FieldMergePolicy {
  fun <T> mergeLww(
    localValue: T,
    localTs: HlcTimestamp,
    remoteValue: T,
    remoteTs: HlcTimestamp,
  ): Pair<T, HlcTimestamp> = if (remoteTs > localTs) {
    remoteValue to remoteTs
  } else {
    localValue to localTs
  }
}
