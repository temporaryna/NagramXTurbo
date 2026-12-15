/*
 * This is the source code of AyuGram for Android.
 *
 * We do not and cannot prevent the use of our code,
 * but be respectful and credit the original author.
 *
 * Copyright @Radolyn, 2023
 */

package com.radolyn.ayugram.messages;

import org.telegram.messenger.MessageObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;

import com.radolyn.ayugram.AyuSaveExclusions;
import com.radolyn.ayugram.proprietary.AyuMessageUtils;

import me.vkryl.core.BitwiseUtils;

import java.util.concurrent.CountDownLatch;

import xyz.nextalone.nagram.NaConfig;

public class AyuSavePreferences {
    private static final long USER_LOOKUP_TIMEOUT_MS = 1000L;
    public static final String saveExclusionPrefix = "saveDeletedExclusion_";
    private final TLRPC.Message message;
    private final int accountId;
    private final long userId;
    private long dialogId = -1;
    private long topicId = -1;
    private int messageId = -1;
    private int requestCatchTime = -1;

    public AyuSavePreferences(TLRPC.Message msg, int accountId, long dialogId, long topicId, int messageId, int requestCatchTime) {
        this.message = msg;
        this.accountId = accountId;
        this.userId = UserConfig.getInstance(accountId).getClientUserId();

        if (msg == null) {
            return;
        }

        this.dialogId = dialogId != 0 ? dialogId : MessageObject.getDialogId(msg);
        this.topicId = dialogId == 0 ? resolveTopicId(accountId, msg, this.dialogId) : topicId;
        this.messageId = messageId;
        this.requestCatchTime = requestCatchTime;
    }

    public AyuSavePreferences(TLRPC.Message msg, int accountId) {
        this.message = msg;
        this.accountId = accountId;
        this.userId = UserConfig.getInstance(accountId).getClientUserId();

        if (msg == null) {
            return;
        }

        this.dialogId = MessageObject.getDialogId(msg);
        this.topicId = resolveTopicId(accountId, msg);
        this.messageId = msg.id;
        this.requestCatchTime = (int) (System.currentTimeMillis() / 1000);
    }

    private static long resolveTopicId(int accountId, TLRPC.Message msg) {
        long dialogId = msg.dialog_id != 0 ? msg.dialog_id : MessageObject.getDialogId(msg);
        return resolveTopicId(accountId, msg, dialogId);
    }

    public static long resolveTopicId(int accountId, TLRPC.Message msg, long dialogId) {
        MessagesController messagesController = MessagesController.getInstance(accountId);
        int forumFlags = 0;
        try {
            if (messagesController.isMonoForum(dialogId)) {
                forumFlags = BitwiseUtils.setFlag(forumFlags, MessagesStorage.FORUM_TYPE_DIRECT, true);
            } else if (messagesController.isForum(dialogId)) {
                forumFlags = BitwiseUtils.setFlag(forumFlags, MessagesStorage.FORUM_TYPE_CHAT, true);
            }
        } catch (Exception ignored) {
        }
        return MessageObject.getTopicId(accountId, msg, forumFlags);
    }

    public static boolean saveDeletedMessageFor(int accountId, long dialogId, MessageObject messageObject) {
        if (messageObject != null && messageObject.messageOwner != null && messageObject.messageOwner.from_id != null) {
            return saveDeletedMessageFor(accountId, dialogId, messageObject.messageOwner.from_id.user_id);
        }
        return saveDeletedMessageFor(accountId, dialogId, 0);
    }

    public static boolean shouldKeepMediaFor(int accountId, long dialogId, MessageObject messageObject) {
        return saveDeletedMessageFor(accountId, dialogId, messageObject);
    }

    public static boolean shouldKeepMediaFor(int accountId, long dialogId, TLRPC.Message message) {
        long fromUserId = message != null && message.from_id != null ? message.from_id.user_id : 0;
        return saveDeletedMessageFor(accountId, dialogId, fromUserId);
    }

    public static boolean shouldKeepMediaFor(int accountId, long dialogId, long userId) {
        return saveDeletedMessageFor(accountId, dialogId, userId);
    }

