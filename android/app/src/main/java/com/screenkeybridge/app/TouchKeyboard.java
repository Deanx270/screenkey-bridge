package com.screenkeybridge.app;

import android.content.Context;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;

import static com.screenkeybridge.app.BridgeUi.*;

/** A small local keyboard; touch input goes directly to the focused Android editor. */
final class TouchKeyboard extends LinearLayout {
    interface ConnectionProvider { InputConnection get(); }
    interface EditorProvider { EditorInfo get(); }
    private final ConnectionProvider connection;
    private final EditorProvider editor;

    private boolean symbols;
    private boolean moreSymbols;
    private enum Shift { OFF, ONCE, LOCKED }
    private static final long DOUBLE_TAP_MS = 350;
    private Shift shift = Shift.OFF;
    private long lastShiftTap;
    private final List<TextView> letters = new ArrayList<>();
    private TextView shiftKey;
    private final BridgeUi ui;
    private final int keyHeight;
    private static final long DELETE_REPEAT_MS = 65;
    private View heldBackspace;
    private InputConnection heldEditor;
    private boolean repeatedDelete;
    private final Runnable repeatDelete = new Runnable() {
        @Override public void run() {
            if (heldBackspace == null || !heldBackspace.isShown() || heldEditor != connection.get()) {
                stopDeleteRepeat();
                return;
            }
            repeatedDelete = true;
            backspace(heldEditor);
            postDelayed(this, DELETE_REPEAT_MS);
        }
    };

    TouchKeyboard(Context context, ConnectionProvider connection, EditorProvider editor) {
        super(context);
        this.connection = connection; this.editor = editor;
        ui = new BridgeUi(context); keyHeight = ui.dp(KEY_HEIGHT);
        setOrientation(VERTICAL);
        rebuild();
    }

    void setEditor(EditorInfo info) {
        int type = info == null ? 0 : info.inputType & InputType.TYPE_MASK_CLASS;
        symbols = type == InputType.TYPE_CLASS_NUMBER || type == InputType.TYPE_CLASS_PHONE || type == InputType.TYPE_CLASS_DATETIME;
        moreSymbols = false;
        shift = Shift.OFF; lastShiftTap = 0; rebuild();
    }

    private void rebuild() {
        stopDeleteRepeat();
        removeAllViews();
        letters.clear();
        shiftKey = null;
        addRow("1234567890", false);
        if (symbols) {
            addRow(moreSymbols ? "~`|•√π÷×§Δ" : "@#$%&-+()", !moreSymbols);
            addRow(moreSymbols ? "£¢€¥^°={}\\" : "*/\"':;!?", !moreSymbols);
        } else {
            addRow("qwertyuiop", false);
            addRow("asdfghjkl", true);
        }
        LinearLayout third = row();
        if (symbols) {
            addKey(third, moreSymbols ? "1/2" : "2/2",
                    moreSymbols ? "Show first symbols page" : "Show more symbols",
                    "symbol_page", 1.5f, () -> { moreSymbols = !moreSymbols; rebuild(); });
        }
        else shiftKey = addKey(third, "⇧", "Shift off", "shift", 1.5f, this::tapShift);
        String chars = !symbols ? "zxcvbnm" : moreSymbols ? "©®™✓[]%" : "[]=<>_\\";
        for (int i = 0; i < chars.length(); i++) addCharacter(third, String.valueOf(chars.charAt(i)));
        TextView delete = addKey(third, "⌫", "Backspace", "backspace", 1.5f, () -> backspace(connection.get()));
        delete.setOnTouchListener(this::onBackspaceTouch);
        addView(third);
        LinearLayout bottom = row();
        addKey(bottom, symbols ? "ABC" : "?123", symbols ? "Switch to letters" : "Switch to symbols", "mode_bottom", 1.4f, () -> {
            symbols = !symbols;
            moreSymbols = false;
            shift = Shift.OFF;
            lastShiftTap = 0;
            rebuild();
        });
        addCharacter(bottom, ",");
        addKey(bottom, "Space", "Space", "space", 4.5f, () -> commit(" "));
        addCharacter(bottom, ".");

        addKey(bottom, "↵", "Enter", "enter", 1.4f, this::enter);
        addView(bottom);
        updateShift();
    }

