package games.strategy.triplea.roguelike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.data.GameMap;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameState;
import games.strategy.engine.data.PlayerList;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.engine.data.UnitsList;
import java.util.List;
import org.junit.jupiter.api.Test;

final class RoguelikeVictoryConditionTest {
  @Test
  void keepsRunOngoingWhileBothSidesHaveAssets() {
    final GameState data = mock(GameState.class);
    final GamePlayer selected = mock(GamePlayer.class);
    final GamePlayer opponent = mock(GamePlayer.class);
    final Territory territory = mock(Territory.class);
    final Unit opponentUnit = mock(Unit.class);
    final GameMap map = mock(GameMap.class);
    final UnitsList units = mock(UnitsList.class);
    final PlayerList players = mock(PlayerList.class);
    when(data.getMap()).thenReturn(map);
    when(data.getUnits()).thenReturn(units);
    when(data.getPlayerList()).thenReturn(players);
    when(players.getPlayers()).thenReturn(List.of(selected, opponent));
    when(map.getTerritories()).thenReturn(List.of(territory));
    when(territory.getOwner()).thenReturn(selected);
    when(units.getUnits()).thenReturn(List.of(opponentUnit));
    when(opponentUnit.getOwner()).thenReturn(opponent);

    assertThat(RoguelikeVictoryCondition.evaluate(data, selected))
        .isEqualTo(RoguelikeVictoryCondition.Outcome.ONGOING);
  }

  @Test
  void selectedCountryLosesOnlyWhenItHasNoTerritoryOrUnits() {
    final GameState data = mock(GameState.class);
    final GamePlayer selected = mock(GamePlayer.class);
    final GamePlayer opponent = mock(GamePlayer.class);
    final Territory territory = mock(Territory.class);
    final Unit opponentUnit = mock(Unit.class);
    final GameMap map = mock(GameMap.class);
    final UnitsList units = mock(UnitsList.class);
    final PlayerList players = mock(PlayerList.class);
    when(data.getMap()).thenReturn(map);
    when(data.getUnits()).thenReturn(units);
    when(data.getPlayerList()).thenReturn(players);
    when(players.getPlayers()).thenReturn(List.of(selected, opponent));
    when(map.getTerritories()).thenReturn(List.of(territory));
    when(territory.getOwner()).thenReturn(opponent);
    when(units.getUnits()).thenReturn(List.of(opponentUnit));
    when(opponentUnit.getOwner()).thenReturn(opponent);

    assertThat(RoguelikeVictoryCondition.evaluate(data, selected))
        .isEqualTo(RoguelikeVictoryCondition.Outcome.PLAYER_DEFEATED);
  }

  @Test
  void selectedCountryWinsOnlyAfterEveryOpponentHasNoTerritoryOrUnits() {
    final GameState data = mock(GameState.class);
    final GamePlayer selected = mock(GamePlayer.class);
    final GamePlayer opponent = mock(GamePlayer.class);
    final Territory territory = mock(Territory.class);
    final Unit selectedUnit = mock(Unit.class);
    final GameMap map = mock(GameMap.class);
    final UnitsList units = mock(UnitsList.class);
    final PlayerList players = mock(PlayerList.class);
    when(data.getMap()).thenReturn(map);
    when(data.getUnits()).thenReturn(units);
    when(data.getPlayerList()).thenReturn(players);
    when(players.getPlayers()).thenReturn(List.of(selected, opponent));
    when(map.getTerritories()).thenReturn(List.of(territory));
    when(territory.getOwner()).thenReturn(selected);
    when(units.getUnits()).thenReturn(List.of(selectedUnit));
    when(selectedUnit.getOwner()).thenReturn(selected);

    assertThat(RoguelikeVictoryCondition.evaluate(data, selected))
        .isEqualTo(RoguelikeVictoryCondition.Outcome.COALITION_DEFEATED);
  }
}
