package com.atakmap.android.twcoord.address;

/**
 * Shared validator for the {@code metadata.county} string read from an operator-supplied dataset.
 * The value becomes a single path segment under {@code active/} ({@link
 * FileSystem#activeCountyDir(String)}), so every import path (ZIP, bare {@code .sqlite}, per-county
 * Replace, legacy auto-migration) MUST pass it through {@link #validate(String)} before touching
 * the filesystem. A county such as {@code ../../imagery} would otherwise let an import move aside
 * and delete an arbitrary directory under ATAK storage.
 */
public final class CountyNames {

  private CountyNames() {}

  /**
   * Returns {@code null} if {@code county} is a safe single path segment, else a short
   * human-readable reason. Rejects null, empty/blank, a leading {@code .} (hidden / {@code
   * .staging-*} / {@code ..}) or {@code _} (reserved for {@code _boundary}), {@code ..}, {@code /},
   * {@code \}, {@code :} (drive letters), NUL and other control characters, and absolute paths.
   */
  public static String validate(String county) {
    if (county == null) return "county is null";
    if (county.isEmpty()) return "county is empty";
    if (county.indexOf('\0') >= 0) return "county contains null byte";
    if (county.trim().isEmpty()) return "county is blank";
    if (county.contains("..")) return "county contains path traversal";
    if (county.contains("/")) return "county contains forward slash";
    if (county.contains("\\")) return "county contains backslash";
    if (county.contains(":")) return "county contains colon";
    for (int i = 0; i < county.length(); i++) {
      if (Character.isISOControl(county.charAt(i))) return "county contains control character";
    }
    if (county.startsWith(".")) return "county has leading dot";
    if (county.startsWith("_")) return "county has leading underscore (reserved)";
    return null;
  }

  /** Convenience: {@code validate(county) == null}. */
  public static boolean isValid(String county) {
    return validate(county) == null;
  }
}
