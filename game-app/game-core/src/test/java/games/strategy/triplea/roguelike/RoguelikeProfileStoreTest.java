package games.strategy.triplea.roguelike;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class RoguelikeProfileStoreTest {
  @TempDir Path temporaryDirectory;

  @Test
  void profilesAreIndependentByStartingCountry() throws Exception {
    final RoguelikeProfileStore store = new RoguelikeProfileStore(temporaryDirectory);
    final RoguelikeProfile sovietProfile = new RoguelikeProfile("USSR");
    sovietProfile.awardCasualties(
        "run-1/battle-1/fire-1",
        Map.of("infantry", new BigDecimal("107.5")),
        true,
        new BigDecimal("107.5"));
    store.save(sovietProfile);

    final RoguelikeProfile americanProfile = new RoguelikeProfile("USA");
    americanProfile.awardCasualties(
        "run-1/battle-1/fire-1",
        Map.of("infantry", new BigDecimal("20")),
        true,
        new BigDecimal("20"));
    store.save(americanProfile);

    assertThat(store.load("USSR").getProgression("infantry").getAttackLevel()).isEqualTo(1);
    assertThat(store.load("USSR").getProgression("infantry").getAttackXp())
        .isEqualByComparingTo("107.5");
    assertThat(store.load("USA").getProgression("infantry").getAttackXp())
        .isEqualByComparingTo("20");
  }

  @Test
  void confirmedCasualtyAwardIsIdempotentAndKeepsAttackAndDefenceSeparate() {
    final RoguelikeProfile profile = new RoguelikeProfile("UK");
    final Map<String, BigDecimal> splitAward =
        Map.of("infantry", new BigDecimal("7.5"), "artillery", new BigDecimal("7.5"));

    assertThat(
            profile.awardCasualties(
                "battle-4/group-2", splitAward, true, new BigDecimal("15")))
        .isTrue();
    assertThat(
            profile.awardCasualties(
                "battle-4/group-2", splitAward, true, new BigDecimal("15")))
        .isFalse();
    profile.awardCasualties(
        "battle-4/group-3",
        Map.of("infantry", new BigDecimal("12.5")),
        false,
        new BigDecimal("12.5"));

    assertThat(profile.getProgression("infantry").getAttackXp()).isEqualByComparingTo("7.5");
    assertThat(profile.getProgression("infantry").getDefenceXp()).isEqualByComparingTo("12.5");
    assertThat(profile.getCasualtiesInflicted()).isEqualByComparingTo("27.5");
    assertThat(profile.getProcessedAwardIds())
        .containsExactly("battle-4/group-2", "battle-4/group-3");
  }

  @Test
  void savesAndReloadsStatisticsAndProcessedAwardIds() throws Exception {
    final RoguelikeProfileStore store = new RoguelikeProfileStore(temporaryDirectory);
    final RoguelikeProfile profile = new RoguelikeProfile("Japan");
    profile.recordNewLife();
    profile.recordTurns(12);
    profile.awardCasualties(
        "run-2/battle-8/aa",
        Map.of("aaGun", new BigDecimal("100.25")),
        false,
        new BigDecimal("100.25"));

    store.save(profile);
    final RoguelikeProfile loaded = store.load("Japan");

    assertThat(loaded.getLivesUsed()).isEqualTo(1);
    assertThat(loaded.getTotalTurns()).isEqualTo(12);
    assertThat(loaded.getHighestUpgradeLevel()).isEqualTo(1);
    assertThat(loaded.getProgression("aaGun").getDefenceXp()).isEqualByComparingTo("100.25");
    assertThat(
            loaded.awardCasualties(
                "run-2/battle-8/aa",
                Map.of("aaGun", new BigDecimal("100.25")),
                false,
                new BigDecimal("100.25")))
        .isFalse();
  }

  @Test
  void completedCampaignTurnsAreIdempotentAndPersisted() throws Exception {
    final RoguelikeProfileStore store = new RoguelikeProfileStore(temporaryDirectory);
    final RoguelikeProfile profile = new RoguelikeProfile("USA");

    assertThat(profile.recordCompletedTurn("run-a", 1)).isTrue();
    assertThat(profile.recordCompletedTurn("run-a", 1)).isFalse();
    assertThat(profile.recordCompletedTurn("run-a", 2)).isTrue();
    assertThat(profile.recordCompletedTurn("run-b", 1)).isTrue();
    store.save(profile);

    final RoguelikeProfile loaded = store.load("USA");
    assertThat(loaded.getTotalTurns()).isEqualTo(3);
    assertThat(loaded.recordCompletedTurn("run-a", 2)).isFalse();
    assertThat(loaded.recordCompletedTurn("run-b", 1)).isFalse();
    assertThat(loaded.recordCompletedTurn("run-b", 2)).isTrue();
    assertThat(loaded.getTotalTurns()).isEqualTo(4);
  }

  @Test
  void runOutcomesAreCountedOnceAndPersisted() throws Exception {
    final RoguelikeProfileStore store = new RoguelikeProfileStore(temporaryDirectory);
    final RoguelikeProfile profile = new RoguelikeProfile("Germany");

    assertThat(profile.recordRunOutcome("life-1", false)).isTrue();
    assertThat(profile.recordRunOutcome("life-1", true)).isFalse();
    assertThat(profile.recordRunOutcome("life-2", true)).isTrue();
    store.save(profile);

    final RoguelikeProfile loaded = store.load("Germany");
    assertThat(loaded.getLivesWon()).isEqualTo(1);
    assertThat(loaded.getLivesLost()).isEqualTo(1);
    assertThat(loaded.recordRunOutcome("life-1", true)).isFalse();
    assertThat(loaded.recordRunOutcome("life-2", false)).isFalse();
    assertThat(loaded.recordRunOutcome("life-3", false)).isTrue();
    assertThat(loaded.getLivesLost()).isEqualTo(2);
  }

  @Test
  void missingProfileStartsEmpty() throws Exception {
    final RoguelikeProfile profile =
        new RoguelikeProfileStore(temporaryDirectory).load("Germany");

    assertThat(profile.getLivesUsed()).isZero();
    assertThat(profile.getUnitTypes()).isEmpty();
    assertThat(profile.getProcessedAwardIds()).isEmpty();
  }
}
