package com.evefarm.ui;

import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import javax.swing.text.BadLocationException;
import javax.swing.text.Caret;
import javax.swing.text.JTextComponent;
import java.awt.AWTEvent;
import java.awt.AWTKeyStroke;
import java.awt.Component;
import java.awt.EventQueue;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Shape;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.InputMethodEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

public final class InlineCompletion {

    public enum Use {
        SEARCH,
        FREE_TEXT,
        KNOWN_NAME
    }

    private static final String NO_ROOM = "...";

    private final JTextField field;
    private final Use use;
    private final Consumer<InlineCompletion> lookUp;
    private String whole;
    private boolean typing;

    InlineCompletion(JTextField field, Use use, Consumer<InlineCompletion> lookUp) {
        this.field = field;
        this.use = use;
        this.lookUp = lookUp;
        listen();
    }

    public static InlineCompletion install(JTextField field, Use use, UnaryOperator<String> completion) {
        return new InlineCompletion(field, use, self -> self.show(completion.apply(field.getText())));
    }

    private void listen() {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        field.addCaretListener(e -> {
            if (whole != null) {
                field.repaint();
            }
        });
        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!e.isConsumed() && e.getModifiersEx() == 0) {
                    useKey(e);
                }
            }
        });
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                if (!e.isTemporary()) {
                    leave();
                }
            }
        });
        field.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS,
                Set.of(AWTKeyStroke.getAWTKeyStroke(KeyEvent.VK_TAB, InputEvent.CTRL_DOWN_MASK)));
        try {
            field.getHighlighter().addHighlight(0, 0, this::paint);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void changed() {
        typing = isTyping(EventQueue.getCurrentEvent());
        if (typing) {
            SwingUtilities.invokeLater(this::refresh);
        } else {
            show(null);
        }
    }

    private boolean isTyping(AWTEvent event) {
        return event != null && event.getSource() == field && (event instanceof InputMethodEvent
                || event instanceof KeyEvent key && key.getKeyCode() != KeyEvent.VK_ENTER);
    }

    void refresh() {
        if (typing) {
            lookUp.accept(this);
        }
    }

    void show(String completion) {
        whole = completion;
        field.repaint();
    }

    private void useKey(KeyEvent e) {
        boolean offered = !shown().isEmpty();
        switch (e.getKeyCode()) {
            case KeyEvent.VK_TAB -> {
                if (offered) {
                    accept();
                }
                if (!offered || use != Use.SEARCH) {
                    field.transferFocus();
                }
                e.consume();
            }
            case KeyEvent.VK_RIGHT, KeyEvent.VK_KP_RIGHT, KeyEvent.VK_END -> {
                if (offered) {
                    accept();
                    e.consume();
                }
            }
            case KeyEvent.VK_ENTER -> {
                if (offered) {
                    accept();
                    if (field.getActionListeners().length == 0) {
                        e.consume();
                    }
                }
            }
            case KeyEvent.VK_ESCAPE -> {
                if (offered) {
                    show(null);
                    e.consume();
                }
            }
            default -> {
            }
        }
    }

    private void accept() {
        if (use == Use.SEARCH) {
            field.setCaretPosition(field.getText().length());
            field.replaceSelection(rest());
        } else {
            field.setText(whole);
        }
    }

    private void leave() {
        if (use == Use.KNOWN_NAME && whole != null
                && (whole.equalsIgnoreCase(field.getText()) || !shown().isEmpty())) {
            field.setText(whole);
        }
        typing = false;
        show(null);
    }

    private String rest() {
        String typed = field.getText();
        Caret caret = field.getCaret();
        boolean atTheEnd = caret.getDot() == typed.length() && caret.getMark() == typed.length();
        return whole != null && atTheEnd && whole.regionMatches(true, 0, typed, 0, typed.length())
                ? whole.substring(typed.length()) : "";
    }

    private String shown() {
        String rest = rest();
        Rectangle2D end = rest.isEmpty() ? null : endOfText();
        if (end == null) {
            return rest;
        }
        FontMetrics metrics = field.getFontMetrics(field.getFont());
        String fitting = BasicGraphicsUtils.getClippedString(field, metrics, rest, (int) (rightEdge() - end.getX()));
        return NO_ROOM.equals(fitting) ? "" : fitting;
    }

    private Rectangle2D endOfText() {
        try {
            return field.modelToView2D(field.getDocument().getLength());
        } catch (BadLocationException e) {
            return null;
        }
    }

    private int rightEdge() {
        int edge = field.getWidth() - field.getInsets().right;
        for (Component inside : field.getComponents()) {
            if (inside.isVisible() && inside.getX() > field.getWidth() / 2) {
                edge = Math.min(edge, inside.getX());
            }
        }
        return edge;
    }

    private void paint(Graphics g, int from, int to, Shape area, JTextComponent text) {
        String shown = shown();
        Rectangle2D end = shown.isEmpty() ? null : endOfText();
        if (end != null) {
            g.setColor(UiColors.muted());
            BasicGraphicsUtils.drawString(field, (Graphics2D) g, shown, (float) end.getX(),
                    (float) end.getY() + field.getFontMetrics(field.getFont()).getAscent());
        }
    }
}
