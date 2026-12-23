package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.PriceMode;
import com.evefarm.service.PriceService;
import com.evefarm.util.AppPaths;
import com.evefarm.util.Browser;
import com.evefarm.util.Platform;
import com.evefarm.util.TokenCipher;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.io.File;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SettingsDialog extends JDialog {

    private static final Logger LOG = Logger.getLogger(SettingsDialog.class.getName());
    private static final int FIELD_WIDTH = 320;
    private static final int MIN_BACKUP_PASSWORD = 8;

    private final SettingsDao settingsDao;
    private static final List<String> THEME_KEYS = themeKeys(Platform.isWindows());
    private final JComboBox<String> themeCombo = new JComboBox<>(themeNames(Platform.isWindows()));
    private final JComboBox<String> priceProviderCombo = new JComboBox<>(new String[]{
            "CCP (ESI, global average)", "Fuzzwork (Jita 4-4 sell price)", "Janice (Jita 4-4, requires API key)"});
    private final JPasswordField janiceApiKeyField = new JPasswordField();
    private String unreadableJaniceKey;
    private String unreadableBackupPassword;
    private final JButton janiceGetApiKeyButton = new JButton("How do I get one?");
    private final JComboBox<PriceMode> defaultPriceCombo = new JComboBox<>(PriceMode.values());
    private final JTextField gameLogDirectoryField = new JTextField();
    private final JButton gameLogDirectoryBrowseButton = new JButton("Browse...");
    private final JTextField backupCopyDirectoryField = new JTextField();
    private final JButton backupCopyDirectoryBrowseButton = new JButton("Browse...");
    private final JPasswordField backupPasswordField = new JPasswordField();
    private final JPasswordField backupPasswordRepeatField = new JPasswordField();
    private final JCheckBox updateCheckBox = new JCheckBox("Check for new versions automatically");
    private final JCheckBox notifyJobsBox = new JCheckBox("Industry jobs that are ready");
    private final JCheckBox notifyOrdersBox = new JCheckBox("Market orders that are outbid");
    private final JCheckBox notifySkillsBox = new JCheckBox("Skill queues that end within 24 hours");
    private final JCheckBox notifyContractsBox = new JCheckBox("Your contracts: accepted, or expiring within 24 hours");
    private final JCheckBox notifyLpTargetBox = new JCheckBox("LP Store purchases back at their target price");
    private final JCheckBox soundsBox = new JCheckBox("Play a sound when the mouse moves over or clicks a button");
    private final JSlider volumeSlider = new JSlider(0, 100, UiSounds.DEFAULT_VOLUME);

    static List<String> themeKeys(boolean windows) {
        return windows ? List.of(SettingsDao.DEFAULT_LAF_THEME, "flatlaf-dark", "eve", "adwaita",
                SettingsDao.WINDOWS_CLASSIC_THEME)
                : List.of(SettingsDao.DEFAULT_LAF_THEME, "flatlaf-dark", "eve", "adwaita");
    }

    static String[] themeNames(boolean windows) {
        return windows ? new String[]{"Light", "Dark", "EVE", "Adwaita", "Windows Classic"}
                : new String[]{"Light", "Dark", "EVE", "Adwaita"};
    }

    public SettingsDialog(Frame owner, SettingsDao settingsDao) {
        super(owner, "Settings", true);
        this.settingsDao = settingsDao;

        setLayout(new BorderLayout());
        add(buildForm(), BorderLayout.CENTER);
        add(buildButtons(), BorderLayout.SOUTH);

        loadCurrentValues();
        soundsBox.addActionListener(e -> {
            volumeSlider.setEnabled(soundsBox.isSelected());
            if (soundsBox.isSelected()) {
                UiSounds.preview(volumeSlider.getValue());
            }
        });
        volumeSlider.addChangeListener(e -> {
            if (!volumeSlider.getValueIsAdjusting()) {
                UiSounds.preview(volumeSlider.getValue());
            }
        });
        pack();
        setLocationRelativeTo(owner);
    }

    private JPanel buildForm() {
        ComboSizing.fix(themeCombo, FIELD_WIDTH);
        ComboSizing.fix(priceProviderCombo, FIELD_WIDTH);
        ComboSizing.fix(defaultPriceCombo, FIELD_WIDTH);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(12, 12, 12, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;

        int row = 0;

        addRow(panel, c, row++, "Theme:", themeCombo);
        addRow(panel, c, row++, "Price provider:", priceProviderCombo);

        JPanel janiceKeyPanel = new JPanel(new BorderLayout(4, 0));
        ComboSizing.fix(janiceKeyPanel, FIELD_WIDTH);
        janiceKeyPanel.add(janiceApiKeyField, BorderLayout.CENTER);
        janiceKeyPanel.add(janiceGetApiKeyButton, BorderLayout.EAST);
        addRow(panel, c, row++, "Janice API key:", janiceKeyPanel);

        addRow(panel, c, row++, "Default price:", defaultPriceCombo);

        JPanel gameLogPanel = new JPanel(new BorderLayout(4, 0));
        ComboSizing.fix(gameLogPanel, FIELD_WIDTH);
        gameLogPanel.add(gameLogDirectoryField, BorderLayout.CENTER);
        gameLogPanel.add(gameLogDirectoryBrowseButton, BorderLayout.EAST);
        String gameLogTip = "Where EVE writes its Gamelogs, used by NPC Kills and the Abyss voice. "
                + "Usually found by itself";
        gameLogDirectoryField.setToolTipText(gameLogTip);
        gameLogDirectoryBrowseButton.setToolTipText(gameLogTip);
        addRow(panel, c, row++, "Gamelogs folder:", gameLogPanel);

        JPanel backupCopyPanel = new JPanel(new BorderLayout(4, 0));
        ComboSizing.fix(backupCopyPanel, FIELD_WIDTH);
        backupCopyPanel.add(backupCopyDirectoryField, BorderLayout.CENTER);
        backupCopyPanel.add(backupCopyDirectoryBrowseButton, BorderLayout.EAST);
        String backupTip = "Automatic backups run once a day to " + AppPaths.backupDir() + " (last 7 days + one "
                + "per month for 12 months) - always, no setup needed. The extra folder is optional: any folder on "
                + "another drive, a USB stick or a OneDrive/Google Drive folder gets a second copy. Restore any of "
                + "them with Options > Restore Data.";
        backupCopyDirectoryField.setToolTipText(backupTip);
        backupCopyDirectoryBrowseButton.setToolTipText(backupTip);
        addRow(panel, c, row++, "Extra backup copy folder:", backupCopyPanel);

        ComboSizing.fix(backupPasswordField, FIELD_WIDTH);
        ComboSizing.fix(backupPasswordRepeatField, FIELD_WIDTH);
        String backupPasswordTip = "Your backups also keep your EVE logins, protected with this password, so a backup "
                + "restored on another computer needs no characters added again. Without it, the logins in a backup "
                + "work only on this computer. At least " + MIN_BACKUP_PASSWORD + " characters - EVE Farm can't "
                + "recover a forgotten password.";
        backupPasswordField.setToolTipText(backupPasswordTip);
        backupPasswordRepeatField.setToolTipText(backupPasswordTip);
        addRow(panel, c, row++, "Backup password:", backupPasswordField);
        addRow(panel, c, row++, "Repeat password:", backupPasswordRepeatField);
        addRow(panel, c, row++, "Updates:", updateCheckBox);

        JPanel notificationsPanel = new JPanel(new GridLayout(0, 1));
        notificationsPanel.add(notifyJobsBox);
        notificationsPanel.add(notifyOrdersBox);
        notificationsPanel.add(notifySkillsBox);
        notificationsPanel.add(notifyContractsBox);
        notificationsPanel.add(notifyLpTargetBox);
        for (JCheckBox box : List.of(notifyJobsBox, notifyOrdersBox, notifySkillsBox, notifyContractsBox,
                notifyLpTargetBox)) {
            box.setToolTipText("A desktop notification, checked every 15 minutes while EVE Farm runs");
        }
        c.anchor = GridBagConstraints.NORTHWEST;
        addRow(panel, c, row++, "Notifications:", notificationsPanel);

        soundsBox.setToolTipText("A short tick when the mouse moves over a button, a tab or a menu, and a click "
                + "when you press it");
        volumeSlider.setToolTipText("How loud the sounds are. Moving it plays the click");
        JPanel volumeRow = new JPanel(new BorderLayout(8, 0));
        volumeRow.add(new JLabel("Volume:"), BorderLayout.WEST);
        volumeRow.add(volumeSlider, BorderLayout.CENTER);
        JPanel soundsPanel = new JPanel(new GridLayout(0, 1, 0, 2));
        soundsPanel.add(soundsBox);
        soundsPanel.add(volumeRow);
        addRow(panel, c, row, "Sounds:", soundsPanel);
        c.anchor = GridBagConstraints.WEST;

        priceProviderCombo.addActionListener(e -> updateJaniceFieldEnabled());
        janiceGetApiKeyButton.addActionListener(e -> showJaniceApiKeyHelp());
        gameLogDirectoryBrowseButton.addActionListener(e -> browseForGameLogDirectory());
        backupCopyDirectoryBrowseButton.addActionListener(e -> browseForBackupCopyDirectory());

        return panel;
    }

    private void updateJaniceFieldEnabled() {
        boolean janiceSelected = priceProviderCombo.getSelectedIndex() == 2;
        janiceApiKeyField.setEnabled(janiceSelected);
        janiceGetApiKeyButton.setEnabled(janiceSelected);
    }

    private void browseForGameLogDirectory() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("EVE Gamelogs folder");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setFileHidingEnabled(false);
        String current = gameLogDirectoryField.getText().trim();
        if (!current.isEmpty()) {
            chooser.setCurrentDirectory(new File(current));
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            gameLogDirectoryField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void browseForBackupCopyDirectory() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Extra backup copy folder");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        String current = backupCopyDirectoryField.getText().trim();
        if (!current.isEmpty()) {
            chooser.setCurrentDirectory(new File(current));
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            backupCopyDirectoryField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void showJaniceApiKeyHelp() {
        String discordUrl = "https://discord.gg/7McHR3r";
        int result = JOptionPane.showConfirmDialog(this,
                "Janice has no public/anonymous API - every account needs its own personal key.\n"
                        + "Request one by messaging the Janice team on their Discord: " + discordUrl + "\n\n"
                        + "Open that link now?",
                "Janice API Key", JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
        if (result == JOptionPane.YES_OPTION) {
            try {
                Browser.open(discordUrl);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Couldn't open the browser:\n" + discordUrl,
                        "Janice API Key", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private void addRow(JPanel panel, GridBagConstraints c, int row, String label, Component field) {
        c.gridx = 0;
        c.gridy = row;
        panel.add(new JLabel(label), c);
        c.gridx = 1;
        panel.add(field, c);
    }

    private JPanel buildButtons() {
        JPanel panel = new JPanel();
        JButton save = new JButton("Save", Icons.SAVE);
        save.addActionListener(e -> save());
        JButton cancel = new JButton("Cancel", Icons.CANCEL);
        cancel.addActionListener(e -> dispose());
        panel.add(ButtonSizing.row(6, save, cancel));
        return panel;
    }

    private void loadCurrentValues() {
        themeCombo.setSelectedIndex(Math.max(0,
                THEME_KEYS.indexOf(settingsDao.getOrDefault(SettingsDao.LAF_THEME, SettingsDao.DEFAULT_LAF_THEME))));
        String provider = settingsDao.getOrDefault(SettingsDao.PRICE_PROVIDER, PriceService.PROVIDER_CCP);
        priceProviderCombo.setSelectedIndex(providerIndex(provider));
        String storedJaniceKey = settingsDao.getOrDefault(SettingsDao.JANICE_API_KEY, "");
        try {
            janiceApiKeyField.setText(TokenCipher.decrypt(storedJaniceKey));
        } catch (IllegalStateException e) {
            LOG.log(Level.WARNING, "The saved Janice API key couldn't be read", e);
            unreadableJaniceKey = storedJaniceKey;
            janiceApiKeyField.setText("");
        }
        updateJaniceFieldEnabled();
        String priceMode = settingsDao.getOrDefault(SettingsDao.DEFAULT_PRICE_MODE, PriceMode.SELL_AVG.name());
        try {
            defaultPriceCombo.setSelectedItem(PriceMode.valueOf(priceMode));
        } catch (IllegalArgumentException e) {
            defaultPriceCombo.setSelectedItem(PriceMode.SELL_AVG);
        }
        gameLogDirectoryField.setText(AppPaths.gameLogDirectory(
                settingsDao.get(SettingsDao.GAMELOG_DIRECTORY).orElse(null)).toString());
        backupCopyDirectoryField.setText(settingsDao.getOrDefault(SettingsDao.BACKUP_COPY_DIRECTORY, ""));
        String storedBackupPassword = settingsDao.getOrDefault(SettingsDao.BACKUP_PASSWORD, "");
        try {
            String backupPassword = TokenCipher.decrypt(storedBackupPassword);
            backupPasswordField.setText(backupPassword);
            backupPasswordRepeatField.setText(backupPassword);
        } catch (IllegalStateException e) {
            LOG.log(Level.WARNING, "The saved backup password couldn't be read", e);
            unreadableBackupPassword = storedBackupPassword;
        }
        updateCheckBox.setSelected(!"false".equals(settingsDao.getOrDefault(SettingsDao.UPDATE_AUTO_CHECK, "true")));
        notifyJobsBox.setSelected(isOn(SettingsDao.NOTIFY_INDUSTRY_JOBS));
        notifyOrdersBox.setSelected(isOn(SettingsDao.NOTIFY_OUTBID_ORDERS));
        notifySkillsBox.setSelected(isOn(SettingsDao.NOTIFY_SKILL_QUEUE));
        notifyContractsBox.setSelected(isOn(SettingsDao.NOTIFY_CONTRACTS));
        notifyLpTargetBox.setSelected(isOn(SettingsDao.NOTIFY_LP_TARGET));
        soundsBox.setSelected("true".equals(settingsDao.getOrDefault(SettingsDao.UI_SOUNDS, "false")));
        volumeSlider.setValue(settingsDao.getInt(SettingsDao.UI_SOUND_VOLUME, UiSounds.DEFAULT_VOLUME));
        volumeSlider.setEnabled(soundsBox.isSelected());
    }

    private boolean isOn(String key) {
        return !"false".equals(settingsDao.getOrDefault(key, "true"));
    }

    private int providerIndex(String provider) {
        if (PriceService.PROVIDER_FUZZWORK.equals(provider)) {
            return 1;
        }
        if (PriceService.PROVIDER_JANICE.equals(provider)) {
            return 2;
        }
        return 0;
    }

    static String toStore(String typed, String unreadable) {
        if (typed.isEmpty()) {
            return unreadable == null ? "" : unreadable;
        }
        return TokenCipher.encrypt(typed);
    }

    private void save() {
        String janiceKey = new String(janiceApiKeyField.getPassword()).trim();
        String storedJaniceKey;
        try {
            storedJaniceKey = toStore(janiceKey, unreadableJaniceKey);
        } catch (IllegalStateException e) {
            JOptionPane.showMessageDialog(this, "The Janice API key couldn't be saved:\n" + e.getMessage(),
                    "Settings", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String backupPassword = new String(backupPasswordField.getPassword());
        if (!backupPassword.equals(new String(backupPasswordRepeatField.getPassword()))) {
            Inputs.reject(backupPasswordRepeatField, "The two backup passwords are different. Type the same "
                    + "password in both fields");
            return;
        }
        if (!backupPassword.isEmpty() && backupPassword.length() < MIN_BACKUP_PASSWORD) {
            Inputs.reject(backupPasswordField, "The backup password needs at least " + MIN_BACKUP_PASSWORD
                    + " characters");
            return;
        }
        String storedBackupPassword;
        try {
            storedBackupPassword = toStore(backupPassword, unreadableBackupPassword);
        } catch (IllegalStateException e) {
            JOptionPane.showMessageDialog(this, "The backup password couldn't be saved:\n" + e.getMessage(),
                    "Settings", JOptionPane.WARNING_MESSAGE);
            return;
        }
        settingsDao.set(SettingsDao.LAF_THEME, THEME_KEYS.get(themeCombo.getSelectedIndex()));
        String provider = switch (priceProviderCombo.getSelectedIndex()) {
            case 1 -> PriceService.PROVIDER_FUZZWORK;
            case 2 -> PriceService.PROVIDER_JANICE;
            default -> PriceService.PROVIDER_CCP;
        };
        settingsDao.set(SettingsDao.PRICE_PROVIDER, provider);
        settingsDao.set(SettingsDao.JANICE_API_KEY, storedJaniceKey);
        PriceMode priceMode = (PriceMode) defaultPriceCombo.getSelectedItem();
        settingsDao.set(SettingsDao.DEFAULT_PRICE_MODE, priceMode.name());
        String gameLogDirectory = gameLogDirectoryField.getText().trim();
        settingsDao.set(SettingsDao.GAMELOG_DIRECTORY,
                gameLogDirectory.equals(AppPaths.defaultGameLogDirectory().toString()) ? "" : gameLogDirectory);
        settingsDao.set(SettingsDao.BACKUP_COPY_DIRECTORY, backupCopyDirectoryField.getText().trim());
        settingsDao.set(SettingsDao.BACKUP_PASSWORD, storedBackupPassword);
        settingsDao.set(SettingsDao.UPDATE_AUTO_CHECK, String.valueOf(updateCheckBox.isSelected()));
        settingsDao.set(SettingsDao.NOTIFY_INDUSTRY_JOBS, String.valueOf(notifyJobsBox.isSelected()));
        settingsDao.set(SettingsDao.NOTIFY_OUTBID_ORDERS, String.valueOf(notifyOrdersBox.isSelected()));
        settingsDao.set(SettingsDao.NOTIFY_SKILL_QUEUE, String.valueOf(notifySkillsBox.isSelected()));
        settingsDao.set(SettingsDao.NOTIFY_CONTRACTS, String.valueOf(notifyContractsBox.isSelected()));
        settingsDao.set(SettingsDao.NOTIFY_LP_TARGET, String.valueOf(notifyLpTargetBox.isSelected()));
        settingsDao.set(SettingsDao.UI_SOUNDS, String.valueOf(soundsBox.isSelected()));
        settingsDao.set(SettingsDao.UI_SOUND_VOLUME, String.valueOf(volumeSlider.getValue()));
        UiSounds.apply(soundsBox.isSelected(), volumeSlider.getValue());

        JOptionPane.showMessageDialog(this,
                "Saved. Restart EVE Farm for theme changes to take effect. For price provider or "
                        + "default price changes, click Now next to Market Prices in Update > Update... to load "
                        + "the new prices right away.\n\n"
                        + "Note: \"Default price\" only affects Fuzzwork/Janice - CCP has no buy/sell "
                        + "breakdown to choose from.",
                "Settings saved", JOptionPane.INFORMATION_MESSAGE);
        dispose();
    }
}
