package games.strategy.triplea.roguelike;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameState;
import games.strategy.engine.data.Unit;
import games.strategy.triplea.delegate.battle.BattleState;
import games.strategy.triplea.delegate.battle.steps.fire.FiringGroup;
import games.strategy.triplea.util.TuvCostsCalculator;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/** Applies durable, duplicate-safe XP awards from one confirmed firing-group casualty event. */
public final class RoguelikeProgressionService {
  private static final int XP_DIVISION_SCALE = 12;

  private RoguelikeProgressionService() {}

  /**
   * Awards casualty value to the distinct selected-country unit types that fired in this group.
   *
   * <p>Each casualty is valued using its owner's TUV schedule. If individual kill attribution is
   * unavailable, the total value is split evenly among the eligible firing unit types; the final
   * type receives any decimal remainder so no XP is lost to rounding.
   *
   * @return true when a new award was persisted, false when the event was ineligible or already
   *     processed
   */
  public static boolean awardConfirmedCasualties(
      final GameData gameData,
      final GamePlayer firingPlayer,
      final FiringGroup firingGroup,
      final Collection<Unit> killedUnits,
      final BattleState.Side firingSide,
      final UUID battleId,
      final int battleRound)
      throws IOException {
    final RoguelikeRunState runState = RoguelikeRunState.getForAward(gameData);
    if (runState == null || !runState.isSelectedPlayer(firingPlayer)) {
      return false;
    }

    final TreeSet<String> eligibleUnitTypes = new TreeSet<>();
    for (final Unit unit : firingGroup.getFiringUnits()) {
      if (firingPlayer.equals(unit.getOwner())) {
        eligibleUnitTypes.add(unit.getType().getName());
      }
    }
    if (eligibleUnitTypes.isEmpty() || killedUnits.isEmpty()) {
      return false;
    }

    final TuvCostsCalculator tuvCosts = new TuvCostsCalculator();
    BigDecimal casualtyValue = BigDecimal.ZERO;
    for (final Unit casualty : killedUnits) {
      casualtyValue =
          casualtyValue.add(
              BigDecimal.valueOf(
                  tuvCosts
                      .getCostsForTuv(casualty.getOwner())
                      .getInt(casualty.getType())));
    }
    if (casualtyValue.signum() == 0) {
      return false;
    }

    final Map<String, BigDecimal> xpByUnitType =
        splitValue(casualtyValue, eligibleUnitTypes);
    final String awardId =
        createAwardId(
            runState.getRunId(),
            battleId,
            battleRound,
            firingSide,
            firingGroup.getGroupName(),
            firingGroup.getFiringUnits());

    final RoguelikeProfileStore store = new RoguelikeProfileStore();
    final RoguelikeProfile profile = store.load(firingPlayer.getName());
    final boolean attacking = firingSide == BattleState.Side.OFFENSE;
    if (!profile.awardCasualties(awardId, xpByUnitType, attacking, casualtyValue)) {
      return false;
    }
    store.save(profile);
    return true;
  }

  /**
   * Builds a duplicate key that distinguishes firing groups whose display/group names are shared.
   *
   * <p>FiringGroup deliberately keeps the original groupName for every suicide-on-hit subgroup;
   * the actual unit UUIDs provide the stable distinction while also keeping replayed callbacks
   * idempotent.
   */
  static String createAwardId(
      final String runId,
      final UUID battleId,
      final int battleRound,
      final BattleState.Side firingSide,
      final String groupName,
      final Collection<Unit> firingUnits) {
    final String unitIds =
        firingUnits.stream()
            .map(unit -> unit.getId().toString())
            .sorted()
            .collect(java.util.stream.Collectors.joining(","));
    return runId
        + ":"
        + battleId
        + ":"
        + battleRound
        + ":"
        + firingSide.name()
        + ":"
        + groupName
        + ":"
        + unitIds;
  }