    public static boolean saveDeletedMessageFor(int accountId, long dialogId, long userId) {
        if (!NaConfig.INSTANCE.getEnableSaveDeletedMessages().Bool()) {
            return false;
        }
        if (!AyuSaveExclusions.isSavingAllowedFor(accountId, dialogId, userId)) {
            return false;
        }
        if (!AyuMessageUtils.deletedCategoryEnabled(accountId, dialogId)) {
            return false;
        }
        return isBotMessageSavingAllowedFor(accountId, dialogId, userId);
    }

    public static boolean isBotMessageSavingAllowedFor(int accountId, long dialogId, long userId) {
        if (userId != 0) {
            TLRPC.User fromUser = getCachedOrStoredUser(accountId, userId);
            if (fromUser != null && fromUser.bot && !NaConfig.INSTANCE.getSaveDeletedMessageForBotUser().Bool()) {
                return false;
            }
        }
        if (DialogObject.isUserDialog(dialogId)) {
            TLRPC.User dialogUser = getCachedOrStoredUser(accountId, dialogId);
            if (dialogUser != null && dialogUser.bot && !NaConfig.INSTANCE.getSaveDeletedMessageForBot().Bool()) {
                return false;
            }
        }
        return true;
    }

    public static boolean isDialogBotMessageSavingAllowedFor(int accountId, long dialogId) {
        if (DialogObject.isUserDialog(dialogId)) {
            TLRPC.User dialogUser = getCachedOrStoredUser(accountId, dialogId);
            if (dialogUser != null && dialogUser.bot && (!NaConfig.INSTANCE.getSaveDeletedMessageForBot().Bool() || !NaConfig.INSTANCE.getSaveDeletedMessageForBotUser().Bool())) {
                return false;
            }
        }
        return true;
    }

    public static boolean saveEditedMessageFor(int accountId, long dialogId, long userId) {
        if (!NaConfig.INSTANCE.getEnableSaveEditsHistory().Bool()) {
            return false;
        }
        if (!AyuSaveExclusions.isSavingAllowedFor(accountId, dialogId, userId)) {
            return false;
        }
        return isBotMessageSavingAllowedFor(accountId, dialogId, userId);
    }

    private static TLRPC.User getCachedOrStoredUser(int accountId, long userId) {
        var user = MessagesController.getInstance(accountId).getUser(userId);
        if (user != null) {
            return user;
        }
        var messagesStorage = MessagesStorage.getInstance(accountId);
        if (Thread.currentThread() == messagesStorage.getStorageQueue()) {
            return messagesStorage.getUser(userId);
        }
        final CountDownLatch countDownLatch = new CountDownLatch(1);
        final TLRPC.User[] stored = {null};
        messagesStorage.getStorageQueue().postRunnable(() -> {
            try {
                stored[0] = messagesStorage.getUser(userId);
            } finally {
                countDownLatch.countDown();
            }
        });
        try {
            if (!countDownLatch.await(USER_LOOKUP_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                FileLog.d("AyuSavePreferences: user lookup timed out, fall back to dialog rules userId=" + userId);
                return null;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
        return stored[0];
    }

    public static void setSaveDeletedExclusion(long chatId, boolean value) {
        AyuSaveExclusions.setChatSavingType(chatId, value ? AyuSaveExclusions.TYPE_NEVER : AyuSaveExclusions.TYPE_DEFAULT);
    }

    public static boolean getSaveDeletedExclusion(long chatId) {
        return AyuSaveExclusions.getChatSavingType(chatId) == AyuSaveExclusions.TYPE_NEVER;
    }

    public static void loadAllExclusions() {
        Utilities.stageQueue.postRunnable(AyuSaveExclusions::isWhitelist);
    }

    public TLRPC.Message getMessage() {
        return message;
    }

    public int getAccountId() {
        return accountId;
    }

    public long getUserId() {
        return userId;
    }

    public long getDialogId() {
        return dialogId;
    }

    public void setDialogId(long dialogId) {
        if (dialogId == 0) {
            return;
        }
        this.dialogId = dialogId;
    }

    public long getTopicId() {
        return topicId;
    }

    public int getMessageId() {
        return messageId;
    }

    public int getRequestCatchTime() {
        return requestCatchTime;
    }

    public long getFromUserId() {
        if (message == null || message.from_id == null) {
            return 0;
        }
        return message.from_id.user_id;
    }

}
