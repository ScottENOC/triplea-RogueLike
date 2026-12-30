package games.strategy.triplea.roguelike;

import games.strategy.engine.data.Change;
import games.strategy.engine.data.CompositeChange;
import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.IAttachment;
import games.strategy.engine.data.RelationshipType;
import games.strategy.engine.data.changefactory.ChangeFactory;
import games.strategy.triplea.Constants;
import games.strategy.triplea.attachments.TriggerAttachment;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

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
   * one another. Existing map victory triggers and victory thresholds are disabled so the map's
   * original alliance objective cannot end a roguelike run prematurely. The caller must apply the
   * returned change through GameData.performChange() before launch or DelegateBridge.addChange()
   * during an active game.
   */
  public static Change createOpposingAllianceChange(
      final GameData gameData, final GamePlayer selectedPlayer) {
    final CompositeChange changes = new CompositeChange();
    final List<GamePlayer> players = gameData.getPlayerList().getPlayers();
    if (!players.contains(selectedPlayer)) {
      throw new IllegalArgumentException("Selected country is not part of this game");
    }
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
    final Map<String, Set<String>> allianceMemberships = new TreeMap<>();
    for (final GamePlayer player : players) {
      allianceMemberships.put(
          player.getName(),
          player.equals(selectedPlayer)
              ? Set.of(selectedPlayer.getName())
              : Set.of("Roguelike Coalition"));
    }
    changes.add(ChangeFactory.replaceAlliances(gameData, allianceMemberships));
    for (final GamePlayer player : players) {
      for (final IAttachment attachment : player.getAttachments().values()) {
        if (attachment instanceof TriggerAttachment trigger
            && TriggerAttachment.victoryMatch().test(trigger)) {
          changes.add(ChangeFactory.attachmentPropertyReset(trigger, "victory"));
        }
      }
    }
    return changes;
  }

  /**
   * Starts a new life for the selected country.
   *
   * <p>The permanent profile is loaded and the life counter is saved before the run snapshot is
   * installed. The returned change must be applied through DelegateBridge.addChange(). The
   * snapshot is then stored in GameData, so normal save/load preserves this run's bonuses while
   * future profiles remain outside ordinary save files.
   */
  public Change startRun(final GameData gameData, final GamePlayer selectedPlayer)
      throws IOException {
    final RoguelikeProfile profile = profileStore.load(selectedPlayer.getName());
    profile.recordNewLife();
    profileStore.save(profile);
    final RoguelikeRunState runState =
        RoguelikeRunState.fromProfile(selectedPlayer.getName(), profile);
    return new CompositeChange(
        createOpposingAllianceChange(gameData, selectedPlayer),
        ChangeFactory.setProperty(RoguelikeRunState.GAME_PROPERTY_KEY, runState, gameData),
        ChangeFactory.setProperty(Constants.TOTAL_VICTORY, false, gameData),
        ChangeFactory.setProperty(Constants.PROJECTION_OF_POWER, false, gameData),
        ChangeFactory.setProperty(Constants.HONORABLE_SURRENDER, false, gameData),
        ChangeFactory.setProperty(Constants.ECONOMIC_VICTORY, false, gameData),
        ChangeFactory.setProperty(Constants.TRIGGERED_VICTORY, false, gameData));
  }
}
