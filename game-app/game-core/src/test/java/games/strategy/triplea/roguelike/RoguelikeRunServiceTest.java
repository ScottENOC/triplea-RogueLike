package games.strategy.triplea.roguelike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.properties.GameProperties;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class RoguelikeRunServiceTest {
  @TempDir Path temporaryDirectory;

  @Test
  void startingRunIncrementsAndPersistsCountryLifeCount() throws Exception {
    final GameData gameData = mock(GameData.class);
    final GameProperties properties = mock(GameProperties.class);
    final GamePlayer selectedPlayer = mock(GamePlayer.class);
    when(gameData.getProperties()).thenReturn(properties);
    when(selectedPlayer.getName()).thenReturn("USSR");

    final RoguelikeProfileStore store = new RoguelikeProfileStore(temporaryDirectory);
    final RoguelikeRunService service = new RoguelikeRunService(store);
    final RoguelikeRunState runState = service.startRun(gameData, selectedPlayer);

    assertThat(runState.getRunId()).isNotBlank();
    assertThat(store.load("USSR").getLivesUsed()).isEqualTo(1);
  }
}
