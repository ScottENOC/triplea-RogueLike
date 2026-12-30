package games.strategy.triplea.roguelike;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Permanent meta-progression for one starting-country profile.
 *
 * <p>Progress is keyed by unit type, not individual units. Cumulative XP is retained so the
 * number of levels and the fractional remainder can be derived without losing history. Each
 * complete 100 XP grants one level. This object is deliberately independent of GameData and
 * ordinary save-game serialization.
 */
public final class RoguelikeProfile {
  public static final BigDecimal XP_PER_LEVEL = new BigDecimal("100");
  public static final int MAX_UPGRADE_LEVEL = 6;

  private final String country;
  private final Map<String, UnitTypeProgression> unitTypes = new TreeMap<>();
  private final Set<String> processedAwardIds = new TreeSet<>();
  private final Set<String> processedTurnIds = new TreeSet<>();
  private final Set<String> processedOutcomeRunIds = new TreeSet<>();
  private long livesUsed;
  private long totalTurns;
  private long livesWon;
  private long livesLost;
  private BigDecimal casualtiesInflicted = BigDecimal.ZERO;
  private int highestUpgradeLevel;

  public RoguelikeProfile(final String country) {
    this.country = requireText(country, "country");
  }

  public String getCountry() {
    return country;
  }

  public Map<String, UnitTypeProgression> getUnitTypes() {
    return Collections.unmodifiableMap(unitTypes);
  }

  public Set<String> getProcessedAwardIds() {
    return Collections.unmodifiableSet(processedAwardIds);
  }

  public Set<String> getProcessedTurnIds() {
    return Collections.unmodifiableSet(processedTurnIds);
  }

  public Set<String> getProcessedOutcomeRunIds() {
    return Collections.unmodifiableSet(processedOutcomeRunIds);
  }

  public long getLivesUsed() {
    return livesUsed;
  }

  public long getTotalTurns() {
    return totalTurns;
  }

  public long getLivesWon() {
    return livesWon;
  }

  public long getLivesLost() {
    return livesLost;
  }

  public BigDecimal getCasualtiesInflicted() {
    return casualtiesInflicted;
  }

  public int getHighestUpgradeLevel() {
    return highestUpgradeLevel;
  }

  public UnitTypeProgression getProgression(final String unitType) {
    return unitTypes.getOrDefault(
        requireText(unitType, "unitType"), UnitTypeProgression.empty());
  }

  /**
   * Awards a single confirmed firing-group event. The caller supplies XP already divided among
   * eligible firing unit types. Repeated event IDs are ignored, making replayed callbacks harmless.
   */
  public boolean awardCasualties(
      final String awardId,
      final Map<String, BigDecimal> xpByUnitType,
      final boolean attacking,
      final BigDecimal casualtyValue) {
    final String checkedAwardId = requireText(awardId, "awardId");
    Objects.requireNonNull(xpByUnitType);
    Objects.requireNonNull(casualtyValue);
    if (casualtyValue.signum() < 0) {
      throw new IllegalArgumentException("casualtyValue must not be negative");
    }
    if (processedAwardIds.contains(checkedAwardId)) {
      return false;
    }

    xpByUnitType.forEach(
        (unitType, xp) -> {
          requireText(unitType, "unitType");
          Objects.requireNonNull(xp);
          if (xp.signum() < 0) {
            throw new IllegalArgumentException("XP must not be negative");
          }
        });

    xpByUnitType.forEach(
        (unitType, xp) -> {
          final UnitTypeProgression current =
              unitTypes.getOrDefault(unitType, UnitTypeProgression.empty());
          unitTypes.put(unitType, current.award(xp, attacking));
        });
    processedAwardIds.add(checkedAwardId);
    casualtiesInflicted = casualtiesInflicted.add(casualtyValue);
    recalculateHighestUpgrade();
    return true;
  }

  public void recordNewLife() {
    livesUsed++;
  }

  /** Records a completed campaign turn once, even if the delegate is replayed after a save. */
  public boolean recordCompletedTurn(final String runId, final long round) {
    if (round < 0) {
      throw new IllegalArgumentException("round must not be negative");
    }
    final String turnId = requireText(runId, "runId") + ":" + round;
    if (!processedTurnIds.add(turnId)) {
      return false;
    }
    recordTurns(1);
    return true;
  }

