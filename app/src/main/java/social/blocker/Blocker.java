package social.blocker;

import android.accessibilityservice.AccessibilityService;
import android.os.SystemClock;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;

/**
 * Blocks the Instagram feed and Reels, and YouTube Shorts.
 * Stories and a single reel or short (one a friend sent) stay usable.
 *
 * Instagram rules, checked on every screen change:
 *  1. Reels tab open                      -> Back.
 *  2. Swiping to a second reel anywhere   -> Back. (The one reel a friend sent still plays.)
 *  3. Home feed scrolled past the stories -> tap Home, which jumps back to the top.
 *  4. Explore grid (search tab)           -> open the search box; grid itself is not browsable.
 *
 * YouTube rules:
 *  1. Shorts tab open                     -> Back.
 *  2. Swiping to a second short           -> Back.
 */
public class Blocker extends AccessibilityService {
    // Instagram's view IDs. An Instagram update can rename these and the blocker then
    // silently stops working. Re-read them with: adb shell uiautomator dump
    static final String P = "com.instagram.android:id/";
    static final String REELS_TAB = P + "clips_tab";
    static final String HOME_TAB = P + "feed_tab";
    static final String REELS_PAGER = P + "clips_viewer_view_pager";
    static final String STORIES_TRAY = P + "reels_tray_container";
    static final String SEARCH_TAB = P + "search_tab";
    static final String SEARCH_BOX = P + "action_bar_search_edit_text";
    static final String FEED_LIST = "android:id/list";
    // Present on sub-pages (a profile, a single post), absent on the feed and the explore grid.
    static final String BACK_BUTTON = P + "action_bar_button_back";

    // YouTube: the Shorts player, wherever it was opened from.
    static final String YT_SHORTS = "com.google.android.youtube:id/reel_recycler";
    static final String YT_TIME_BAR = "com.google.android.youtube:id/reel_time_bar";

    private int firstReel = -1; // pager position of the reel the viewer opened on
    private String firstShort; // length of the short the YouTube player opened on
    private boolean searchOpened; // we already opened the search box on this visit
    private long lastAction; // debounce: one action can trigger a burst of events

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (SystemClock.uptimeMillis() - lastAction < 700) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        boolean scrolled = e.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED;
        AccessibilityNodeInfo src = e.getSource();
        String srcId = src == null ? null : src.getViewIdResourceName();

        if ("com.google.android.youtube".contentEquals(String.valueOf(root.getPackageName()))) {
            String length = find(root, YT_SHORTS) == null ? null : shortLength(find(root, YT_TIME_BAR));
            if (find(root, YT_SHORTS) == null) {
                firstShort = null; // player closed, forget it
            } else if (youtubeShortsTab(root)) {
                act("shorts tab", () -> performGlobalAction(GLOBAL_ACTION_BACK));
            } else if (length != null) {
                if (firstShort == null) firstShort = length;
                else if (!firstShort.equals(length)) act("second short", () -> performGlobalAction(GLOBAL_ACTION_BACK));
            }
            return;
        }
        if (find(root, REELS_PAGER) == null) firstReel = -1; // viewer closed, forget it

        if (selected(root, HOME_TAB)) searchOpened = false;
        if (selected(root, REELS_TAB)) {
            act("reels tab", () -> performGlobalAction(GLOBAL_ACTION_BACK));
        } else if (scrolled && REELS_PAGER.equals(srcId)) {
            int idx = e.getFromIndex();
            if (firstReel < 0) firstReel = idx;
            else if (idx != firstReel) act("second reel", () -> performGlobalAction(GLOBAL_ACTION_BACK));
        } else if (selected(root, SEARCH_TAB) && find(root, BACK_BUTTON) == null) {
            // Explore grid. First time: open the search box so search still works.
            // Seen again (user pressed Back out of search): go Home instead of looping.
            AccessibilityNodeInfo box = find(root, SEARCH_BOX), home = find(root, HOME_TAB);
            boolean open = !searchOpened && box != null;
            searchOpened = open;
            act("explore", () -> (open ? box : home).performAction(AccessibilityNodeInfo.ACTION_CLICK));
        } else if (scrolled && FEED_LIST.equals(srcId) && selected(root, HOME_TAB)
                && find(root, STORIES_TRAY) == null && find(root, BACK_BUTTON) == null) {
            AccessibilityNodeInfo home = find(root, HOME_TAB);
            act("feed", () -> home.performAction(AccessibilityNodeInfo.ACTION_CLICK));
        }
    }

    // ponytail: YouTube's Shorts player sends no scroll events and exposes no title, so the only
    // way to tell one short from the next is its length, read from the seek bar's description
    // ("0 minutes 4 seconds of 0 minutes 13 seconds" -> "0:13"). Two shorts in a row with the
    // same length slip through. Upgrade path: none known without a better signal from YouTube.
    private static String shortLength(AccessibilityNodeInfo n) {
        if (n == null) return null;
        if ("android.widget.SeekBar".contentEquals(String.valueOf(n.getClassName()))) {
            String[] nums = String.valueOf(n.getContentDescription()).replaceAll("\\D+", " ").trim().split(" ");
            // position and length have the same number of parts; the second half is the length
            if (nums.length < 2 || nums.length % 2 != 0) return null;
            return String.join(":", java.util.Arrays.copyOfRange(nums, nums.length / 2, nums.length));
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            String r = shortLength(n.getChild(i));
            if (r != null) return r;
        }
        return null;
    }

    // The Shorts tab button has no view ID, only its label. "Shorts" is a brand name,
    // so it should read the same in other languages; not checked.
    private static boolean youtubeShortsTab(AccessibilityNodeInfo root) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText("Shorts")) {
            if (n.isSelected() && "Shorts".contentEquals(String.valueOf(n.getContentDescription()))) return true;
        }
        return false;
    }

    private void act(String why, Runnable action) {
        Log.i("Blocker", "blocked: " + why);
        lastAction = SystemClock.uptimeMillis();
        action.run();
    }

    private static AccessibilityNodeInfo find(AccessibilityNodeInfo root, String id) {
        List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByViewId(id);
        return nodes.isEmpty() ? null : nodes.get(0);
    }

    private static boolean selected(AccessibilityNodeInfo root, String id) {
        return anySelected(find(root, id));
    }

    // Instagram sometimes marks only the icon nested inside the tab as selected, not the tab itself.
    private static boolean anySelected(AccessibilityNodeInfo n) {
        if (n == null) return false;
        if (n.isSelected()) return true;
        for (int i = 0; i < n.getChildCount(); i++) if (anySelected(n.getChild(i))) return true;
        return false;
    }

    @Override
    public void onInterrupt() {}
}
