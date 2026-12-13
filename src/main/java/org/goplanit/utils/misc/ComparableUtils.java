package org.goplanit.utils.misc;

/** Utilities for comparables */
public class ComparableUtils {

  /** Default constructor. */
  public ComparableUtils() {
  }

  /**
   *   Helper to handle potential nulls during comparison
   * @param <T> type
   * @param a first
   * @param b second
   * @return negative, zero or positive when a is less than, equal to or greater than b, where null is less than any
   * value
   */
  public static <T extends Comparable<T>> int compareNullable(T a, T b) {
    if (a == b) return 0;
    if (a == null) return -1;
    if (b == null) return 1;
    return a.compareTo(b);
  }
}
