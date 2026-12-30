package games.strategy.triplea.roguelike;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import java.io.IOException;
import java.util.Objects;

/** Coordinates starting a roguelike life and attaching its progression snapshot to a new game. */
public final class RoguelikeRunService {
  private final RoguelikeProfileStore profileStore;

  public RoguelikeRunService(final RoguelikeProfileStore profileStore) {
    this.profileStore = Objects.requireNonNull(profileStore);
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
