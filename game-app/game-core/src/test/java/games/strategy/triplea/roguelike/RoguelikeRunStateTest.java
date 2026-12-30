package games.strategy.triplea.roguelike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.Unit;
import games.strategy.engine.data.UnitType;
import games.strategy.engine.data.properties.GameProperties;
import games.strategy.triplea.delegate.battle.BattleState;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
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
    final RoguelikeRunState state =
        RoguelikeRunState.fromProfile(selectedPlayer.getName(), profile);
    when(properties.get(RoguelikeRunState.GAME_PROPERTY_KEY)).thenReturn(state);

    assertThat(RoguelikeRunState.attackBonus(gameData, selectedPlayer, infantry)).isEqualTo(2);
    assertThat(RoguelikeRunState.defenceBonus(gameData, selectedPlayer, infantry)).isEqualTo(1);
    assertThat(RoguelikeRunState.attackBonus(gameData, selectedPlayer, artillery)).isZero();
    assertThat(RoguelikeRunState.attackBonus(gameData, opponent, infantry)).isZero();
  }
  @Test
  void capsProgressionAtSixWhileRetainingAllEarnedXp() {
    final RoguelikeProfile profile = new RoguelikeProfile("Germany");
    profile.awardCasualties(
        "six-levels",
        Map.of("infantry", new BigDecimal("600")),
        true,
        new BigDecimal("600"));
    profile.awardCasualties(
        "overflow",
        Map.of("infantry", new BigDecimal("175.5")),
        true,
        new BigDecimal("175.5"));

    final RoguelikeProfile.UnitTypeProgression infantry = profile.getProgression("infantry");
    assertThat(infantry.getAttackLevel()).isEqualTo(6);
    assertThat(infantry.getAttackXp()).isEqualByComparingTo("775.5");
    assertThat(profile.getHighestUpgradeLevel()).isEqualTo(6);
    final RoguelikeRunState state = RoguelikeRunState.fromProfile("Germany", profile);
    final GameData gameData = mock(GameData.class);
    final GameProperties properties = mock(GameProperties.class);
    final GamePlayer germany = mock(GamePlayer.class);
    final UnitType infantryType = mock(UnitType.class);
    when(gameData.getProperties()).thenReturn(properties);
    when(properties.get(RoguelikeRunState.GAME_PROPERTY_KEY)).thenReturn(state);
    when(germany.getName()).thenReturn("Germany");
    when(infantryType.getName()).thenReturn("infantry");
    assertThat(RoguelikeRunState.attackBonus(gameData, germany, infantryType)).isEqualTo(6);
  }

  @Test
  void awardIdsDistinguishFiringSubgroupsThatShareAGroupName() {
    final UUID battleId = UUID.randomUUID();
    final Unit first = mock(Unit.class);
    final Unit second = mock(Unit.class);
    when(first.getId()).thenReturn(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    when(second.getId()).thenReturn(UUID.fromString("00000000-0000-0000-0000-000000000002"));

    final String firstAward =
        RoguelikeProgressionService.createAwardId(
            "run", battleId, 3, BattleState.Side.OFFENSE, "Air units", Set.of(first));
    final String secondAward =
        RoguelikeProgressionService.createAwardId(
            "run", battleId, 3, BattleState.Side.OFFENSE, "Air units", Set.of(second));
    final String replayedFirstAward =
        RoguelikeProgressionService.createAwardId(
            "run", battleId, 3, BattleState.Side.OFFENSE, "Air units", Set.of(first));

    assertThat(firstAward).isNotEqualTo(secondAward);
    assertThat(replayedFirstAward).isEqualTo(firstAward);
  }

  @Test
  void reportsActiveRunOnlyWhenRunSnapshotIsInstalled() {
    final GameData gameData = mock(GameData.class);
    final GameProperties properties = mock(GameProperties.class);
    when(gameData.getProperties()).thenReturn(properties);
    assertThat(RoguelikeRunState.isActive(gameData)).isFalse();

    final RoguelikeRunState state =
        RoguelikeRunState.fromProfile("USA", new RoguelikeProfile("USA"));
    when(properties.get(RoguelikeRunState.GAME_PROPERTY_KEY)).thenReturn(state);
    assertThat(RoguelikeRunState.isActive(gameData)).isTrue();
  }

  @Test
  void splitsCasualtyValueAcrossDistinctTypesWithoutLosingRemainder() {
    final Map<String, BigDecimal> split =
        RoguelikeProgressionService.splitValue(
            new BigDecimal("10"), new TreeSet<>(Set.of("infantry", "artillery", "fighter")));

    assertThat(split).hasSize(3);
    assertThat(split.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add))
        .isEqualByComparingTo("10");
    assertThat(split.get("artillery")).isEqualByComparingTo("3.333333333333");
    assertThat(split.get("fighter")).isEqualByComparingTo("3.333333333333");
    assertThat(split.get("infantry")).isEqualByComparingTo("3.333333333334");
  }

}
