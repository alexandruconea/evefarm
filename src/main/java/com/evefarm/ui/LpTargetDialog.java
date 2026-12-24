package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.GridLayout;
import java.awt.Window;

public final class LpTargetDialog extends JDialog {

    private final SettingsDao settingsDao;
    private final JSpinner targetSpinner = new JSpinner(new SpinnerNumberModel(500.0, 0.0, 1_000_000_000.0, 50.0));
    private final Runnable onSaved;

    public LpTargetDialog(Window owner, SettingsDao settingsDao, Runnable onSaved) {
        super(owner, "Set ISK/LP Target", ModalityType.APPLICATION_MODAL);
        this.settingsDao = settingsDao;
        this.onSaved = onSaved;

        double current = settingsDao.getDouble(SettingsDao.LP_STORE_TARGET_ISK_PER_LP,
                SettingsDao.DEFAULT_LP_STORE_TARGET_ISK_PER_LP);
        targetSpinner.setValue(current);
        Inputs.amount(targetSpinner, "ISK/LP");

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        JLabel targetLabel = new JLabel("Target ISK/LP:");
        String help = "Offers at or above this are shown in green in the ISK/LP columns; offers below it are shown "
                + "in red. Set it to 0 to turn the coloring off.";
        targetLabel.setToolTipText(help);
        targetSpinner.setToolTipText(help);
        form.add(targetLabel);
        form.add(targetSpinner);

        Dialogs.fill(this, form, Dialogs.confirming(this, Dialogs.save(this::save), Dialogs.cancel(this)));
        pack();
        setLocationRelativeTo(owner);
    }

    private void save() {
        double value = ((Number) targetSpinner.getValue()).doubleValue();
        settingsDao.set(SettingsDao.LP_STORE_TARGET_ISK_PER_LP, String.valueOf(value));
        dispose();
        onSaved.run();
    }
}
