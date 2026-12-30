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
import games.strategy.engine.data.UnitCollection;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

final class RoguelikeVictoryConditionTest {
  @Test
  void keepsRunOngoingWhileBothSidesHaveAssets() {
    final GamePlayer selected = mock(GamePlayer.class);
    final GamePlayer opponent = mock(GamePlayer.class);
    final Unit opponentUnit = mock(Unit.class);
    final GameState data = newGameState(selected, opponent, selected, List.of(opponentUnit));
    when(opponentUnit.getOwner()).thenReturn(opponent);

    assertThat(RoguelikeVictoryCondition.evaluate(data, selected))
        .isEqualTo(RoguelikeVictoryCondition.Outcome.ONGOING);
  }

  @Test
  void selectedCountryLosesOnlyWhenItHasNoTerritoryOrSurvivingUnits() {
    final GamePlayer selected = mock(GamePlayer.class);
    final GamePlayer opponent = mock(GamePlayer.class);
    final Unit opponentUnit = mock(Unit.class);
    final GameState data = newGameState(selected, opponent, opponent, List.of(opponentUnit));
    when(opponentUnit.getOwner()).thenReturn(opponent);

    assertThat(RoguelikeVictoryCondition.evaluate(data, selected))
        .isEqualTo(RoguelikeVictoryCondition.Outcome.PLAYER_DEFEATED);
  }

  @Test
  void selectedCountryWinsOnlyAfterEveryOpponentHasNoTerritoryOrSurvivingUnits() {
    final GamePlayer selected = mock(GamePlayer.class);
    final GamePlayer opponent = mock(GamePlayer.class);
    final Unit selectedUnit = mock(Unit.class);
    final GameState data = newGameState(selected, opponent, selected, List.of(selectedUnit));
    when(selectedUnit.getOwner()).thenReturn(selected);

    assertThat(RoguelikeVictoryCondition.evaluate(data, selected))
        .isEqualTo(RoguelikeVictoryCondition.Outcome.COALITION_DEFEATED);
  }

  private static GameState newGameState(
      final GamePlayer selected,
      final GamePlayer opponent,
      final GamePlayer territoryOwner,
      final List<Unit> unitsInTerritory) {
    final GameState data = mock(GameState.class);
    final GameMap map = mock(GameMap.class);
    final PlayerList players = mock(PlayerList.class);
    final Territory territory = mock(Territory.class);
    final UnitCollection territoryUnits = mock(UnitCollection.class);
    final UnitCollection selectedHoldings = mock(UnitCollection.class);
    final UnitCollection opponentHoldings = mock(UnitCollection.class);

    when(data.getMap()).thenReturn(map);
    when(data.getPlayerList()).thenReturn(players);
    when(players.getPlayers()).thenReturn(List.of(selected, opponent));
    when(map.getTerritories()).thenReturn(List.of(territory));
    when(territory.getOwner()).thenReturn(territoryOwner);
    when(territory.getUnits()).thenReturn(territoryUnits);
    when(territoryUnits.stream()).thenAnswer(invocation -> unitsInTerritory.stream());
    when(selected.getUnitCollection()).thenReturn(selectedHoldings);
    when(opponent.getUnitCollection()).thenReturn(opponentHoldings);
    when(selectedHoldings.stream()).thenAnswer(invocation -> Stream.empty());
    when(opponentHoldings.stream()).thenAnswer(invocation -> Stream.empty());
    return data;
  }
}
