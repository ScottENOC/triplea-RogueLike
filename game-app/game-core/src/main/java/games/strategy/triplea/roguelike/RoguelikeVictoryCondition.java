package games.strategy.triplea.roguelike;

import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameState;
import games.strategy.engine.data.Unit;
import java.util.List;
import java.util.Objects;

/** Determines roguelike run completion independently of map-specific victory rules. */
public final class RoguelikeVictoryCondition {
  public enum Outcome {
    ONGOING,
    PLAYER_DEFEATED,
    COALITION_DEFEATED
  }

  private RoguelikeVictoryCondition() {}

  /**
   * A country remains in the run while it owns territory or has any surviving units anywhere on
   * the map. The selected country loses when eliminated; it wins only after every opponent is
   * eliminated. Victory-city counts and map-specific victory triggers are not used.
   */
  public static Outcome evaluate(final GameState data, final GamePlayer selectedPlayer) {
    Objects.requireNonNull(data);
    Objects.requireNonNull(selectedPlayer);
    if (!hasAssets(data, selectedPlayer)) {
      return Outcome.PLAYER_DEFEATED;
    }
    final List<GamePlayer> opponents =
        data.getPlayerList().getPlayers().stream()
            .filter(player -> !player.equals(selectedPlayer))
            .toList();
    final boolean anyOpponentAlive = opponents.stream().anyMatch(player -> hasAssets(data, player));
    return anyOpponentAlive ? Outcome.ONGOING : Outcome.COALITION_DEFEATED;
  }

  private static boolean hasAssets(final GameState data, final GamePlayer player) {
    final boolean ownsTerritory =
        data.getMap().getTerritories().stream()
            .anyMatch(territory -> territory.getOwner().equals(player));
    final boolean hasUnitsOnMap =
        data.getMap().getTerritories().stream()
            .flatMap(territory -> territory.getUnits().stream())
            .anyMatch(unit -> unit.getOwner().equals(player));
    final boolean hasUnitsHeldForPlacement =
        data.getPlayerList().getPlayers().stream()
            .flatMap(owner -> owner.getUnitCollection().stream())
            .anyMatch(unit -> unit.getOwner().equals(player));
    return ownsTerritory || hasUnitsOnMap || hasUnitsHeldForPlacement;
  }
}
