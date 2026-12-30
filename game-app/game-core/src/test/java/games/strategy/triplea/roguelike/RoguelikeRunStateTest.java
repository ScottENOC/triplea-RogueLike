package games.strategy.triplea.roguelike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.UnitType;
import games.strategy.engine.data.properties.GameProperties;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class RoguelikeRunStateTest {
  @Test
  void appliesSnapshotBonusesOnlyToSelectedCountryAndMatchingUnitType() {
    final GameData gameData = mock(GameData.class);
    final GameProperties properties = mock(GameProperties.class);
    final GamePlayer selectedPlayer = mock(GamePlayer.class);
    final GamePlayer opponent = mock(GamePlayer.class);
    final UnitType infantry = mock(UnitType.class);
    final UnitType artillery = mock(UnitType.class);
    when(gameData.getProperties()).thenReturn(properties);
    when(selectedPlayer.getName()).thenReturn("USSR");
    when(opponent.getName()).thenReturn("Germany");
    when(infantry.getName()).thenReturn("infantry");
    when(artillery.getName()).thenReturn("artillery");

    final RoguelikeProfile profile = new RoguelikeProfile("USSR");
    profile.awardCasualties(
        "attack-event",
        Map.of("infantry", new BigDecimal("205.5")),
        true,
        new BigDecimal("205.5"));
    profile.awardCasualties(
        "defence-event",
        Map.of("infantry", new BigDecimal("100")),
        false,
        new BigDecimal("100"));
    RoguelikeRunState.install(gameData, selectedPlayer, profile);
    final RoguelikeRunState state =
        RoguelikeRunState.fromProfile("USSR", profile);
    when(properties.get(RoguelikeRunState.GAME_PROPERTY_KEY)).thenReturn(state);

    assertThat(RoguelikeRunState.attackBonus(gameData, selectedPlayer, infantry)).isEqualTo(2);
    assertThat(RoguelikeRunState.defenceBonus(gameData, selectedPlayer, infantry)).isEqualTo(1);
    assertThat(RoguelikeRunState.attackBonus(gameData, selectedPlayer, artillery)).isZero();
    assertThat(RoguelikeRunState.attackBonus(gameData, opponent, infantry)).isZero();
  }
}
