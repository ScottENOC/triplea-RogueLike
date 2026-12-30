package games.strategy.triplea.roguelike;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.UnitType;
import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Run-scoped snapshot of a country's permanent progression.
 *
 * <p>This serializable snapshot is stored in the active game's properties so a saved run retains
 * the exact bonuses it started with. The permanent profile remains outside ordinary save games.
 */
public final class RoguelikeRunState implements Serializable {
  @Serial private static final long serialVersionUID = 1L;

  public static final String GAME_PROPERTY_KEY = "triplea.roguelike.runState";

  private final String playerName;
  private final String runId;
  private final Map<String, Integer> attackBonuses;
  private final Map<String, Integer> defenceBonuses;

  private RoguelikeRunState(
      final String playerName,
      final String runId,
      final Map<String, Integer> attackBonuses,
      final Map<String, Integer> defenceBonuses) {
    this.playerName = Objects.requireNonNull(playerName);
    this.runId = Objects.requireNonNull(runId);
    this.attackBonuses = Collections.unmodifiableMap(new TreeMap<>(attackBonuses));
    this.defenceBonuses = Collections.unmodifiableMap(new TreeMap<>(defenceBonuses));
  }

  public static RoguelikeRunState fromProfile(
      final String playerName, final RoguelikeProfile profile) {
    Objects.requireNonNull(profile);
    final Map<String, Integer> attack = new TreeMap<>();
    final Map<String, Integer> defence = new TreeMap<>();
    profile.getUnitTypes().forEach(
        (unitType, progression) -> {
          attack.put(unitType, progression.getAttackLevel());
          defence.put(unitType, progression.getDefenceLevel());
        });
    return new RoguelikeRunState(playerName, UUID.randomUUID().toString(), attack, defence);
  }

  /** Installs a snapshot into the game save without changing permanent profile data. */
  public static RoguelikeRunState install(
      final GameData gameData, final GamePlayer selectedPlayer, final RoguelikeProfile profile) {
    Objects.requireNonNull(gameData);
    Objects.requireNonNull(selectedPlayer);
    if (!selectedPlayer.getName().equals(profile.getCountry())) {
      throw new IllegalArgumentException("Profile country must match the selected player");
    }
    final RoguelikeRunState runState = fromProfile(selectedPlayer.getName(), profile);
    gameData.getProperties().set(GAME_PROPERTY_KEY, runState);
    return runState;
  }

  public String getRunId() {
    return runId;
  }

  boolean isSelectedPlayer(final GamePlayer player) {
    return playerName.equals(player.getName());
  }

  public static int attackBonus(
      final GameData gameData, final GamePlayer player, final UnitType unitType) {
    final RoguelikeRunState state = getForAward(gameData);
    return state == null || !state.playerName.equals(player.getName())
        ? 0
        : state.attackBonuses.getOrDefault(unitType.getName(), 0);
  }

  public static int defenceBonus(
      final GameData gameData, final GamePlayer player, final UnitType unitType) {
    final RoguelikeRunState state = getForAward(gameData);
    return state == null || !state.playerName.equals(player.getName())
        ? 0
        : state.defenceBonuses.getOrDefault(unitType.getName(), 0);
  }

  static RoguelikeRunState getForAward(final GameData gameData) {
    final Object value = gameData.getProperties().get(GAME_PROPERTY_KEY);
    return value instanceof RoguelikeRunState state ? state : null;
  }
}
