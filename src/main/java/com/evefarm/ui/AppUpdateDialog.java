package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.update.ReleaseInfo;
import com.evefarm.update.UpdateInstaller;
import com.evefarm.util.AppInfo;
import com.evefarm.util.Browser;
import com.evefarm.util.Text;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

final class AppUpdateDialog extends JDialog {

    private static final Logger LOG = Logger.getLogger(AppUpdateDialog.class.getName());

    private enum Phase { IDLE, UPDATING, CANCELLED, RESTARTING }

    private record Step(String text, long done, long total) {
    }

    private final AppContext appContext;
    private final ReleaseInfo release;
    private final Runnable exitApp;
    private final Optional<Path> installDir = UpdateInstaller.installDirectory();
    private final AtomicReference<Phase> phase = new AtomicReference<>(Phase.IDLE);
    private final JButton updateButton = new JButton();
    private final JButton pageButton = new JButton("Release Page", Icons.DOCUMENT);
    private final JButton skipButton = new JButton("Skip This Version", Icons.CLEAR);
    private final JButton laterButton = new JButton("Later", Icons.CANCEL);
    private final JProgressBar progressBar = new JProgressBar();
    private final JLabel statusLabel = new JLabel(" ");

    AppUpdateDialog(Frame owner, AppContext appContext, ReleaseInfo release, Runnable exitApp) {
        super(owner, "Update " + AppInfo.NAME, ModalityType.APPLICATION_MODAL);
        this.appContext = appContext;
        this.release = release;
        this.exitApp = exitApp;
        buildUi();
        pack();
        setLocationRelativeTo(owner);
    }

    private boolean hasSignedDownload() {
        return installDir.isPresent() && release.assetUrl() != null && release.signatureUrl() != null;
    }

    private boolean canInstallHere() {
        return hasSignedDownload() && appContext.updateInstaller.canInstall(installDir.get());
    }

    private Optional<String> installNote() {
        if (!hasSignedDownload()) {
            return Optional.empty();
        }
        Path dir = installDir.get();
        if (!canInstallHere()) {
            return Optional.of(AppInfo.NAME + " can't change " + dir + ", so it can't update itself. "
                    + "Download the new version and replace that folder with it.");
        }
        if (appContext.updateInstaller.needsAdministrator(dir)) {
            return Optional.of("Windows will ask you to allow the update, because only an administrator can change "
                    + dir + ".");
        }
        return Optional.empty();
    }