    private void addRow(String characters, boolean inset) {
        LinearLayout line = row();
        if (inset) spacer(line, .5f);
        for (int i = 0; i < characters.length(); i++) addCharacter(line, String.valueOf(characters.charAt(i)));
        if (inset) spacer(line, .5f);
        addView(line);
    }
    private LinearLayout row() {
        LinearLayout line = new LinearLayout(getContext());
        line.setBaselineAligned(false);
        return line;
    }
    private void spacer(LinearLayout row, float weight) { row.addView(new View(getContext()), new LayoutParams(0, keyHeight, weight)); }
    private void tapShift() {
        long now = SystemClock.uptimeMillis();
        if (shift == Shift.LOCKED) {
            shift = Shift.OFF;
        } else if (shift == Shift.ONCE) {
            shift = now - lastShiftTap <= DOUBLE_TAP_MS ? Shift.LOCKED : Shift.OFF;
        } else {
            shift = Shift.ONCE;
            lastShiftTap = now;
        }
        updateShift();
    }

    private void updateShift() {
        for (TextView key : letters) {
            String lower = key.getTag().toString().substring("char_".length());
            String label = shift == Shift.OFF ? lower : lower.toUpperCase(Locale.ROOT);
            key.setText(label);
            key.setContentDescription(label);
        }
        if (shiftKey != null) {
            shiftKey.setText(shift == Shift.LOCKED ? "⇪" : "⇧");
            shiftKey.setContentDescription(shift == Shift.LOCKED ? "Caps Lock on"
                    : shift == Shift.ONCE ? "Shift on" : "Shift off");
            shiftKey.setSelected(shift != Shift.OFF);
            ui.styleKey(shiftKey, true, shift != Shift.OFF);
        }
    }

    private void addCharacter(LinearLayout row, String value) {
        boolean letter = !symbols && Character.isLetter(value.charAt(0));
        TextView key = addKey(row, value, value, "char_" + value, 1, () -> {
            String text = letter && shift != Shift.OFF ? value.toUpperCase(Locale.ROOT) : value;
            if (commit(text) && letter && shift == Shift.ONCE) {
                shift = Shift.OFF;
                updateShift();
            }
        });
        if (letter) letters.add(key);
    }

    private TextView addKey(LinearLayout row, String label, String description, String tag, float weight, Runnable action) {
        TextView key = ui.text(label, label.length() > 3 ? 13 : 20, INK, false);
        key.setGravity(Gravity.CENTER);
        key.setContentDescription(description);
        key.setTag(tag);
        key.setFocusable(true);
        key.setClickable(true);
        ui.styleKey(key, !tag.startsWith("char_"), false);
        int height = tag.matches("char_[0-9]") ? ui.dp(NUMBER_KEY_HEIGHT) : keyHeight;
        LayoutParams params = new LayoutParams(0, height, weight);
        int gap = ui.dp(KEY_EDGE);
        params.setMargins(gap, gap, gap, gap);
        key.setOnTouchListener((view, event) -> {
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            }
            return false;
        });
        key.setOnClickListener(v -> action.run());
        row.addView(key, params);
        return key;
    }

    private boolean commit(String text) {
        InputConnection c = connection.get();
        return c != null && c.commitText(text, 1);
    }
    private boolean onBackspaceTouch(View key, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                stopDeleteRepeat();
                repeatedDelete = false;
                heldBackspace = key;
                heldEditor = connection.get();
                key.setPressed(true);
                key.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (heldEditor != null) postDelayed(repeatDelete, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (event.getX() < 0 || event.getX() >= key.getWidth()
                        || event.getY() < 0 || event.getY() >= key.getHeight()) stopDeleteRepeat();
                return true;
            case MotionEvent.ACTION_UP:
                boolean click = heldBackspace == key && !repeatedDelete && heldEditor == connection.get();
                stopDeleteRepeat();
                if (click) key.performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
                stopDeleteRepeat();
                return true;
            default:
                return true;
        }
    }

    void stopDeleteRepeat() {
        removeCallbacks(repeatDelete);
        if (heldBackspace != null) heldBackspace.setPressed(false);
        heldBackspace = null;
        heldEditor = null;
    }

    @Override protected void onDetachedFromWindow() {
        stopDeleteRepeat();
        super.onDetachedFromWindow();
    }

    private void backspace(InputConnection c) {
        if (c == null) return;
        c.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
        c.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
    }
    private void enter() {
        InputConnection c = connection.get(); if (c == null) return;
        EditorInfo info = editor.get();
        int action = info == null ? EditorInfo.IME_ACTION_NONE : info.imeOptions & EditorInfo.IME_MASK_ACTION;
        if (info != null && (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0 && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            c.performEditorAction(action);
        } else {
            c.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)); c.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER));
        }
    }
}
