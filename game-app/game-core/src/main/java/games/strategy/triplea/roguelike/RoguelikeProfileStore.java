package games.strategy.triplea.roguelike;

import games.strategy.engine.ClientFileSystemHelper;
import games.strategy.triplea.roguelike.RoguelikeProfile.UnitTypeProgression;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;

/**
 * Stores permanent roguelike profiles outside ordinary game saves.
 *
 * <p>Each starting country has its own properties file below the user's TripleA data directory.
 * Writes use a temporary sibling file and an atomic replace where the filesystem supports it.
 */
public final class RoguelikeProfileStore {
  private static final String FORMAT_VERSION = "1";
  private static final String FORMAT_VERSION_KEY = "formatVersion";
  private static final String COUNTRY_KEY = "country";
  private static final String LIVES_KEY = "livesUsed";
  private static final String TURNS_KEY = "totalTurns";
  private static final String CASUALTIES_KEY = "casualtiesInflicted";
  private static final String HIGHEST_UPGRADE_KEY = "highestUpgradeLevel";
  private static final String UNIT_TYPES_KEY = "unitTypes";
  private static final String AWARD_IDS_KEY = "processedAwardIds";
  private static final String TURN_IDS_KEY = "processedTurnIds";
  private static final String WINS_KEY = "livesWon";
  private static final String LOSSES_KEY = "livesLost";
  private static final String OUTCOME_RUN_IDS_KEY = "processedOutcomeRunIds";
  private static final String ATTACK_XP_SUFFIX = ".attackXp";
  private static final String DEFENCE_XP_SUFFIX = ".defenceXp";

  private final Path profilesDirectory;

  /** Creates a store in the user's persistent TripleA data directory. */
  public RoguelikeProfileStore() {
    this(ClientFileSystemHelper.getUserRootFolder().resolve("roguelike").resolve("profiles"));
  }

  /** Visible for tests and tools that need an isolated profile directory. */
  public RoguelikeProfileStore(final Path profilesDirectory) {
    this.profilesDirectory = profilesDirectory;
  }

  public synchronized RoguelikeProfile load(final String country) throws IOException {
    final Path profilePath = profilePath(country);
    if (!Files.exists(profilePath)) {
      return new RoguelikeProfile(country);
    }

    final Properties properties = new Properties();
    try (InputStream input = Files.newInputStream(profilePath)) {
      properties.load(input);
    }

    final String version = properties.getProperty(FORMAT_VERSION_KEY);
    if (!FORMAT_VERSION.equals(version)) {
      throw new IOException("Unsupported roguelike profile format: " + version);
    }
    if (!country.equals(properties.getProperty(COUNTRY_KEY))) {
      throw new IOException("Profile country does not match requested country: " + country);
    }

    final RoguelikeProfile profile = new RoguelikeProfile(country);
    try {
      profile.restoreStatistics(
          Long.parseLong(properties.getProperty(LIVES_KEY, "0")),
          Long.parseLong(properties.getProperty(TURNS_KEY, "0")),
          Long.parseLong(properties.getProperty(WINS_KEY, "0")),
          Long.parseLong(properties.getProperty(LOSSES_KEY, "0")),
          new BigDecimal(properties.getProperty(CASUALTIES_KEY, "0")),
          Integer.parseInt(properties.getProperty(HIGHEST_UPGRADE_KEY, "0")));

      for (final String encodedType : splitList(properties.getProperty(UNIT_TYPES_KEY, ""))) {
        final String unitType = decode(encodedType);
        profile.restoreUnitType(
            unitType,
            new BigDecimal(
                properties.getProperty(unitTypeKey(encodedType, ATTACK_XP_SUFFIX), "0")),
            new BigDecimal(
                properties.getProperty(unitTypeKey(encodedType, DEFENCE_XP_SUFFIX), "0")));
      }
      for (final String encodedAward : splitList(properties.getProperty(AWARD_IDS_KEY, ""))) {
        profile.restoreProcessedAward(decode(encodedAward));
      }
      for (final String encodedTurn : splitList(properties.getProperty(TURN_IDS_KEY, ""))) {
        profile.restoreProcessedTurn(decode(encodedTurn));
      }
      for (final String encodedRun : splitList(properties.getProperty(OUTCOME_RUN_IDS_KEY, ""))) {
        profile.restoreProcessedOutcomeRun(decode(encodedRun));
      }
    } catch (final IllegalArgumentException e) {
      throw new IOException("Invalid roguelike profile data for " + country, e);
    }
    return profile;
  }

