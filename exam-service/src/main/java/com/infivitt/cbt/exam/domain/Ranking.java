package com.infivitt.cbt.exam.domain;

import com.infivitt.cbt.exam.db.AttemptEntity;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** Merit order and the class figures shown beside a result. Same rules as the frontend's rankOf(). */
public final class Ranking {

  private Ranking() {}

  /** Higher score first; on a tie, the earlier submission. */
  public static final Comparator<AttemptEntity> MERIT =
      Comparator.comparingDouble(AttemptEntity::getScore).reversed()
          .thenComparing(AttemptEntity::getSubmittedAt, Comparator.nullsLast(Comparator.<Instant>naturalOrder()))
          .thenComparing(AttemptEntity::getId);

  public record Position(int rank, int outOf, double percentile) {}

  public record ClassFigures(double average, double highest, double lowest, double passRate) {}

  public static List<AttemptEntity> sorted(List<AttemptEntity> submitted) {
    return submitted.stream().sorted(MERIT).toList();
  }

  /** 1-based rank; percentile = share of the others who scored strictly lower. */
  public static Position position(List<AttemptEntity> sorted, Long attemptId) {
    int idx = -1;
    for (int i = 0; i < sorted.size(); i++) {
      if (sorted.get(i).getId().equals(attemptId)) {
        idx = i;
        break;
      }
    }
    if (idx < 0) return null;
    int n = sorted.size();
    double mine = sorted.get(idx).getScore();
    long below = sorted.stream().filter(a -> a.getScore() < mine).count();
    double percentile = n > 1 ? Math.round(below * 1000.0 / (n - 1)) / 10.0 : 100;
    return new Position(idx + 1, n, percentile);
  }

  public static ClassFigures figures(List<AttemptEntity> submitted) {
    if (submitted.isEmpty()) return new ClassFigures(0, 0, 0, 0);
    double sum = 0, hi = Double.NEGATIVE_INFINITY, lo = Double.POSITIVE_INFINITY;
    int pass = 0;
    for (AttemptEntity a : submitted) {
      double p = a.getPercent();
      sum += p;
      hi = Math.max(hi, p);
      lo = Math.min(lo, p);
      if (p >= Grades.PASS_PERCENT) pass++;
    }
    int n = submitted.size();
    return new ClassFigures(Math.round(sum / n), hi, lo, Math.round(pass * 100.0 / n));
  }
}
