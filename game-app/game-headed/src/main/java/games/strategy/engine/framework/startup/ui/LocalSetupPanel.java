package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.framework.startup.launcher.ILauncher;
import games.strategy.engine.framework.startup.launcher.LocalLauncher;
import games.strategy.engine.framework.startup.mc.HeadedLaunchAction;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.triplea.roguelike.RoguelikeProfile;
import games.strategy.triplea.roguelike.RoguelikeProfileStore;
import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.Observable;
import java.util.Observer;
import java.util.Optional;
import javax.swing.Action;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.triplea.game.startup.SetupModel;
import org.triplea.swing.SwingAction;

/** Setup panel when hosting a local game. */
public class LocalSetupPanel extends SetupPanel implements Observer {
  private static final long serialVersionUID = 2284030734590389060L;
  private final GameSelectorModel gameSelectorModel;
  private final List<PlayerSelectorRow> playerTypes = new ArrayList<>();
  private final JCheckBox roguelikeMode = new JCheckBox("Roguelike mode");
  private final JComboBox<String> startingCountry = new JComboBox<>();
  private final JLabel profileSummary = new JLabel("Profile: select a starting country");

  public LocalSetupPanel(final GameSelectorModel model) {
    gameSelectorModel = model;
    roguelikeMode.addActionListener(
        e -> {
          startingCountry.setEnabled(roguelikeMode.isSelected());
          profileSummary.setVisible(roguelikeMode.isSelected());
          fireListener();
        });
    startingCountry.addActionListener(
        e -> {
          updateProfileSummary();
          fireListener();
        });
    layoutPlayerComponents(this, playerTypes, gameSelectorModel.getGameData());
    addRoguelikeControls();
    setupListeners();
  }

  private void setupListeners() {
    gameSelectorModel.addObserver(this);
  }

  private void addRoguelikeControls() {
    if (gameSelectorModel.getGameData() == null) {
      return;
    }
    final String previousSelection = (String) startingCountry.getSelectedItem();
    startingCountry.removeAllItems();
    gameSelectorModel.getGameData().getPlayerList().getPlayers().stream()
        .filter(player -> !player.isHidden())
        .map(player -> player.getName())
        .forEach(startingCountry::addItem);
    if (previousSelection != null) {
      for (int index = 0; index < startingCountry.getItemCount(); index++) {
        if (previousSelection.equals(startingCountry.getItemAt(index))) {
          startingCountry.setSelectedItem(previousSelection);
          break;
        }
      }
    }
    startingCountry.setEnabled(roguelikeMode.isSelected());
    profileSummary.setVisible(roguelikeMode.isSelected());
    updateProfileSummary();

    final JPanel controls = new JPanel();
    controls.add(roguelikeMode);
    controls.add(new JLabel("Starting country:"));
    controls.add(startingCountry);
    add(
        controls,
        new GridBagConstraints(
            0,
            playerTypes.size() + 3,
            4,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(10, 5, 5, 5),
            0,
            0));
    add(
        profileSummary,
        new GridBagConstraints(
            0,
            playerTypes.size() + 4,
            4,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(0, 10, 5, 5),
            0,
            0));
    revalidate();
    repaint();
  }

  private void updateProfileSummary() {
    final String country = (String) startingCountry.getSelectedItem();
    if (country == null) {
      profileSummary.setText("Profile: select a starting country");
      return;
    }
    try {
      final RoguelikeProfile profile = new RoguelikeProfileStore().load(country);
      profileSummary.setText(
          "Profile — lives: "
              + profile.getLivesUsed()
              + " ("
              + profile.getLivesWon()
              + " wins / "
              + profile.getLivesLost()
              + " losses), turns: "
              + profile.getTotalTurns()
              + ", casualties: "
              + profile.getCasualtiesInflicted().stripTrailingZeros().toPlainString()
              + ", highest upgrade: "
              + profile.getHighestUpgradeLevel());
    } catch (final java.io.IOException e) {
      profileSummary.setText("Profile unavailable: " + e.getMessage());
    }
  }

  @Override
  public List<Action> getUserActions() {
    return List.of();
  }

  @Override
  public boolean canGameStart() {
    if (gameSelectorModel.getGameData() == null) {
      return false;
    }
    if (roguelikeMode.isSelected() && startingCountry.getSelectedItem() == null) {
      return false;
    }
    return playerTypes.stream().anyMatch(PlayerSelectorRow::isPlayerEnabled);
  }

  @Override
  public void postStartGame() {
    SetupModel.clearPbfPbemInformation(gameSelectorModel.getGameData().getProperties());
  }

  @Override
  public void cancel() {
    gameSelectorModel.deleteObserver(this);
  }

  @Override
  public void update(final Observable o, final Object arg) {
    SwingAction.invokeNowOrLater(
        () -> {
          layoutPlayerComponents(this, playerTypes, gameSelectorModel.getGameData());
          addRoguelikeControls();
        });
  }

  @Override
  public Optional<ILauncher> getLauncher() {
    final String roguelikeCountry =
        roguelikeMode.isSelected() ? (String) startingCountry.getSelectedItem() : null;
    return Optional.of(
        LocalLauncher.create(
            gameSelectorModel,
            playerTypes,
            this,
            new HeadedLaunchAction(this),
            roguelikeCountry));
  }
}
