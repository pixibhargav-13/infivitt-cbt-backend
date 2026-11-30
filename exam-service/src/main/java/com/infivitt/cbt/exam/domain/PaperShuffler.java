package com.infivitt.cbt.exam.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Deterministic per-attempt shuffles. The same attempt always sees the same order (so a reload or
 * reconnect never reshuffles the paper), while neighbours see different orders. Nothing is stored:
 * the order is recomputed from the attempt id and a key. {@link Random}'s algorithm is fixed by the
 * Java specification, so the order is stable across JVMs and releases.
 */
public final class PaperShuffler {

  private PaperShuffler() {}

  /** A permutation of 0..n-1: position p of the shuffled list shows original element perm[p]. */
  public static int[] permutation(long attemptId, String key, int n) {
    int[] perm = new int[n];
    for (int i = 0; i < n; i++) perm[i] = i;
    Random random = new Random(attemptId * 1_000_003L ^ key.hashCode());
    for (int i = n - 1; i > 0; i--) {
      int j = random.nextInt(i + 1);
      int t = perm[i];
      perm[i] = perm[j];
      perm[j] = t;
    }
    return perm;
  }

  public static <T> List<T> shuffle(long attemptId, String key, List<T> items) {
    int[] perm = permutation(attemptId, key, items.size());
    List<T> out = new ArrayList<>(items.size());
    for (int p : perm) out.add(items.get(p));
    return out;
  }

  /** Inverse: for each original index, its displayed position. */
  public static int[] inverse(int[] perm) {
    int[] inv = new int[perm.length];
    for (int p = 0; p < perm.length; p++) inv[perm[p]] = p;
    return inv;
  }

  public static String matchKey(Long questionId) {
    return "match:" + questionId;
  }

  public static String optionKey(Long questionId) {
    return "options:" + questionId;
  }

  public static String sectionKey(Long sectionId) {
    return "section:" + sectionId;
  }
}
