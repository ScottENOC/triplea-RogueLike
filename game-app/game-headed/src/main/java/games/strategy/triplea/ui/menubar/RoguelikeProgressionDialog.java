package games.strategy.triplea.ui.menubar;

import games.strategy.engine.data.GameData;
import games.strategy.triplea.roguelike.RoguelikeProfile;
import games.strategy.triplea.roguelike.RoguelikeProfile.UnitTypeProgression;
import games.strategy.triplea.roguelike.RoguelikeProfileStore;
import games.strategy.triplea.roguelike.RoguelikeRunState;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/** Displays the selected country's persistent roguelike progression during an active run. */
final class RoguelikeProgressionDialog {
  private RoguelikeProgressionDialog() {}

  static void show(final Component parent, final GameData gameData) {
    if (!RoguelikeRunState.isActive(gameData)) {
      return;
    }
    final Object value =
        gameData.getProperties().get(RoguelikeRunState.GAME_PROPERTY_KEY);
    if (!(value instanceof RoguelikeRunState runState)) {
      return;
    }

    final RoguelikeProfile profile;
    try {
      profile = new RoguelikeProfileStore().load(runState.getPlayerName());
    } catch (final IOException e) {
      JOptionPane.showMessageDialog(
          parent,
          "Unable to read the roguelike profile: " + e.getMessage(),
          "Roguelike Progression",
          JOptionPane.ERROR_MESSAGE);
      return;
    }

    final JPanel panel = new JPanel(new BorderLayout(0, 8));
    final JPanel summary = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
    summary.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
    summary.add(new JLabel("Country: " + profile.getCountry()));
    summary.add(new JLabel("Lives: " + profile.getLivesUsed()));
    summary.add(
        new JLabel(
            "Record: " + profile.getLivesWon() + " wins / " + profile.getLivesLost() + " losses"));
    summary.add(new JLabel("Turns: " + profile.getTotalTurns()));
    summary.add(
        new JLabel(
            "Casualty value: "
                + profile.getCasualtiesInflicted().stripTrailingZeros().toPlainString()));
    summary.add(new JLabel("Peak upgrade: " + profile.getHighestUpgradeLevel()));
    panel.add(summary, BorderLayout.NORTH);

    final DefaultTableModel model =
        new DefaultTableModel(
            new Object[] {
              "Unit type", "Attack XP", "Attack level", "Defence XP", "Defence level"
            },
            0) {
          @Override
          public boolean isCellEditable(final int row, final int column) {
            return false;
          }
        };
    for (final Map.Entry<String, UnitTypeProgression> entry : profile.getUnitTypes().entrySet()) {
      final UnitTypeProgression progression = entry.getValue();
      model.addRow(
          new Object[] {
            entry.getKey(),
            progression.getAttackXp().stripTrailingZeros().toPlainString(),
            progression.getAttackLevel() + " / " + RoguelikeProfile.MAX_UPGRADE_LEVEL,
            progression.getDefenceXp().stripTrailingZeros().toPlainString(),
            progression.getDefenceLevel() + " / " + RoguelikeProfile.MAX_UPGRADE_LEVEL
          });
    }
    final JTable table = new JTable(model);
    table.setFillsViewportHeight(true);
    table.setAutoCreateRowSorter(true);
    final JScrollPane scroll = new JScrollPane(table);
    scroll.setPreferredSize(
        new Dimension(720, Math.min(420, Math.max(150, model.getRowCount() * 24 + 36))));
    panel.add(scroll, BorderLayout.CENTER);

    if (model.getRowCount() == 0) {
      panel.add(new JLabel("No unit types have earned progression yet."), BorderLayout.SOUTH);
    }
    JOptionPane.showMessageDialog(
        parent,
        panel,
        "Roguelike Progression — " + profile.getCountry(),
        JOptionPane.PLAIN_MESSAGE);
  }
}
