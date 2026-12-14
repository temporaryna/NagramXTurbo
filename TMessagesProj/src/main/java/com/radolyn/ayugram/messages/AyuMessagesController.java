/*
 * This is the source code of AyuGram for Android.
 *
 * We do not and cannot prevent the use of our code,
 * but be respectful and credit the original author.
 *
 * Copyright @Radolyn, 2023
 */

package com.radolyn.ayugram.messages;

import android.os.Environment;
import android.text.TextUtils;

import com.radolyn.ayugram.AyuConstants;
import com.radolyn.ayugram.AyuUtils;
import com.radolyn.ayugram.database.AyuData;
import com.radolyn.ayugram.database.dao.DeletedMessageDao;
import com.radolyn.ayugram.database.dao.EditedMessageDao;
import com.radolyn.ayugram.database.entities.DeletedMessage;
import com.radolyn.ayugram.database.entities.DeletedMessageFull;
import com.radolyn.ayugram.database.entities.DeletedMessageReaction;
import com.radolyn.ayugram.database.entities.EditedMessage;
import com.radolyn.ayugram.proprietary.AyuMessageUtils;
import com.radolyn.ayugram.utils.AyuState;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.function.Consumer;

import androidx.collection.LongSparseArray;

import tw.nekomimi.nekogram.utils.FileUtil;

import xyz.nextalone.nagram.NaConfig;