  /** Records the final outcome of a life once, including when the end-round delegate is replayed. */
  public boolean recordRunOutcome(final String runId, final boolean won) {
    final String checkedRunId = requireText(runId, "runId");
    if (!processedOutcomeRunIds.add(checkedRunId)) {
      return false;
    }
    if (won) {
      livesWon++;
    } else {
      livesLost++;
    }
    return true;
  }

  public void recordTurns(final long turns) {
    if (turns < 0) {
      throw new IllegalArgumentException("turns must not be negative");
    }
    totalTurns = Math.addExact(totalTurns, turns);
  }

  void restoreStatistics(
      final long restoredLives,
      final long restoredTurns,
      final long restoredWins,
      final long restoredLosses,
      final BigDecimal restoredCasualties,
      final int restoredHighestUpgrade) {
    if (restoredLives < 0
        || restoredTurns < 0
        || restoredWins < 0
        || restoredLosses < 0
        || restoredHighestUpgrade < 0) {
      throw new IllegalArgumentException("Profile statistics must not be negative");
    }
    if (restoredCasualties.signum() < 0) {
      throw new IllegalArgumentException("Casualties must not be negative");
    }
    livesUsed = restoredLives;
    totalTurns = restoredTurns;
    livesWon = restoredWins;
    livesLost = restoredLosses;
    casualtiesInflicted = restoredCasualties;
    highestUpgradeLevel = restoredHighestUpgrade;
    recalculateHighestUpgrade();
  }

  void restoreUnitType(
      final String unitType, final BigDecimal attackXp, final BigDecimal defenceXp) {
    unitTypes.put(
        requireText(unitType, "unitType"),
        new UnitTypeProgression(attackXp, defenceXp));
    recalculateHighestUpgrade();
  }

  void restoreProcessedAward(final String awardId) {
    processedAwardIds.add(requireText(awardId, "awardId"));
  }

  void restoreProcessedTurn(final String turnId) {
    processedTurnIds.add(requireText(turnId, "turnId"));
  }

  void restoreProcessedOutcomeRun(final String runId) {
    processedOutcomeRunIds.add(requireText(runId, "runId"));
  }

  private void recalculateHighestUpgrade() {
    highestUpgradeLevel =
        unitTypes.values().stream()
            .mapToInt(progress -> Math.max(progress.getAttackLevel(), progress.getDefenceLevel()))
            .max()
            .orElse(0);
    highestUpgradeLevel = Math.min(highestUpgradeLevel, MAX_UPGRADE_LEVEL);
  }

  private static String requireText(final String value, final String name) {
    Objects.requireNonNull(value, name);
    if (value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return value;
  }

  /** Cumulative attack and defence XP for one unit type. */
  public static final class UnitTypeProgression {
    private final BigDecimal attackXp;
    private final BigDecimal defenceXp;

    private UnitTypeProgression(final BigDecimal attackXp, final BigDecimal defenceXp) {
      this.attackXp = normalize(Objects.requireNonNull(attackXp));
      this.defenceXp = normalize(Objects.requireNonNull(defenceXp));
      if (this.attackXp.signum() < 0 || this.defenceXp.signum() < 0) {
        throw new IllegalArgumentException("XP must not be negative");
      }
    }

    public static UnitTypeProgression empty() {
      return new UnitTypeProgression(BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public BigDecimal getAttackXp() {
      return attackXp;
    }

    public BigDecimal getDefenceXp() {
      return defenceXp;
    }

    public int getAttackLevel() {
      return levelForXp(attackXp);
    }

    public int getDefenceLevel() {
      return levelForXp(defenceXp);
    }

    private static int levelForXp(final BigDecimal xp) {
      final BigDecimal xpForMaximumLevel = XP_PER_LEVEL.multiply(BigDecimal.valueOf(MAX_UPGRADE_LEVEL));
      return xp.compareTo(xpForMaximumLevel) >= 0
          ? MAX_UPGRADE_LEVEL
          : xp.divideToIntegralValue(XP_PER_LEVEL).intValueExact();
    }

    private UnitTypeProgression award(final BigDecimal xp, final boolean attacking) {
      return attacking
          ? new UnitTypeProgression(attackXp.add(xp), defenceXp)
          : new UnitTypeProgression(attackXp, defenceXp.add(xp));
    }

    private static BigDecimal normalize(final BigDecimal value) {
      return value.stripTrailingZeros().scale() < 0
          ? value.setScale(0)
          : value.stripTrailingZeros();
    }
  }
}
