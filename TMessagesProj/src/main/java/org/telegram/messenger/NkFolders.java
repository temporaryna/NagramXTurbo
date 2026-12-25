package org.telegram.messenger;

import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Pattern;

public final class NkFolders {

    public static final String EXPOSE_SL = "Expose SL";
    public static final String EXPOSE = "Expose";
    public static final String LINK = "Link";
    public static final String CHATS = "Chats";

    private static final Pattern SINHALA =
            Pattern.compile("[\\u0D80-\\u0DFF]");

    private static final Pattern SL_TOKEN =
            Pattern.compile("(^|[^a-z0-9])sl([^a-z0-9]|$)",
                    Pattern.CASE_INSENSITIVE);

    private NkFolders() {
    }

    public static String folderFor(int account, long dialogId) {
        if (dialogId >= 0) {
            return null;
        }

        TLRPC.Chat chat =
                MessagesController.getInstance(account).getChat(-dialogId);

        if (chat == null || ChatObject.isCommunity(chat)
                || ChatObject.isChatCollapsedInCommunity(account, chat)
                || (ChatObject.isChannel(chat) && !chat.megagroup)) {
            return null;
        }

        String title = chat.title;
        if (title == null) {
            title = "";
        }

        String lower = title.toLowerCase(Locale.ROOT);

        if (SINHALA.matcher(title).find()
                || lower.contains("sri")
                || lower.contains("lanka")
                || lower.contains("sinhala")
                || SL_TOKEN.matcher(title).find()) {
            return EXPOSE_SL;
        }

        if (lower.contains("expose")) {
            return EXPOSE;
        }

        if (lower.contains("link")) {
            return LINK;
        }

        return CHATS;
    }

    public static boolean belongsTo(
            int account, long dialogId, String folderName) {
        if (folderName == null) {
            return false;
        }
        return folderName.equals(folderFor(account, dialogId));
    }

    public static ArrayList<TLRPC.Dialog> filterAll(
            int account, ArrayList<TLRPC.Dialog> source) {

        ArrayList<TLRPC.Dialog> result =
                new ArrayList<>(source.size());

        for (TLRPC.Dialog dialog : source) {
            if (dialog == null
                    || folderFor(account, dialog.id) == null) {
                result.add(dialog);
            }
        }
        return result;
    }
}
