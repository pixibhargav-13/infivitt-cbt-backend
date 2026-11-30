package com.infivitt.cbt.exam.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PaperShufflerTest {

  @Test
  void sameAttemptAlwaysGetsSameOrder() {
    assertThat(PaperShuffler.permutation(42, "match:7", 6)).isEqualTo(PaperShuffler.permutation(42, "match:7", 6));
  }

  @Test
  void isAPermutationAndInverseRoundTrips() {
    int[] perm = PaperShuffler.permutation(99, "options:3", 8);
    assertThat(Arrays.stream(perm).sorted().toArray()).containsExactly(0, 1, 2, 3, 4, 5, 6, 7);
    int[] inv = PaperShuffler.inverse(perm);
    for (int p = 0; p < perm.length; p++) assertThat(inv[perm[p]]).isEqualTo(p);
  }

  @Test
  void differentAttemptsUsuallyDiffer() {
    long differing = java.util.stream.LongStream.range(1, 50)
        .filter(id -> !Arrays.equals(PaperShuffler.permutation(id, "k", 6), PaperShuffler.permutation(id + 1000, "k", 6)))
        .count();
    assertThat(differing).isGreaterThan(40);
  }
}