    private void buildUi() {
        JLabel header = new JLabel("<html><b>" + AppInfo.NAME + " " + release.version() + " is available.</b>"
                + "<br>You have " + AppInfo.version() + ".</html>");
        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.add(header, BorderLayout.NORTH);
        installNote().ifPresent(note -> top.add(new JLabel("<html><body style=\"width: 520px\">"
                + Text.escapeHtml(note) + "</body></html>", Icons.INFO, JLabel.LEADING), BorderLayout.CENTER));

        JEditorPane notes = new JEditorPane();
        notes.setEditable(false);
        notes.setContentType("text/html");
        notes.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        Font font = UIManager.getFont("Label.font");
        if (font != null) {
            notes.setFont(font);
        }
        notes.setMargin(new Insets(6, 8, 6, 8));
        notes.setText(MarkdownHtml.page(release.notes().isBlank() ? "No release notes." : release.notes(),
                notes.getFont(), linkColor()));
        notes.setCaretPosition(0);
        notes.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                openLink(e.getDescription());
            }
        });
        JScrollPane notesScroll = new JScrollPane(notes);
        notesScroll.setPreferredSize(new Dimension(560, 260));

        progressBar.setVisible(false);
        JPanel progress = new JPanel(new BorderLayout(0, 4));
        progress.add(progressBar, BorderLayout.NORTH);
        progress.add(statusLabel, BorderLayout.SOUTH);

        updateButton.setText(canInstallHere() ? "Update Now" : "Download");
        updateButton.setIcon(Icons.REFRESH);
        updateButton.addActionListener(e -> updateNow());
        updateButton.setToolTipText("Your data isn't touched by updating, and it's backed up first anyway");
        pageButton.addActionListener(e -> openReleasePage());
        skipButton.addActionListener(e -> {
            appContext.updateService.skip(release);
            dispose();
        });
        laterButton.addActionListener(e -> closeOrCancel());
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                closeOrCancel();
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.add(updateButton);
        buttons.add(pageButton);
        buttons.add(skipButton);
        buttons.add(laterButton);

        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.add(progress, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(top, BorderLayout.NORTH);
        content.add(notesScroll, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        setContentPane(content);
        getRootPane().setDefaultButton(updateButton);
    }

    private static Color linkColor() {
        for (String key : new String[]{"Hyperlink.linkColor", "Component.linkColor"}) {
            Color color = UIManager.getColor(key);
            if (color != null) {
                return color;
            }
        }
        return null;
    }

    private static void openLink(String url) {
        if (url == null || !MarkdownHtml.isWebUrl(url)) {
            return;
        }
        try {
            Browser.open(url);
        } catch (Exception e) {
            LOG.log(Level.INFO, "Couldn't open a link from the release notes", e);
        }
    }

    private void openReleasePage() {
        String page = release.pageUrl() != null && release.pageUrl().startsWith(AppInfo.HOME_PAGE + "/")
                ? release.pageUrl() : AppInfo.HOME_PAGE + "/releases";
        try {
            Browser.open(page);
        } catch (Exception e) {
            LOG.log(Level.INFO, "Couldn't open the release page", e);
        }
    }

    private void updateNow() {
        if (!canInstallHere()) {
            openReleasePage();
            dispose();
            return;
        }
        startProgress();
        new SwingWorker<Boolean, Step>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                UpdateInstaller installer = appContext.updateInstaller;
                UpdateInstaller.PreparedUpdate prepared = installer.prepare(release, installDir.get(),
                        (text, done, total) -> {
                            if (phase.get() == Phase.CANCELLED) {
                                throw new CancellationException();
                            }
                            publish(new Step(text, done, total));
                        });
                if (!phase.compareAndSet(Phase.UPDATING, Phase.RESTARTING)) {
                    installer.discard(prepared);
                    throw new CancellationException();
                }
                publish(new Step(prepared.needsAdministrator()
                        ? "Waiting for you to allow the update in Windows"
                        : "Restarting into " + release.version(), 0, 0));
                return installer.launchSwap(prepared);
            }

            @Override
            protected void process(List<Step> steps) {
                if (phase.get() == Phase.CANCELLED) {
                    return;
                }
                laterButton.setEnabled(phase.get() == Phase.UPDATING);
                Step step = steps.get(steps.size() - 1);
                if (step.total() > 0) {
                    progressBar.setIndeterminate(false);
                    progressBar.setMaximum(1000);
                    progressBar.setValue((int) (step.done() * 1000 / step.total()));
                    statusLabel.setText(step.text() + " - " + (step.done() / (1024 * 1024)) + " of "
                            + (step.total() / (1024 * 1024)) + " MB");
                } else {
                    progressBar.setIndeterminate(true);
                    statusLabel.setText(step.text() + "...");
                }
            }

            @Override
            protected void done() {
                try {
                    if (get()) {
                        exitApp.run();
                        return;
                    }
                    stopProgress();
                    JOptionPane.showMessageDialog(AppUpdateDialog.this,
                            "Windows didn't allow the update, so nothing was changed.\n\n"
                                    + "Only an administrator can change " + installDir.get() + ", where "
                                    + AppInfo.NAME + " is installed.\nClick Update Now and choose Yes when Windows "
                                    + "asks, or download the new version from the release page.",
                            "Update " + AppInfo.NAME, JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception e) {
                    if (phase.get() == Phase.CANCELLED) {
                        stopProgress();
                        statusLabel.setText("Cancelled - nothing was changed.");
                        return;
                    }
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    LOG.log(Level.WARNING, "Update to " + release.version() + " failed", cause);
                    stopProgress();
                    JOptionPane.showMessageDialog(AppUpdateDialog.this,
                            "The update couldn't be installed:\n" + cause.getMessage()
                                    + "\n\nNothing was changed. You can try again or download it from the release page.",
                            "Update " + AppInfo.NAME, JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void closeOrCancel() {
        if (phase.get() == Phase.IDLE) {
            dispose();
        } else if (phase.compareAndSet(Phase.UPDATING, Phase.CANCELLED)) {
            laterButton.setEnabled(false);
            progressBar.setIndeterminate(true);
            statusLabel.setText("Cancelling...");
        }
    }

    private void startProgress() {
        phase.set(Phase.UPDATING);
        setUpdating(true);
        progressBar.setIndeterminate(true);
        statusLabel.setText(" ");
        pack();
    }

    private void stopProgress() {
        phase.set(Phase.IDLE);
        setUpdating(false);
        statusLabel.setText(" ");
    }

    private void setUpdating(boolean updating) {
        progressBar.setVisible(updating);
        updateButton.setEnabled(!updating);
        pageButton.setEnabled(!updating);
        skipButton.setEnabled(!updating);
        laterButton.setText(updating ? "Cancel" : "Later");
        laterButton.setEnabled(true);
    }
}
