package tw.nekomimi.nekogram.helpers;

import xyz.nextalone.nagram.NaConfig;

public final class MainTabsHelper {
    public static final int MAIN_TABS_HEIGHT = 56;
    public static final int MAIN_TABS_MARGIN = 8;
    public static final int MAIN_TABS_MARGIN_COMPACT = 4;
    public static final int FILTER_TABS_HEIGHT = 36;
    public static final int TAB_WIDTH = 80;
    public static final int TAB_PADDING = 4;

    private MainTabsHelper() {
    }

    public static boolean isMainTabsHideTitleStyle() {
        return NaConfig.INSTANCE.getMainTabsHideTitles().Bool();
    }

    public static int getMainTabsHeight() {
        return isMainTabsHideTitleStyle() ? FILTER_TABS_HEIGHT : MAIN_TABS_HEIGHT;
    }

    public static int getMainTabsMargin() {
        return isMainTabsHideTitleStyle() ? MAIN_TABS_MARGIN_COMPACT : MAIN_TABS_MARGIN;
    }

    public static int getMainTabsHeightWithMargins() {
        return getMainTabsHeight() + getMainTabsMargin() * 2;
    }

    public static boolean isContactsTabHidden() {
        return NaConfig.INSTANCE.getMainTabsHideContacts().Bool();
    }

    public static boolean isNewsTabHidden() {
        return NaConfig.INSTANCE.getMainTabsHideNews().Bool();
    }

    public static int getChatsPosition() {
        return 0;
    }

    public static int getContactsPosition() {
        return 1;
    }

    /**
     * Page order is [News | Chats, Contacts, CallsOrSettings, Profile] without News and
     * [News, Chats, CallsOrSettings, Profile] with it; hiding Contacts drops its page only
     * when there is no News page to take the slot instead. Positions must account for the
     * News page, or Chats and CallsOrSettings collide on the same page.
     */
    public static int getCallsOrSettingsPosition(boolean newsTabShown) {
        return newsTabShown || !isContactsTabHidden() ? 2 : 1;
    }

    public static int getProfilePosition(boolean newsTabShown) {
        return getCallsOrSettingsPosition(newsTabShown) + 1;
    }

    public static int getFragmentsCount(boolean newsTabShown) {
        return getProfilePosition(newsTabShown) + 1;
    }

    public static int getTabsViewWidth(boolean newsTabShown) {
        return TAB_WIDTH * getFragmentsCount(newsTabShown) + (getMainTabsMargin() + TAB_PADDING) * 2;
    }
}
