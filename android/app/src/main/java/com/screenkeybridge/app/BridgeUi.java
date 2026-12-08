package com.screenkeybridge.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

final class BridgeUi {
    static final int CANVAS = 0xfff7f5ee;
    static final int INK = 0xff202722;
    static final int MUTED = 0xff505950;
    static final int PRIMARY = 0xff204c3b;
    static final int ON_PRIMARY = 0xffffffff;
    static final int PANEL = 0xffe8ede3;
    static final int FIELD = 0xfffcfbf7;
    static final int OUTLINE = 0xff778478;
    static final int NOTICE = 0xfff0e5d4;
    static final int ON_NOTICE = 0xff623e24;
    static final int GAP = 8;
    static final int SMALL_GAP = 4;
    static final int INSET = 16;
    static final int SECTION_GAP = 24;
    static final int CONTROL_RADIUS = 8;
    static final int PANEL_RADIUS = 16;
    static final int TOUCH = 48;
    static final int KEY_HEIGHT = 48;
    static final int NUMBER_KEY_HEIGHT = 40;
    static final int KEY_EDGE = 2;
    static final int ON_LIGHT_RIPPLE = 0x33204c3b;
    static final int ON_DARK_RIPPLE = 0x33ffffff;

    enum Action { PRIMARY, SECONDARY, TEXT }

    private final Context context;

    BridgeUi(Context context) { this.context = context; }

    int dp(int value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }

    GradientDrawable surface(int color, int radius, boolean outlined) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        if (outlined) background.setStroke(dp(1), OUTLINE);
        return background;
    }

    void pad(View view, int space) {
        int px = dp(space);
        view.setPadding(px, px, px, px);
    }

    LinearLayout column() {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        parent.addView(child, params);
    }

    TextView text(CharSequence label, int size, int color, boolean strong) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        if (strong) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    void heading(LinearLayout parent, String label, int top) {
        TextView view = text(label, 22, INK, true);
        view.setAccessibilityHeading(true);
        add(parent, view, top);
    }

    Button button(String label, Action action) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setMinHeight(dp(TOUCH));
        button.setMinimumHeight(dp(TOUCH));
        button.setGravity((action == Action.TEXT ? Gravity.START : Gravity.CENTER_HORIZONTAL) | Gravity.CENTER_VERTICAL);
        int horizontal = action == Action.TEXT ? 0 : dp(INSET);
        button.setPadding(horizontal, dp(GAP), horizontal, dp(GAP));
        button.setStateListAnimator(null);
        boolean primary = action == Action.PRIMARY;
        button.setTextColor(new ColorStateList(
                new int[][]{ {-android.R.attr.state_enabled}, {} },
                new int[]{MUTED, primary ? ON_PRIMARY : PRIMARY}));
        int fill = primary ? PRIMARY : action == Action.SECONDARY ? FIELD : android.graphics.Color.TRANSPARENT;
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, surface(PANEL, CONTROL_RADIUS, false));
        states.addState(new int[]{android.R.attr.state_focused}, surface(primary ? PRIMARY : PANEL, CONTROL_RADIUS, true));
        states.addState(new int[]{}, surface(fill, CONTROL_RADIUS, action == Action.SECONDARY));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? ON_DARK_RIPPLE : ON_LIGHT_RIPPLE),
                states, surface(ON_PRIMARY, CONTROL_RADIUS, false)));
        return button;
    }

    void styleKey(TextView key, boolean modifier, boolean active) {
        key.setTextColor(active ? ON_PRIMARY : INK);
        key.setBackground(new RippleDrawable(
                ColorStateList.valueOf(active ? ON_DARK_RIPPLE : ON_LIGHT_RIPPLE),
                surface(active ? PRIMARY : modifier ? PANEL : FIELD, CONTROL_RADIUS, false),
                surface(ON_PRIMARY, CONTROL_RADIUS, false)));
    }
}
