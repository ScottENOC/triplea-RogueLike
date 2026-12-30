package games.strategy.engine.data.changefactory;

import games.strategy.engine.data.Change;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameState;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Reversible replacement of alliance-statistics memberships for all players. */
final class AllianceTrackerChange extends Change {
  private static final long serialVersionUID = 1L;

  private final Map<String, Set<String>> oldMemberships;
  private final Map<String, Set<String>> newMemberships;

  AllianceTrackerChange(
      final GameState data, final Map<String, Set<String>> newMemberships) {
    this(snapshot(data), immutableCopy(newMemberships));
  }

  private AllianceTrackerChange(
      final Map<String, Set<String>> oldMemberships,
      final Map<String, Set<String>> newMemberships) {
    this.oldMemberships = immutableCopy(oldMemberships);
    this.newMemberships = immutableCopy(newMemberships);
  }

  private static Map<String, Set<String>> snapshot(final GameState data) {
    final Map<String, Set<String>> result = new TreeMap<>();
    final var tracker = data.getAllianceTracker();
    for (final GamePlayer player : data.getPlayerList().getPlayers()) {
      final Set<String> memberships = new TreeSet<>();
      for (final String alliance : tracker.getAlliances()) {
        if (tracker.getPlayersInAlliance(alliance).contains(player)) {
          memberships.add(alliance);
        }
      }
      result.put(player.getName(), memberships);
    }
    return result;
  }

  private static Map<String, Set<String>> immutableCopy(
      final Map<String, Set<String>> source) {
    final Map<String, Set<String>> copy = new TreeMap<>();
    source.forEach((player, alliances) ->
        copy.put(player, Collections.unmodifiableSet(new TreeSet<>(alliances))));
    return Collections.unmodifiableMap(copy);
  }

  @Override
  protected void perform(final GameState data) {
    for (final GamePlayer player : data.getPlayerList().getPlayers()) {
      data.getAllianceTracker().setAlliancesForPlayer(
          player, newMemberships.getOrDefault(player.getName(), Set.of()));
    }
  }

  @Override
  public Change invert() {
    return new AllianceTrackerChange(newMemberships, oldMemberships);
  }
}
