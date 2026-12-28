package io.github.hugolevacher.unreel;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Binder;
import android.view.Display;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.SurfaceControl;
import android.view.SurfaceControlViewHost;
import android.widget.TextView;

/** Black rectangle attached to Instagram's own window, so it moves and disappears with it. */
class Cover {
    private final AccessibilityService service;
    private final Runnable onTap;
    private SurfaceControlViewHost host;
    private SurfaceControlViewHost.SurfacePackage surface;
    private TextView view;
    private final Rect bounds = new Rect();
    private int windowId;
    private boolean visible;

    Cover(AccessibilityService service, Runnable onTap) {
        this.service = service;
        this.onTap = onTap;
    }

    /** Bounds are relative to the window. The tap action only works while there is a label. */
    void show(int window, Rect area, String label) {
        if (host == null) create(area);
        SurfaceControl control = surface.getSurfaceControl();
        boolean attach = window != windowId || !visible;
        if (!attach && area.equals(bounds) && label.contentEquals(view.getText())) return;
        view.setText(label);
        if (area.width() != bounds.width() || area.height() != bounds.height()) host.relayout(area.width(), area.height());
        try (SurfaceControl.Transaction t = new SurfaceControl.Transaction()) {
            t.setPosition(control, area.left, area.top).setLayer(control, Integer.MAX_VALUE).setVisibility(control, true).apply();
        }
        if (attach) service.attachAccessibilityOverlayToWindow(window, control);
        windowId = window;
        bounds.set(area);
        visible = true;
    }

    /** Stays loaded, so showing it again is immediate. */
    void hide() {
        if (!visible) return;
        try (SurfaceControl.Transaction t = new SurfaceControl.Transaction()) {
            t.setVisibility(surface.getSurfaceControl(), false).apply();
        }
        visible = false;
    }

    /** Android drops the cover when it rebuilds Instagram's window, even if the window id stays the same. */
    void reattach() {
        if (visible) service.attachAccessibilityOverlayToWindow(windowId, surface.getSurfaceControl());
    }

    void release() {
        if (host == null) return;
        try (SurfaceControl.Transaction t = new SurfaceControl.Transaction()) {
            t.reparent(surface.getSurfaceControl(), null).apply();
        }
        surface.release();
        host.release();
        host = null;
    }

    private void create(Rect area) {
        Display display = service.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        Context context = service.createDisplayContext(display);
        view = new TextView(context);
        view.setBackgroundColor(Color.BLACK);
        view.setTextColor(Color.LTGRAY);
        view.setTextSize(16);
        view.setGravity(Gravity.CENTER);
        view.setOnClickListener(v -> { if (view.length() > 0) onTap.run(); });
        // A plain click listener also fires for swipes that stay inside this large view.
        GestureDetector taps = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                return view.performClick();
            }
        });
        view.setOnTouchListener((v, e) -> { taps.onTouchEvent(e); return true; });
        host = new SurfaceControlViewHost(context, display, new Binder());
        host.setView(view, area.width(), area.height());
        surface = host.getSurfacePackage();
        bounds.set(area);
    }
}
