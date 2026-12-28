package io.github.hugolevacher.unreel;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Closes Reels, and covers the Home feed below the stories and the Explore grid below the search bar. */
public class BlockerService extends AccessibilityService {
    private static final String TAG = "Unreel";
    private static final String INSTAGRAM = "com.instagram.android";
    private static final long POLL_MS = 80, STEP_TIMEOUT_MS = 3000, ATTACH_FOR_MS = 2500;
    /** A reel opened from a DM needs a moment to show who sent it. */
    private static final long REEL_GRACE_MS = 500, AFTER_BACK_MS = 1000;
    private static final String[] DM_REEL_IDS = {"sender_username_or_fullname", "sender_timestamp", "reply_bar_edittext"};

    static boolean running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable update = this::update, settle = this::update, recheck = this::update, attachAgain = this::attachAgain;
    private Cover cover;
    private String state = "";
    private List<AccessibilityNodeInfo> roots = List.of();
    private SharedPreferences saved;
    private int windowId = -1;
    private long nextSnapAt, lastScrollAt, scrolledSince, attachUntil, betweenTabsUntil;
    private boolean openingFollowing;
    private boolean reelFromDm;
    private long blockReelAt;

    @Override
    protected void onServiceConnected() {
        cover = new Cover(this, this::openFollowing);
        saved = getSharedPreferences("window_positions", MODE_PRIVATE);
        // Cached views can be out of date right after a tab switch.
        setCacheEnabled(false);
        running = true;
        Log.i(TAG, "ready");
        update();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            keepAttaching();
        }
        if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED && event.getScrollDeltaY() != 0) {
            lastScrollAt = SystemClock.uptimeMillis();
        }
        // Many events arrive in bursts: run once for all those already waiting, then again once things settle.
        if (!handler.hasCallbacks(update)) handler.post(update);
        handler.removeCallbacks(settle);
        handler.postDelayed(settle, 150);
    }

    /**
     * Android silently drops a cover attached before Instagram's window is ready, and drops it again when the
     * window is rebuilt. Nothing reports when it is ready, so attach repeatedly for a moment.
     */
    private void keepAttaching() {
        attachUntil = SystemClock.uptimeMillis() + ATTACH_FOR_MS;
        handler.removeCallbacks(attachAgain);
        handler.post(attachAgain);
    }

    private void attachAgain() {
        cover.reattach();
        update();
        if (SystemClock.uptimeMillis() < attachUntil) handler.postDelayed(attachAgain, 60);
    }

    private void update() {
        roots = instagramRoots();
        // Not on screen: leave the cover in place, so it is already there when Instagram comes back.
        if (roots.isEmpty()) {
            state = "";
            return;
        }
        updateCover();
        checkReel();
    }

    private void checkReel() {
        if (find("clips_viewer_view_pager") == null) {
            reelFromDm = false;
            blockReelAt = 0;
            return;
        }
        int dmSigns = 0;
        for (String id : DM_REEL_IDS) if (find(id) != null) dmSigns++;
        AccessibilityNodeInfo comment = find("layout_comment_thread_edittext_multiline");
        boolean typing = comment != null && comment.isFocused();
        if (find("suggested_title") != null) reelFromDm = false;
        else if (dmSigns == DM_REEL_IDS.length) reelFromDm = true;
        // Some signs hide while the video is held or a comment is typed: keep the last answer then.
        else if (dmSigns == 0 && !typing) reelFromDm = false;

        long now = SystemClock.uptimeMillis();
        if (reelFromDm) {
            blockReelAt = 0;
        } else if (blockReelAt == 0) {
            blockReelAt = now + REEL_GRACE_MS;
            handler.postDelayed(this::update, REEL_GRACE_MS + 10);
        } else if (now >= blockReelAt) {
            Log.i(TAG, "reel closed");
            performGlobalAction(GLOBAL_ACTION_BACK);
            blockReelAt = now + AFTER_BACK_MS;
            handler.postDelayed(this::update, AFTER_BACK_MS + 10);
        }
    }

    private void updateCover() {
        // Instagram hides the tab bar on every page that must stay clear, except stories and DMs.
        AccessibilityNodeInfo tabBar = find("tab_bar");
        AccessibilityWindowInfo window = tabBar == null ? null : tabBar.getWindow();
        long now = SystemClock.uptimeMillis();
        String page = "none";
        Rect area = new Rect();
        if (window != null) {
            // Unlike screen positions, these stay right while the window animates open.
            tabBar.getBoundsInWindow(area);
            int bottom = area.top, top = -1;
            if (isSelected("feed_tab")) {
                page = "home";
                top = homeTop();
            } else if (isSelected("search_tab")) {
                page = "search";
                top = remember("search", bottomOf("explore_action_bar"));
            } else if (now < betweenTabsUntil && !isSelected("clips_tab") && !isSelected("direct_tab") && !isSelected("profile_tab")) {
                return; // for a moment while switching, no tab is selected
            }
            area.bottom = bottom;
            area.top = top;
            if (top < 0 || top >= bottom || find("reel_viewer_root") != null) page = "none";
        }
        if (page.equals("none")) {
            area.setEmpty();
            cover.hide();
        } else {
            if (window.getId() != windowId) {
                windowId = window.getId();
                keepAttaching();
            }
            cover.show(windowId, area, page.equals("home") ? getString(R.string.open_following) : "");
        }
        if (!page.equals("none")) betweenTabsUntil = now + 1000;
        String next = page + " " + area.toShortString();
        if (!next.equals(state)) Log.i(TAG, "cover " + next);
        state = next;
    }

    /** Where the stories end when Home is at the top. Sends Home back to the top if it was scrolled. */
    private int homeTop() {
        AccessibilityNodeInfo stories = find("reels_tray_container");
        int titleBottom = remember("title", bottomOf("main_feed_action_bar"));
        int usual = saved.getInt("home", titleBottom);
        long now = SystemClock.uptimeMillis();
        boolean scrolled;
        if (stories != null) {
            Rect r = new Rect();
            stories.getBoundsInWindow(r);
            scrolled = r.top < titleBottom;
            if (r.top == titleBottom) usual = remember("home", r.bottom);
            // Pulled down to refresh: follow the stories.
            else if (r.top > titleBottom) usual = r.bottom;
        } else {
            // No stories and no posts means Home is still loading.
            scrolled = find("media_group") != null || find("row_feed_profile_header") != null;
        }
        if (!scrolled) {
            scrolledSince = 0;
            return usual;
        }
        if (scrolledSince == 0) scrolledSince = now;
        // Switching tabs also moves the stories for a moment, so without a real scroll wait to be sure.
        long snapAt = Math.max(nextSnapAt, scrolledSince + (now - lastScrollAt < 1000 ? 120 : 700));
        if (now >= snapAt && !openingFollowing) {
            Log.i(TAG, "back to top");
            click(find("feed_tab"));
            snapAt = nextSnapAt = now + 250;
        }
        handler.removeCallbacks(recheck);
        handler.postDelayed(recheck, Math.max(snapAt - now, 0) + 10);
        return usual;
    }

    /** Saves a position, or returns the last saved one while the view is not there yet. */
    private int remember(String key, int position) {
        int last = saved.getInt(key, -1);
        if (position < 0 || position == last) return last;
        saved.edit().putInt(key, position).apply();
        return position;
    }

    private int bottomOf(String id) {
        AccessibilityNodeInfo node = find(id);
        if (node == null) return -1;
        Rect r = new Rect();
        node.getBoundsInWindow(r);
        return r.bottom;
    }

    /** Title menu -> Following. Goes to the top first: the title hides when Home is scrolled. */
    private void openFollowing() {
        if (openingFollowing) return;
        openingFollowing = true;
        if (find("action_bar_title_view") == null) click(find("feed_tab"));
        step("open menu", () -> click(find("action_bar_title_view")),
            // Following is the first entry; picking by position works in every language.
            () -> step("pick Following", () -> click(find("context_menu_item")), () -> openingFollowing = false));
    }

    /** Retries the action until it succeeds, then runs next; gives up after the timeout. */
    private void step(String name, BooleanSupplier action, Runnable next) {
        long deadline = SystemClock.uptimeMillis() + STEP_TIMEOUT_MS;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                roots = instagramRoots();
                if (action.getAsBoolean()) {
                    next.run();
                } else if (SystemClock.uptimeMillis() < deadline) {
                    handler.postDelayed(this, POLL_MS);
                } else {
                    Log.w(TAG, "Gave up at: " + name + " (did Instagram change its layout?)");
                    openingFollowing = false;
                }
            }
        }, POLL_MS);
    }

    private boolean isSelected(String id) {
        AccessibilityNodeInfo node = find(id);
        if (node == null || node.isSelected()) return node != null;
        // Right after Instagram starts, only the icon inside the tab is marked as selected.
        for (AccessibilityNodeInfo icon : node.findAccessibilityNodeInfosByViewId(INSTAGRAM + ":id/tab_icon")) {
            if (icon.isSelected()) return true;
        }
        return false;
    }

    private static boolean click(AccessibilityNodeInfo node) {
        return node != null && node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    /** First visible Instagram view with this id, in any window: the title menu is a separate popup. */
    private AccessibilityNodeInfo find(String id) {
        for (AccessibilityNodeInfo root : roots) {
            for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(INSTAGRAM + ":id/" + id)) {
                if (node.isVisibleToUser()) return node;
            }
        }
        return null;
    }

    private List<AccessibilityNodeInfo> instagramRoots() {
        List<AccessibilityNodeInfo> found = new ArrayList<>();
        for (AccessibilityWindowInfo window : getWindows()) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = window.getRoot();
            if (root != null && INSTAGRAM.contentEquals(String.valueOf(root.getPackageName()))) found.add(root);
        }
        return found;
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (cover != null) cover.release();
        super.onDestroy();
    }
}
