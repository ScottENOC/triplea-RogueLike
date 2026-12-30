package games.strategy.triplea.roguelike;

import games.strategy.engine.data.Change;
import games.strategy.engine.data.CompositeChange;
import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.RelationshipType;
import games.strategy.engine.data.changefactory.ChangeFactory;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

/** Coordinates starting a roguelike life and attaching its progression snapshot to a new game. */
public final class RoguelikeRunService {
  private final RoguelikeProfileStore profileStore;

  public RoguelikeRunService(final RoguelikeProfileStore profileStore) {
    this.profileStore = Objects.requireNonNull(profileStore);
  }

  /**
   * Builds the relationship changes for the roguelike's one-country-versus-everyone setup.
   *
   * <p>The selected country is at war with every other player; all other players are allied with
   * one another. The caller must apply the returned change through DelegateBridge.addChange().
   */
  public static Change createOpposingAllianceChange(
      final GameData gameData, final GamePlayer selectedPlayer) {
    final CompositeChange changes = new CompositeChange();
    final List<GamePlayer> players = gameData.getPlayerList().getPlayers();
    final RelationshipType war = gameData.getRelationshipTypeList().getDefaultWarRelationship();
    final RelationshipType allied =
        gameData.getRelationshipTypeList().getDefaultAlliedRelationship();

    for (int firstIndex = 0; firstIndex < players.size(); firstIndex++) {
      final GamePlayer first = players.get(firstIndex);
      for (int secondIndex = firstIndex + 1; secondIndex < players.size(); secondIndex++) {
        final GamePlayer second = players.get(secondIndex);
        final RelationshipType desired =
            first.equals(selectedPlayer) || second.equals(selectedPlayer) ? war : allied;
        final RelationshipType current =
            gameData.getRelationshipTracker().getRelationshipType(first, second);
        if (!current.equals(desired)) {
          changes.add(ChangeFactory.relationshipChange(first, second, current, desired));
        }
      }
    }
    return changes;
  }

  /**
   * Starts a new life for the selected country.
   *
   * <p>The permanent profile is loaded and the life counter is saved before the run snapshot is
   * installed. The snapshot is then stored in GameData, so normal save/load preserves the bonuses
   * for this run while future profiles remain outside ordinary save files.
   */
  public RoguelikeRunState startRun(
      final GameData gameData, final GamePlayer selectedPlayer) throws IOException {
    final RoguelikeProfile profile = profileStore.load(selectedPlayer.getName());
    profile.recordNewLife();
    profileStore.save(profile);
    return RoguelikeRunState.install(gameData, selectedPlayer, profile);
  }
}
