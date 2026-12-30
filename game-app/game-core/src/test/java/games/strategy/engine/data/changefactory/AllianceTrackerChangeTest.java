package games.strategy.engine.data.changefactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.data.AllianceTracker;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameState;
import games.strategy.engine.data.PlayerList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class AllianceTrackerChangeTest {
  @Test
  void replacesAllianceMembershipsAndCanRestoreThemWithInverse() {
    final GameState data = mock(GameState.class);
    final PlayerList players = mock(PlayerList.class);
    final GamePlayer selected = mock(GamePlayer.class);
    final GamePlayer opponent = mock(GamePlayer.class);
    final AllianceTracker alliances = new AllianceTracker();
    when(data.getPlayerList()).thenReturn(players);
    when(data.getAllianceTracker()).thenReturn(alliances);
    when(players.getPlayers()).thenReturn(List.of(selected, opponent));
    when(selected.getName()).thenReturn("USSR");
    when(opponent.getName()).thenReturn("Germany");
    alliances.addToAlliance(selected, "Old Axis");
    alliances.addToAlliance(opponent, "Old Axis");

    final AllianceTrackerChange change =
        new AllianceTrackerChange(
            data,
            Map.of(
                "USSR", Set.of("USSR"),
                "Germany", Set.of("Roguelike Coalition")));

    change.perform(data);

    assertThat(alliances.getPlayersInAlliance("USSR")).containsExactly(selected);
    assertThat(alliances.getPlayersInAlliance("Roguelike Coalition")).containsExactly(opponent);
    assertThat(alliances.getAlliances()).doesNotContain("Old Axis");

    change.invert().perform(data);

    assertThat(alliances.getPlayersInAlliance("Old Axis"))
        .containsExactlyInAnyOrder(selected, opponent);
    assertThat(alliances.getAlliances()).containsExactly("Old Axis");
  }
}