public class AyuMessagesController {
    public static final String attachmentsSubfolder = "Saved Attachments";
    public static final File attachmentsPath = new File(new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), AyuConstants.APP_NAME), attachmentsSubfolder);
    public static final long[] ATTACHMENT_SIZE_LIMIT_PRESETS = new long[]{
            300L * 1024L * 1024L,
            1024L * 1024L * 1024L,
            2L * 1024L * 1024L * 1024L,
            5L * 1024L * 1024L * 1024L,
            16L * 1024L * 1024L * 1024L,
            Long.MAX_VALUE
    };

    public static int clampAttachmentSizeLimitPreset(int preset) {
        return Math.max(0, Math.min(preset, ATTACHMENT_SIZE_LIMIT_PRESETS.length - 1));
    }

    public static long getConfiguredAttachmentSizeLimit() {
        int preset = clampAttachmentSizeLimitPreset(NaConfig.INSTANCE.getAttachmentFolderSizeLimitPreset().Int());
        if (preset != NaConfig.INSTANCE.getAttachmentFolderSizeLimitPreset().Int()) {
            NaConfig.INSTANCE.getAttachmentFolderSizeLimitPreset().setConfigInt(preset);
        }
        return ATTACHMENT_SIZE_LIMIT_PRESETS[preset];
    }
    private static AyuMessagesController instance;
    private EditedMessageDao editedMessageDao;
    private DeletedMessageDao deletedMessageDao;
    private final ExecutorService executor;

    private AyuMessagesController() {
        initializeAttachmentsFolder();
        AyuSavePreferences.loadAllExclusions();

        executor = Executors.newFixedThreadPool(3, new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable);
                thread.setName("AyuMessagesController");
                return thread;
            }
        });

        refreshDaos();
    }

    public ExecutorService getExecutor() {
        return executor;
    }

    public void executeAsync(Runnable runnable, String tag) {
        if (executor.isShutdown() || executor.isTerminated()) {
            FileLog.d("AyuMessagesController executor shutdown: " + tag);
            return;
        }
        executor.execute(() -> {
            try {
                runnable.run();
            } catch (Throwable e) {
                FileLog.e(tag, e);
            }
        });
    }

    public void refreshDaos() {
        editedMessageDao = AyuData.getEditedMessageDao();
        deletedMessageDao = AyuData.getDeletedMessageDao();
    }

    private <T> T withDaoRetry(String tag, Callable<T> callable) {
        try {
            return callable.call();
        } catch (Exception e) {
            FileLog.e(tag, e);
        }

        try {
            refreshDaos();
            return callable.call();
        } catch (Exception e) {
            FileLog.e(tag, e);
        }

        return null;
    }

    private static void initializeAttachmentsFolder() {
        try {
            File nomediaFile = new File(attachmentsPath, ".nomedia");
            if (attachmentsPath.exists() || attachmentsPath.mkdirs()) {
                AndroidUtilities.createEmptyFile(nomediaFile);
            }
            if (!nomediaFile.exists()) {
                File randomFile = new File(attachmentsPath, AyuUtils.generateRandomString(4));
                AndroidUtilities.createEmptyFile(randomFile);
                if (!randomFile.renameTo(nomediaFile)) {
                    if (!randomFile.delete()) {
                        randomFile.deleteOnExit();
                    }
                    FileLog.e("Failed to rename random .nomedia file to the correct name");
                } else {
                    FileLog.d("Created .nomedia file in attachments folder by renaming a random file");
                }
            } else {
                FileLog.d(".nomedia file already exists in attachments folder");
            }
        } catch (Exception e) {
            FileLog.e("initializeAttachmentsFolder", e);
        }
    }

    public static AyuMessagesController getInstance() {
        if (instance == null) {
            instance = new AyuMessagesController();
        }
        return instance;
    }

    public void onMessageEdited(AyuSavePreferences prefs, TLRPC.Message newMessage) {
        executeAsync(() -> {
            try {
                onMessageEditedInner(prefs, newMessage, false);
            } catch (Exception e) {
                FileLog.e("onMessageEdited", e);
            }
        }, "onMessageEdited");
    }

    public void onMessageEditedForce(AyuSavePreferences prefs) {
        executeAsync(() -> {
            try {
                onMessageEditedInner(prefs, prefs.getMessage(), true);
            } catch (Exception e) {
                FileLog.e("onMessageEditedForce", e);
            }
        }, "onMessageEditedForce");
    }

    private void onMessageEditedInner(AyuSavePreferences prefs, TLRPC.Message newMessage, boolean force) {
        if (!AyuSavePreferences.saveEditedMessageFor(prefs.getAccountId(), prefs.getDialogId(), prefs.getFromUserId())) {
            return;
        }
        var oldMessage = prefs.getMessage();

        boolean sameMedia = isSameMedia(newMessage, force, oldMessage);

        if (sameMedia && TextUtils.equals(oldMessage.message, newMessage.message)) {
            return;
        }

        var revision = new EditedMessage();
        AyuMessageUtils.map(prefs, revision);
        AyuMessageUtils.mapMedia(prefs, revision, !sameMedia);

        if (!sameMedia && !TextUtils.isEmpty(revision.mediaPath)) {
            var lastRevision = withDaoRetry(
                    "onMessageEditedInner#getLastRevision",
                    () -> editedMessageDao.getLastRevision(prefs.getUserId(), prefs.getDialogId(), prefs.getMessageId())
            );

            if (lastRevision != null && !TextUtils.equals(revision.mediaPath, lastRevision.mediaPath) && lastRevision.mediaPath != null && !lastRevision.mediaPath.contains(attachmentsSubfolder)) {
                // update previous revisions to reflect media change
                // like, there's no previous file, so replace it with one we copied before...
                withDaoRetry(
                        "onMessageEditedInner#updateAttachmentForRevisionsBetweenDates",
                        () -> {
                            editedMessageDao.updateAttachmentForRevisionsBetweenDates(prefs.getUserId(), prefs.getDialogId(), prefs.getMessageId(), lastRevision.mediaPath, revision.mediaPath);
                            return null;
                        }
                );
            }
        }

        withDaoRetry(
                "onMessageEditedInner#insert",
                () -> {
                    editedMessageDao.insert(revision);
                    return null;
                }
        );

        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getInstance(prefs.getAccountId()).postNotificationName(AyuConstants.MESSAGE_EDITED_NOTIFICATION, prefs.getDialogId(), prefs.getMessageId()));
    }

    private static boolean isSameMedia(TLRPC.Message newMessage, boolean force, TLRPC.Message oldMessage) {
        boolean sameMedia = oldMessage.media == newMessage.media ||
                (oldMessage.media != null && newMessage.media != null && oldMessage.media.getClass() == newMessage.media.getClass());
        if (oldMessage.media instanceof TLRPC.TL_messageMediaPhoto && newMessage.media instanceof TLRPC.TL_messageMediaPhoto && oldMessage.media.photo != null && newMessage.media.photo != null) {
            sameMedia = oldMessage.media.photo.id == newMessage.media.photo.id;
        } else if (oldMessage.media instanceof TLRPC.TL_messageMediaDocument && newMessage.media instanceof TLRPC.TL_messageMediaDocument && oldMessage.media.document != null && newMessage.media.document != null) {
            sameMedia = oldMessage.media.document.id == newMessage.media.document.id;
        }

        if (force) {
            sameMedia = false;
        }
        return sameMedia;
    }

    public void onMessageDeleted(AyuSavePreferences prefs) {
        onMessageDeleted(prefs, true);
    }

    public void onMessageDeleted(AyuSavePreferences prefs, boolean useQueue) {
        if (prefs.getMessage() == null) {
            return;
        }
        try {
            if (useQueue) {
                executeAsync(() -> onMessageDeletedInner(prefs), "saveDeletedMessage");
            } else {
                onMessageDeletedInner(prefs);
            }
        } catch (Exception e) {
            FileLog.e("onMessageDeleted", e);
        }
    }

    private boolean onMessageDeletedInner(AyuSavePreferences prefs) {
        if (prefs.getDialogId() == 0 || prefs.getUserId() == 0 || prefs.getUserId() != UserConfig.getInstance(prefs.getAccountId()).getClientUserId()
                || !AyuSavePreferences.saveDeletedMessageFor(prefs.getAccountId(), prefs.getDialogId(), prefs.getFromUserId())) {
            return false;
        }

        if (AyuState.isDeletePermitted(prefs.getDialogId(), prefs.getMessageId())) {
            return false;
        }

        var msg = prefs.getMessage();

        if (msg == null) {
            return false;
        }
        if ((msg.send_state == 1 && msg.id < 0)
                || msg instanceof TLRPC.TL_messageService
                || msg instanceof TLRPC.TL_messageEmpty) {
            return false;
        }

        Boolean exists = withDaoRetry(
                "onMessageDeletedInner#exists",
                () -> deletedMessageDao.exists(prefs.getUserId(), prefs.getDialogId(), prefs.getTopicId(), prefs.getMessageId())
        );

        if (exists == null) {
            return false;
        }
        if (exists) {
            return true;
        }

        var deletedMessage = new DeletedMessage();
        deletedMessage.userId = prefs.getUserId();
        deletedMessage.dialogId = prefs.getDialogId();
        deletedMessage.messageId = prefs.getMessageId();
        deletedMessage.entityCreateDate = prefs.getRequestCatchTime();

        FileLog.d("saving message " + prefs.getMessageId() + " for " + prefs.getDialogId() + " with topic " + prefs.getTopicId());

        AyuMessageUtils.map(prefs, deletedMessage);
        AyuMessageUtils.mapMedia(prefs, deletedMessage, true);

        Long fakeMsgId;
        synchronized (deletedMessageDao) {
            Boolean existsAgain = withDaoRetry(
                    "onMessageDeletedInner#existsAgain",
                    () -> deletedMessageDao.exists(prefs.getUserId(), prefs.getDialogId(), prefs.getTopicId(), prefs.getMessageId())
            );
            if (existsAgain == null) {
                return false;
            }
            if (existsAgain) {
                return true;
            }
            fakeMsgId = withDaoRetry(
                    "onMessageDeletedInner#insert",
                    () -> deletedMessageDao.insert(deletedMessage)
            );
        }

        if (fakeMsgId == null) {
            return false;
        }

        if (msg != null && msg.reactions != null) {
            processDeletedReactions(fakeMsgId, msg.reactions);
        }
        return true;
    }

    public void saveCollectedMessages(int account, long dialogId, ArrayList<TLRPC.Message> messages) {
        saveCollectedMessages(account, dialogId, messages, null);
    }

    public void saveCollectedMessages(int account, long dialogId, ArrayList<TLRPC.Message> messages, Runnable onComplete) {
        if (messages == null || messages.isEmpty()) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }
        ArrayList<TLRPC.Message> snapshot = new ArrayList<>(messages);
        long userId = UserConfig.getInstance(account).getClientUserId();
        if (userId == 0) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }
        int catchTime = ConnectionsManager.getInstance(account).getCurrentTime();
        executeAsync(() -> {
            if (UserConfig.getInstance(account).getClientUserId() != userId) {
                if (onComplete != null) {
                    onComplete.run();
                }
                return;
            }
            LongSparseArray<ArrayList<Integer>> savedIds = new LongSparseArray<>();
            for (TLRPC.Message message : snapshot) {
                long actualDialogId = dialogId != 0 ? dialogId : MessageObject.getDialogId(message);
                if (actualDialogId == 0) {
                    continue;
                }
                message.dialog_id = actualDialogId;
                long topicId = AyuSavePreferences.resolveTopicId(account, message, actualDialogId);
                AyuSavePreferences prefs = new AyuSavePreferences(message, account, actualDialogId, topicId, message.id, catchTime);
                try {
                    if (onMessageDeletedInner(prefs)) {
                        ArrayList<Integer> ids = savedIds.get(actualDialogId);
                        if (ids == null) {
                            savedIds.put(actualDialogId, ids = new ArrayList<>());
                        }
                        ids.add(message.id);
                    }
                } catch (Throwable e) {
                    FileLog.e("saveCollectedMessages", e);
                }
            }
            if (savedIds.size() > 0) {
                AndroidUtilities.runOnUIThread(() -> {
                    for (int i = 0; i < savedIds.size(); i++) {
                        NotificationCenter.getInstance(account).postNotificationName(
                                AyuConstants.MESSAGES_DELETED_NOTIFICATION, savedIds.keyAt(i), savedIds.valueAt(i), catchTime);
                    }
                });
            }
            if (onComplete != null && UserConfig.getInstance(account).getClientUserId() == userId) {
                onComplete.run();
            }
        }, "saveCollectedMessages");
    }

    public void onHistoryFlushed(int account, long dialogId, int minId, int maxId, Consumer<AyuHistoryDeletion> callback) {
        int deleteDate = ConnectionsManager.getInstance(account).getCurrentTime();
        long userId = UserConfig.getInstance(account).getClientUserId();
        if (userId == 0) {
            callback.accept(new AyuHistoryDeletion(dialogId, deleteDate, minId, maxId, new ArrayList<>(), new ArrayList<>(), false));
            return;
        }
        MessagesStorage messagesStorage = MessagesStorage.getInstance(account);
        messagesStorage.getStorageQueue().postRunnable(() -> {
            if (UserConfig.getInstance(account).getClientUserId() != userId) {
                callback.accept(new AyuHistoryDeletion(dialogId, deleteDate, minId, maxId, new ArrayList<>(), new ArrayList<>(), false));
                return;
            }
            ArrayList<TLRPC.Message> snapshot = new ArrayList<>();
            ArrayList<Integer> messageIds = new ArrayList<>();
            SQLiteCursor cursor = null;
            try {
                cursor = messagesStorage.getDatabase().queryFinalized(
                        "SELECT mid, data, date, ttl FROM messages_v2 WHERE uid = " + dialogId
                                + " AND mid BETWEEN " + minId + " AND " + maxId);
                while (cursor.next()) {
                    int id = cursor.intValue(0);
                    messageIds.add(id);
                    NativeByteBuffer data = cursor.byteBufferValue(1);
                    if (data == null) {
                        continue;
                    }
                    try {
                        TLRPC.Message message = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                        if (message == null) {
                            continue;
                        }
                        message.readAttachPath(data, userId);
                        message.id = id;
                        message.dialog_id = dialogId;
                        message.date = cursor.intValue(2);
                        if (message.ttl == 0) {
                            message.ttl = cursor.intValue(3);
                        }
                        if (!AyuState.isDeletePermitted(dialogId, id)) {
                            snapshot.add(message);
                        }
                    } catch (Exception e) {
                        FileLog.e("captureHistory", e);
                    } finally {
                        data.reuse();
                    }
                }
            } catch (Exception e) {
                messagesStorage.checkSQLException(e);
                callback.accept(new AyuHistoryDeletion(dialogId, deleteDate, minId, maxId, messageIds, new ArrayList<>(), false));
                return;
            } finally {
                if (cursor != null) {
                    cursor.dispose();
                }
            }
            if (!AyuSavePreferences.saveDeletedMessageFor(account, dialogId, 0)) {
                callback.accept(new AyuHistoryDeletion(dialogId, deleteDate, minId, maxId, messageIds, new ArrayList<>(), true));
                return;
            }
            executeAsync(() -> {
                if (UserConfig.getInstance(account).getClientUserId() != userId) {
                    callback.accept(new AyuHistoryDeletion(dialogId, deleteDate, minId, maxId, messageIds, new ArrayList<>(), false));
                    return;
                }
                ArrayList<Integer> savedIds = new ArrayList<>();
                for (TLRPC.Message message : snapshot) {
                    try {
                        long topicId = AyuSavePreferences.resolveTopicId(account, message, dialogId);
                        if (onMessageDeletedInner(new AyuSavePreferences(message, account, dialogId, topicId, message.id, deleteDate))) {
                            savedIds.add(message.id);
                        }
                    } catch (Throwable e) {
                        FileLog.e("saveHistory", e);
                    }
                }
                if (UserConfig.getInstance(account).getClientUserId() == userId) {
                    callback.accept(new AyuHistoryDeletion(dialogId, deleteDate, minId, maxId, messageIds, savedIds, true));
                }
            }, "saveHistory");
        });
    }

    private void processDeletedReactions(long fakeMessageId, TLRPC.TL_messageReactions reactions) {
        for (var reaction : reactions.results) {
            if (reaction.reaction instanceof TLRPC.TL_reactionEmpty) {
                continue;
            }

            var deletedReaction = new DeletedMessageReaction();
            deletedReaction.deletedMessageId = fakeMessageId;
            deletedReaction.count = reaction.count;
            deletedReaction.selfSelected = reaction.chosen;

            if (reaction.reaction instanceof TLRPC.TL_reactionEmoji) {
                deletedReaction.emoticon = ((TLRPC.TL_reactionEmoji) reaction.reaction).emoticon;
            } else if (reaction.reaction instanceof TLRPC.TL_reactionCustomEmoji) {
                deletedReaction.documentId = ((TLRPC.TL_reactionCustomEmoji) reaction.reaction).document_id;
                deletedReaction.isCustom = true;
            } else {
                continue;
            }

            withDaoRetry(
                    "processDeletedReactions#insertReaction",
                    () -> {
                        deletedMessageDao.insertReaction(deletedReaction);
                        return null;
                    }
            );
        }
    }

    public boolean hasAnyRevisions(long userId, long dialogId, int messageId) {
        return editedMessageDao.hasAnyRevisions(userId, dialogId, messageId);
    }

    public List<EditedMessage> getRevisions(long userId, long dialogId, int messageId) {
        return editedMessageDao.getAllRevisions(userId, dialogId, messageId);
    }

    public DeletedMessageFull getMessage(long userId, long dialogId, int messageId) {
        return deletedMessageDao.getMessage(userId, dialogId, messageId);
    }

    public String getMediaPath(long userId, long dialogId, int messageId) {
        return deletedMessageDao.getMediaPath(userId, dialogId, messageId);
    }

    public List<DeletedMessageFull> getMessagesNewestFirst(long userId, long dialogId, long startId, long endId, int limit) {
        return deletedMessageDao.getMessagesNewestFirst(userId, dialogId, startId, endId, limit);
    }

    public List<DeletedMessageFull> getTopicMessagesNewestFirst(long userId, long dialogId, long topicId, long startId, long endId, int limit) {
        return deletedMessageDao.getTopicMessagesNewestFirst(userId, dialogId, topicId, startId, endId, limit);
    }

    public List<DeletedMessageFull> getThreadMessagesNewestFirst(long userId, long dialogId, long threadMessageId, long startId, long endId, int limit) {
        return deletedMessageDao.getThreadMessagesNewestFirst(userId, dialogId, threadMessageId, startId, endId, limit);
    }

    public List<DeletedMessageFull> getMessages(long userId, long dialogId, long startId, long endId, int limit) {
        return deletedMessageDao.getMessages(userId, dialogId, startId, endId, limit);
    }

    public List<DeletedMessageFull> getTopicMessages(long userId, long dialogId, long topicId, long startId, long endId, int limit) {
        return deletedMessageDao.getTopicMessages(userId, dialogId, topicId, startId, endId, limit);
    }

    public List<DeletedMessageFull> getThreadMessages(long userId, long dialogId, long threadMessageId, long startId, long endId, int limit) {
        return deletedMessageDao.getThreadMessages(userId, dialogId, threadMessageId, startId, endId, limit);
    }

    public List<DeletedMessageFull> getHistoryMessages(long userId, long dialogId, long topicId, long threadMessageId, int startId, int endId, int limit, boolean ascending) {
        if (topicId != 0) {
            return ascending
                    ? deletedMessageDao.getTopicMessages(userId, dialogId, topicId, startId, endId, limit)
                    : deletedMessageDao.getTopicMessagesNewestFirst(userId, dialogId, topicId, startId, endId, limit);
        }
        if (threadMessageId != 0) {
            return ascending
                    ? deletedMessageDao.getThreadMessages(userId, dialogId, threadMessageId, startId, endId, limit)
                    : deletedMessageDao.getThreadMessagesNewestFirst(userId, dialogId, threadMessageId, startId, endId, limit);
        }
        return ascending
                ? deletedMessageDao.getMessages(userId, dialogId, startId, endId, limit)
                : deletedMessageDao.getMessagesNewestFirst(userId, dialogId, startId, endId, limit);
    }

    public Integer getMessageIdAtDate(long userId, long dialogId, long topicId, long threadMessageId, int date) {
        return deletedMessageDao.getMessageIdAtDate(userId, dialogId, topicId, threadMessageId, date);
    }

    public Integer getEncryptedMessageIdAtDate(long userId, long dialogId, int date) {
        return deletedMessageDao.getEncryptedMessageIdAtDate(userId, dialogId, date);
    }

    public List<DeletedMessageFull> searchByText(long userId, long dialogId, String query, int limit) {
        if (TextUtils.isEmpty(query)) {
            return new ArrayList<>();
        }
        return deletedMessageDao.searchByText(userId, dialogId, escapeSearchQuery(query), limit);
    }

    public List<DeletedMessageFull> searchByTextTopic(long userId, long dialogId, long topicId, String query, int limit) {
        if (TextUtils.isEmpty(query)) {
            return new ArrayList<>();
        }
        return deletedMessageDao.searchByTextTopic(userId, dialogId, topicId, escapeSearchQuery(query), limit);
    }

    private static String escapeSearchQuery(String query) {
        return query == null ? "" : query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public List<DeletedMessageFull> getMessagesGroupedIn(long userId, long dialogId, List<Long> groupedIds) {
        if (groupedIds == null || groupedIds.isEmpty()) {
            return new ArrayList<>();
        }
        return deletedMessageDao.getMessagesGroupedIn(userId, dialogId, groupedIds);
    }

    public List<Integer> getExistingMessageIds(long userId, long dialogId, List<Integer> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) {
            return new ArrayList<>();
        }
        return deletedMessageDao.getExistingMessageIds(userId, dialogId, messageIds);
    }

    public List<DeletedMessageFull> getMessagesByIds(long userId, long dialogId, List<Integer> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) {
            return new ArrayList<>();
        }
        return deletedMessageDao.getMessagesByIds(userId, dialogId, messageIds);
    }

    public void delete(long userId, long dialogId, int messageId) {
        var msg = getMessage(userId, dialogId, messageId);
        if (msg == null) {
            return;
        }

        deletedMessageDao.delete(userId, dialogId, messageId);

        if (!TextUtils.isEmpty(msg.message.mediaPath)) {
            var p = new File(msg.message.mediaPath);
            try {
                if (p.exists() && !p.delete()) {
                    p.deleteOnExit();
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }

    public void deleteMessages(long userId, long dialogId, List<Integer> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) {
            return;
        }

        deletedMessageDao.deleteMessages(userId, dialogId, messageIds);
        editedMessageDao.deleteByDialogIdAndMessageIds(dialogId, messageIds);

        for (int messageId : messageIds) {
            var msg = getMessage(userId, dialogId, messageId);
            if (msg == null) {
                continue;
            }

            if (!TextUtils.isEmpty(msg.message.mediaPath)) {
                var p = new File(msg.message.mediaPath);
                try {
                    if (p.exists() && !p.delete()) {
                        p.deleteOnExit();
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
        }
    }

    public void deleteRevision(long fakeId) {
        String mediaPath = editedMessageDao.getMediaPathByFakeId(fakeId);
        int deleted = editedMessageDao.deleteByFakeId(fakeId);
        if (deleted == 0) {
            return;
        }
        if (!TextUtils.isEmpty(mediaPath)) {
            File p = new File(mediaPath);
            try {
                if (p.exists() && !p.delete()) {
                    p.deleteOnExit();
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }

    public void deleteCurrent(long dialogId, long mergeDialogId, Runnable callback) {
        List<DeletedMessageFull> messages = deletedMessageDao.getMessagesByDialog(dialogId);

        if (mergeDialogId != 0) {
            List<DeletedMessageFull> mergeMessages = deletedMessageDao.getMessagesByDialog(mergeDialogId);
            messages.addAll(mergeMessages);
        }

        // Delete messages and their edit history from database
        deletedMessageDao.delete(dialogId);
        editedMessageDao.delete(dialogId);

        if (mergeDialogId != 0) {
            deletedMessageDao.delete(mergeDialogId);
            editedMessageDao.delete(mergeDialogId);
        }

        // Clean up media files
        for (DeletedMessageFull msg : messages) {
            if (msg.message.mediaPath != null && !msg.message.mediaPath.isEmpty()) {
                File mediaFile = new File(msg.message.mediaPath);
                try {
                    if (mediaFile.exists() && !mediaFile.delete()) {
                        mediaFile.deleteOnExit();
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
        }

        if (callback != null) {
            callback.run();
        }
    }

    public boolean isAyuDeletedMessageId(long userId, long dialogId, int messageId) {
        if (userId == 0 || dialogId == 0 || messageId == 0) {
            return false;
        }
        return AyuMessagesController.getInstance().getMessage(userId, dialogId, messageId) != null;
    }

    public int getDeletedCount(long userId, long dialogId) {
        return deletedMessageDao.countByDialog(userId, dialogId);
    }

    public List<DeletedMessageFull> getLatestMessages(long userId, long dialogId, int limit) {
        return deletedMessageDao.getLatestMessages(userId, dialogId, limit);
    }

    public List<DeletedMessageFull> getOlderMessagesBefore(long userId, long dialogId, int before, int limit) {
        return deletedMessageDao.getOlderMessagesBefore(userId, dialogId, before, limit);
    }

    public void updateMediaPath(long userId, long dialogId, int messageId, String newPath) {
        deletedMessageDao.updateMediaPathIfEmpty(userId, dialogId, messageId, newPath);
    }

    public void clean() {
        AyuData.clean();
        AyuData.create();

        refreshDaos();

        cleanAttachmentsFolder();

        // force to recreate a database to avoid crash
        instance = null;
    }

    private void cleanAttachmentsFolder() {
        FileUtil.deleteDirectory(attachmentsPath);
        initializeAttachmentsFolder();
    }
}
