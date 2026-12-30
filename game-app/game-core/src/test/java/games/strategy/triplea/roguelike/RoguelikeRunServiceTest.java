package games.strategy.triplea.roguelike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.AllianceTracker;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.PlayerList;
import games.strategy.engine.data.RelationshipType;
import games.strategy.engine.data.RelationshipTypeList;
import games.strategy.engine.data.properties.GameProperties;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class RoguelikeRunServiceTest {
  @TempDir Path temporaryDirectory;

  @Test
  void startingRunIncrementsAndPersistsCountryLifeCount() throws Exception {
    final GameData gameData = mock(GameData.class);
    final GameProperties properties = mock(GameProperties.class);
    final GamePlayer selectedPlayer = mock(GamePlayer.class);
    final PlayerList playerList = mock(PlayerList.class);
    final RelationshipTypeList relationshipTypes = mock(RelationshipTypeList.class);
    final AllianceTracker allianceTracker = mock(AllianceTracker.class);
    when(gameData.getProperties()).thenReturn(properties);
    when(gameData.getPlayerList()).thenReturn(playerList);
    when(playerList.getPlayers()).thenReturn(List.of(selectedPlayer));
    when(gameData.getRelationshipTypeList()).thenReturn(relationshipTypes);
    when(gameData.getAllianceTracker()).thenReturn(allianceTracker);
    when(allianceTracker.getAlliances()).thenReturn(java.util.Set.of());
    when(relationshipTypes.getDefaultWarRelationship()).thenReturn(mock(RelationshipType.class));
    when(relationshipTypes.getDefaultAlliedRelationship()).thenReturn(mock(RelationshipType.class));
    when(selectedPlayer.getName()).thenReturn("USSR");
    when(selectedPlayer.getAttachments()).thenReturn(Map.of());

    final RoguelikeProfileStore store = new RoguelikeProfileStore(temporaryDirectory);
    final RoguelikeRunService service = new RoguelikeRunService(store);
    final games.strategy.engine.data.Change startChange =
        service.startRun(gameData, selectedPlayer);

    assertThat(startChange.isEmpty()).isFalse();
    assertThat(store.load("USSR").getLivesUsed()).isEqualTo(1);
  }
}