  public synchronized void save(final RoguelikeProfile profile) throws IOException {
    final Properties properties = new Properties();
    properties.setProperty(FORMAT_VERSION_KEY, FORMAT_VERSION);
    properties.setProperty(COUNTRY_KEY, profile.getCountry());
    properties.setProperty(LIVES_KEY, Long.toString(profile.getLivesUsed()));
    properties.setProperty(TURNS_KEY, Long.toString(profile.getTotalTurns()));
    properties.setProperty(WINS_KEY, Long.toString(profile.getLivesWon()));
    properties.setProperty(LOSSES_KEY, Long.toString(profile.getLivesLost()));
    properties.setProperty(CASUALTIES_KEY, profile.getCasualtiesInflicted().toPlainString());
    properties.setProperty(HIGHEST_UPGRADE_KEY, Integer.toString(profile.getHighestUpgradeLevel()));

    final TreeSet<String> encodedTypes = new TreeSet<>();
    for (final Map.Entry<String, UnitTypeProgression> entry : profile.getUnitTypes().entrySet()) {
      final String encodedType = encode(entry.getKey());
      encodedTypes.add(encodedType);
      properties.setProperty(
          unitTypeKey(encodedType, ATTACK_XP_SUFFIX),
          entry.getValue().getAttackXp().toPlainString());
      properties.setProperty(
          unitTypeKey(encodedType, DEFENCE_XP_SUFFIX),
          entry.getValue().getDefenceXp().toPlainString());
    }
    properties.setProperty(UNIT_TYPES_KEY, String.join(",", encodedTypes));

    final TreeSet<String> encodedAwards = new TreeSet<>();
    profile.getProcessedAwardIds().forEach(id -> encodedAwards.add(encode(id)));
    properties.setProperty(AWARD_IDS_KEY, String.join(",", encodedAwards));

    final TreeSet<String> encodedTurns = new TreeSet<>();
    profile.getProcessedTurnIds().forEach(id -> encodedTurns.add(encode(id)));
    properties.setProperty(TURN_IDS_KEY, String.join(",", encodedTurns));

    final TreeSet<String> encodedOutcomes = new TreeSet<>();
    profile.getProcessedOutcomeRunIds().forEach(id -> encodedOutcomes.add(encode(id)));
    properties.setProperty(OUTCOME_RUN_IDS_KEY, String.join(",", encodedOutcomes));

    Files.createDirectories(profilesDirectory);
    final Path destination = profilePath(profile.getCountry());
    final Path temporary = Files.createTempFile(profilesDirectory, "profile-", ".tmp");
    try {
      try (OutputStream output = Files.newOutputStream(temporary)) {
        properties.store(output, "TripleA roguelike profile");
      }
      try {
        Files.move(
            temporary,
            destination,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING);
      } catch (final AtomicMoveNotSupportedException e) {
        Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  private Path profilePath(final String country) {
    if (country == null || country.isBlank()) {
      throw new IllegalArgumentException("country must not be blank");
    }
    return profilesDirectory.resolve(encode(country) + ".properties");
  }

  private static String unitTypeKey(final String encodedType, final String suffix) {
    return "unitType." + encodedType + suffix;
  }

  private static String encode(final String value) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(value.getBytes(StandardCharsets.UTF_8));
  }

  private static String decode(final String value) {
    return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
  }

  private static List<String> splitList(final String value) {
    if (value.isBlank()) {
      return List.of();
    }
    return Arrays.asList(value.split(","));
  }
}