  /** Persists one completed selected-country turn across all lives in its profile. */
  public static boolean recordCompletedTurn(
      final GameData gameData, final GamePlayer endingPlayer) throws IOException {
    final RoguelikeRunState runState = RoguelikeRunState.getForAward(gameData);
    if (runState == null || !runState.isSelectedPlayer(endingPlayer)) {
      return false;
    }
    final RoguelikeProfileStore store = new RoguelikeProfileStore();
    final RoguelikeProfile profile = store.load(endingPlayer.getName());
    if (!profile.recordCompletedTurn(runState.getRunId(), gameData.getSequence().getRound())) {
      return false;
    }
    store.save(profile);
    return true;
  }

  /** Persists a completed or failed life exactly once. */
  public static boolean recordRunOutcome(final GameState gameData, final boolean won)
      throws IOException {
    final RoguelikeRunState runState = RoguelikeRunState.getForAward(gameData);
    if (runState == null) {
      return false;
    }
    final RoguelikeProfileStore store = new RoguelikeProfileStore();
    final RoguelikeProfile profile = store.load(runState.getPlayerName());
    if (!profile.recordRunOutcome(runState.getRunId(), won)) {
      return false;
    }
    store.save(profile);
    return true;
  }

  /** Builds a compact final campaign summary after the run outcome has been persisted. */
  public static String getRunSummary(final GameState gameData) throws IOException {
    final RoguelikeRunState runState = RoguelikeRunState.getForAward(gameData);
    if (runState == null) {
      return "";
    }
    final RoguelikeProfile profile =
        new RoguelikeProfileStore().load(runState.getPlayerName());
    final StringBuilder summary =
        new StringBuilder("<br/><br/><b>Campaign record</b>: ")
            .append("lives ")
            .append(profile.getLivesUsed())
            .append(" (")
            .append(profile.getLivesWon())
            .append(" wins / ")
            .append(profile.getLivesLost())
            .append(" losses), ")
            .append(profile.getTotalTurns())
            .append(" turns, casualty value ")
            .append(profile.getCasualtiesInflicted().stripTrailingZeros().toPlainString())
            .append(", peak upgrade ")
            .append(profile.getHighestUpgradeLevel())
            .append('.');
    if (!profile.getUnitTypes().isEmpty()) {
      summary.append("<br/><b>Unit progression</b>: ");
      boolean first = true;
      for (final Map.Entry<String, RoguelikeProfile.UnitTypeProgression> entry :
          profile.getUnitTypes().entrySet()) {
        if (!first) {
          summary.append("; ");
        }
        first = false;
        final RoguelikeProfile.UnitTypeProgression progression = entry.getValue();
        summary
            .append(entry.getKey())
            .append(" ATK ")
            .append(progression.getAttackLevel())
            .append(" (")
            .append(progression.getAttackXp().stripTrailingZeros().toPlainString())
            .append(" XP), DEF ")
            .append(progression.getDefenceLevel())
            .append(" (")
            .append(progression.getDefenceXp().stripTrailingZeros().toPlainString())
            .append(" XP)");
      }
      summary.append('.');
    }
    return summary.toString();
  }

  static Map<String, BigDecimal> splitValue(
      final BigDecimal total, final Collection<String> unitTypes) {
    final Map<String, BigDecimal> result = new TreeMap<>();
    final ArrayList<String> orderedTypes = new ArrayList<>(unitTypes);
    final BigDecimal share =
        total.divide(
            BigDecimal.valueOf(orderedTypes.size()),
            XP_DIVISION_SCALE,
            RoundingMode.DOWN);
    BigDecimal allocated = BigDecimal.ZERO;
    for (int index = 0; index < orderedTypes.size(); index++) {
      final BigDecimal amount =
          index == orderedTypes.size() - 1 ? total.subtract(allocated) : share;
      result.put(orderedTypes.get(index), amount);
      allocated = allocated.add(amount);
    }
    return result;
  }
}
