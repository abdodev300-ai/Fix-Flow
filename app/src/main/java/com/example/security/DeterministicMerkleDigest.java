package com.example.security;

import androidx.annotation.NonNull;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.zip.Adler32;
import java.util.zip.CRC32;

/**
 * Deterministic cryptographic digest, Merkle-root, and frame-checksum primitives in pure Java 11
 * for FixFlow tamper-evident audit chains and offline Repair Passport envelopes.
 */
public final class DeterministicMerkleDigest {

  public static final String GENESIS_HASH =
      "0000000000000000000000000000000000000000000000000000000000000000";

  private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

  private DeterministicMerkleDigest() {}

  @NonNull
  public static String sha256Hex(@NonNull String input) {
    Objects.requireNonNull(input, "input must not be null");
    byte[] utf8 = input.getBytes(StandardCharsets.UTF_8);
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(utf8);
      return toHex(digest);
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 MessageDigest unavailable on runtime", ex);
    }
  }

  @NonNull
  public static String computeMerkleRoot(@NonNull List<String> leafHashes) {
    Objects.requireNonNull(leafHashes, "leafHashes must not be null");
    if (leafHashes.isEmpty()) {
      return GENESIS_HASH;
    }

    List<String> currentLevel = new ArrayList<>(leafHashes.size());
    for (String leaf : leafHashes) {
      if (leaf == null || leaf.isEmpty()) {
        throw new IllegalArgumentException("Merkle leaf hash must be non-empty");
      }
      currentLevel.add(leaf);
    }

    while (currentLevel.size() > 1) {
      List<String> nextLevel = new ArrayList<>((currentLevel.size() + 1) / 2);
      for (int i = 0; i < currentLevel.size(); i += 2) {
        String left = currentLevel.get(i);
        String right = (i + 1 < currentLevel.size()) ? currentLevel.get(i + 1) : left;
        nextLevel.add(sha256Hex(left + "|" + right));
      }
      currentLevel = nextLevel;
    }
    return currentLevel.get(0);
  }

  @NonNull
  public static String crc32Hex(@NonNull String payload) {
    Objects.requireNonNull(payload, "payload must not be null");
    byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
    CRC32 crc32 = new CRC32();
    crc32.update(bytes, 0, bytes.length);
    return String.format("%08x", crc32.getValue());
  }

  @NonNull
  public static String dualFrameTag(@NonNull String payload) {
    Objects.requireNonNull(payload, "payload must not be null");
    byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
    CRC32 crc = new CRC32();
    crc.update(bytes, 0, bytes.length);
    Adler32 adler = new Adler32();
    adler.update(bytes, 0, bytes.length);
    return String.format("%08x-%08x", crc.getValue(), adler.getValue());
  }

  public static boolean constantTimeEquals(@NonNull String leftHex, @NonNull String rightHex) {
    Objects.requireNonNull(leftHex, "leftHex must not be null");
    Objects.requireNonNull(rightHex, "rightHex must not be null");
    return MessageDigest.isEqual(
        leftHex.getBytes(StandardCharsets.US_ASCII),
        rightHex.getBytes(StandardCharsets.US_ASCII));
  }

  @NonNull
  private static String toHex(@NonNull byte[] bytes) {
    StringBuilder out = new StringBuilder(bytes.length * 2);
    for (byte b : bytes) {
      int unsigned = b & 0xFF;
      out.append(HEX_DIGITS[unsigned >>> 4]);
      out.append(HEX_DIGITS[unsigned & 0x0F]);
    }
    return out.toString();
  }
}
