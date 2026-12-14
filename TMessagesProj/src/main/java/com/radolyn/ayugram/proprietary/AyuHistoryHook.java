/*
 * This is the source code of AyuGram for Android.
 *
 * We do not and cannot prevent the use of our code,
 * but be respectful and credit the original author.
 *
 * Copyright @Radolyn, 2023
 */

package com.radolyn.ayugram.proprietary;

import android.text.TextUtils;

import androidx.collection.LongSparseArray;

import com.radolyn.ayugram.database.entities.DeletedMessageFull;
import com.radolyn.ayugram.database.entities.DeletedMessageReaction;
import com.radolyn.ayugram.messages.AyuMessagesController;
import com.radolyn.ayugram.proprietary.AyuMessageUtils;
import com.radolyn.ayugram.utils.seq.AyuSequentialUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.function.Predicate;

import tw.nekomimi.nekogram.helpers.MessageHelper;

import xyz.nextalone.nagram.NaConfig;

public abstract class AyuHistoryHook {

    public static AyuHistoryPagination.Page<DeletedMessageFull> doHookSync(
            int currentAccount,
            TLRPC.messages_Messages messagesRes,
            LongSparseArray<TLRPC.User> usersDict,
            LongSparseArray<TLRPC.Chat> chatsDict,
            long dialogId, long topicId, int loadType,
            int count, int offsetId, int offsetDate, boolean isCache,
            boolean isChannelComment, long threadMessageId, boolean isTopic
    ) {
        if (BuildVars.TURBO_BASE || !NaConfig.INSTANCE.getEnableSaveDeletedMessages().Bool()) {
            return null;
        }
        boolean encrypted = DialogObject.isEncryptedDialog(dialogId);
        int minId = Integer.MAX_VALUE;
        int maxId = Integer.MIN_VALUE;
        boolean onlyServiceMessages = true;
        Set<Integer> existingIds = new HashSet<>();
        for (int i = 0; i < messagesRes.messages.size(); i++) {
            TLRPC.Message message = messagesRes.messages.get(i);
            int id = message.id;
            existingIds.add(id);
            if ((encrypted ? id < 0 : id > 0) && !(message instanceof TLRPC.TL_messageEmpty)) {
                if (id < minId) minId = id;
                if (id > maxId) maxId = id;
                if (!(message instanceof TLRPC.TL_messageService)) {
                    onlyServiceMessages = false;
                }
            }
        }
        if (isCache && !encrypted && minId > maxId) {
            return null;
        }

        long clientUserId = UserConfig.getInstance(currentAccount).clientUserId;
        AyuMessagesController ayuController = AyuMessagesController.getInstance();
        boolean isMonoForum = isMonoForum(currentAccount, dialogId);
        long savedTopicId = isMonoForum ? (topicId != 0 ? topicId : threadMessageId) : (isTopic ? topicId : 0);
        long savedThreadId = savedTopicId == 0 && isChannelComment ? threadMessageId : 0;

        if (loadType == MessagesController.LOAD_AROUND_DATE && offsetDate > 0
                && ((encrypted ? offsetId >= 0 : offsetId <= 0) || onlyServiceMessages)) {
            Integer savedId = encrypted
                    ? ayuController.getEncryptedMessageIdAtDate(clientUserId, dialogId, offsetDate)
                    : ayuController.getMessageIdAtDate(clientUserId, dialogId, savedTopicId, savedThreadId, offsetDate);
            offsetId = savedId != null ? savedId : encrypted ? -1 : 1;
        }
        boolean hasAnchor = encrypted ? offsetId < 0 : offsetId > 0;
        AyuHistoryPagination.Direction direction;
        if (loadType == MessagesController.LOAD_FORWARD) {
            direction = AyuHistoryPagination.Direction.FORWARD;
        } else if (hasAnchor && (loadType == MessagesController.LOAD_FROM_UNREAD
                || loadType == MessagesController.LOAD_AROUND_MESSAGE || loadType == MessagesController.LOAD_AROUND_DATE)) {
            direction = AyuHistoryPagination.Direction.AROUND;
        } else {
            direction = AyuHistoryPagination.Direction.BACKWARD;
        }

        if (encrypted) {
            if (minId > maxId || onlyServiceMessages) {
                minId = Integer.MIN_VALUE;
                maxId = -1;
            }
            if (direction == AyuHistoryPagination.Direction.BACKWARD) {
                minId = hasAnchor ? offsetId + 1 : Integer.MIN_VALUE;
                if (messagesRes.messages.size() < count) maxId = -1;
            } else if (direction == AyuHistoryPagination.Direction.FORWARD) {
                maxId = offsetId > Integer.MIN_VALUE ? offsetId - 1 : Integer.MIN_VALUE;
                if (messagesRes.messages.size() < count) minId = Integer.MIN_VALUE;
            } else {
                minId = Math.min(minId, offsetId);
                maxId = Math.max(maxId, offsetId);
                if (messagesRes.messages.size() < count) {
                    int olderCount = 0;
                    int newerCount = 0;
                    for (TLRPC.Message message : messagesRes.messages) {
                        if (message.id < 0 && message.id > offsetId) olderCount++;
                        if (message.id <= offsetId) newerCount++;
                    }
                    if (olderCount < count / 2) maxId = -1;
                    if (newerCount < count / 2) minId = Integer.MIN_VALUE;
                }
            }
        } else {
            if (minId > maxId || (onlyServiceMessages && !isCache)) {
                minId = 1;
                maxId = Integer.MAX_VALUE;
            } else if (reachesDialogEnd(currentAccount, dialogId, savedTopicId, isTopic || isMonoForum, maxId)) {
                maxId = Integer.MAX_VALUE;
            }
            if (direction == AyuHistoryPagination.Direction.BACKWARD) {
                maxId = offsetId > 0 ? offsetId - 1 : Integer.MAX_VALUE;
                if (!isCache && messagesRes.messages.size() < count) {
                    minId = 1;
                }
            } else if (direction == AyuHistoryPagination.Direction.FORWARD) {
                minId = offsetId;
                if (!isCache && messagesRes.messages.size() < count) {
                    maxId = Integer.MAX_VALUE;
                }
            } else {
                minId = Math.min(minId, offsetId);
                maxId = Math.max(maxId, offsetId);
                if (!isCache && messagesRes.messages.size() < count) {
                    int olderCount = 0;
                    int newerCount = 0;
                    for (TLRPC.Message message : messagesRes.messages) {
                        if (message.id > 0 && message.id <= offsetId) olderCount++;
                        if (message.id > offsetId) newerCount++;
                    }
                    int requestedOlder = loadType == MessagesController.LOAD_AROUND_MESSAGE ? count / 2
                            : loadType == MessagesController.LOAD_AROUND_DATE ? 5
                            : threadMessageId != 0 && !isMonoForum ? 10 : 6;
                    requestedOlder = Math.min(count, requestedOlder);
                    if (olderCount < requestedOlder) minId = 1;
                    if (newerCount < count - requestedOlder) maxId = Integer.MAX_VALUE;
                }
            }
        }

        Map<Integer, TLRPC.TL_message> mappedMessages = new HashMap<>();
        AyuHistoryPagination.Source<DeletedMessageFull> source = (start, end, limit, ascending) -> ayuController.getHistoryMessages(
                clientUserId, dialogId, savedTopicId, savedThreadId, start, end, limit, ascending);
        Predicate<DeletedMessageFull> canDisplay = full -> {
            if (existingIds.contains(full.message.messageId)) {
                return true;
            }
            if (!hasContent(full)) {
                return false;
            }
            try {
                mappedMessages.put(full.message.messageId, map(full, currentAccount));
                return true;
            } catch (Exception e) {
                FileLog.e("AyuHistoryHook.map", e);
                return false;
            }
        };
        AyuHistoryPagination.Page<DeletedMessageFull> page = encrypted
                ? AyuHistoryPagination.loadEncrypted(direction, offsetId, minId, maxId, count, source, full -> full.message.messageId, canDisplay)
                : AyuHistoryPagination.load(direction, offsetId, minId, maxId, count, source, full -> full.message.messageId, canDisplay);
        Set<Long> groupIds = new HashSet<>();
        ArrayList<Long> usersToLoad = new ArrayList<>();
        ArrayList<Long> chatsToLoad = new ArrayList<>();
        ArrayList<Long> emojiToLoad = new ArrayList<>();

        if (!page.messages.isEmpty()) {
            messagesRes.messages.removeIf(message -> !page.contains(message.id));
            ArrayList<TLRPC.Message> injected = new ArrayList<>();
            ArrayList<DeletedMessageFull> injectedFulls = new ArrayList<>();

            for (DeletedMessageFull full : page.messages) {
                if (existingIds.contains(full.message.messageId)) {
                    continue;
                }
                TLRPC.TL_message msg = mappedMessages.get(full.message.messageId);
                existingIds.add(msg.id);
                injected.add(msg);
                injectedFulls.add(full);
                if (msg.grouped_id != 0) groupIds.add(msg.grouped_id);
                MessagesStorage.addUsersAndChatsFromMessage(msg, usersToLoad, chatsToLoad, emojiToLoad);
            }

            if (!groupIds.isEmpty()) {
                for (DeletedMessageFull full : ayuController.getMessagesGroupedIn(clientUserId, dialogId, new ArrayList<>(groupIds))) {
                    if (!hasContent(full) || existingIds.contains(full.message.messageId) || !page.contains(full.message.messageId)) {
                        continue;
                    }
                    TLRPC.TL_message msg = map(full, currentAccount);
                    existingIds.add(msg.id);
                    injected.add(msg);
                    injectedFulls.add(full);
                    MessagesStorage.addUsersAndChatsFromMessage(msg, usersToLoad, chatsToLoad, emojiToLoad);
                }
            }
            mergeInjected(messagesRes.messages, injected, encrypted);
            scheduleDeletedMediaDownloads(currentAccount, dialogId, injectedFulls, mappedMessages);
        }

        fixReplies(currentAccount, clientUserId, dialogId, messagesRes, usersToLoad, chatsToLoad, emojiToLoad);

        appendAnimatedEmoji(currentAccount, messagesRes, emojiToLoad);

        appendDicts(currentAccount, messagesRes, usersDict, chatsDict, usersToLoad, chatsToLoad);

        return page.messages.isEmpty() ? null : page;
    }

    static void mergeInjected(ArrayList<TLRPC.Message> messages, ArrayList<TLRPC.Message> injected, boolean encrypted) {
        if (encrypted) {
            messages.addAll(injected);
            messages.sort((a, b) -> Integer.compare(a.id, b.id));
            return;
        }
        if (injected.isEmpty()) {
            return;
        }
        injected.sort((a, b) -> Integer.compare(b.id, a.id));
        ArrayList<TLRPC.Message> loaded = new ArrayList<>(messages);
        int[] remainingMaxId = new int[loaded.size() + 1];
        for (int i = loaded.size() - 1; i >= 0; i--) {
            remainingMaxId[i] = Math.max(loaded.get(i).id, remainingMaxId[i + 1]);
        }
        messages.clear();
        int next = 0;
        for (int i = 0; i < loaded.size(); i++) {
            TLRPC.Message message = loaded.get(i);
            while (next < injected.size() && isNewer(injected.get(next), message)) {
                TLRPC.Message candidate = injected.get(next);
                if (message.id <= 0 && candidate.id > 0 && candidate.id <= remainingMaxId[i]) {
                    break;
                }
                messages.add(injected.get(next++));
            }
            messages.add(message);
        }
        while (next < injected.size()) {
            messages.add(injected.get(next++));
        }
    }

    private static boolean isNewer(TLRPC.Message injected, TLRPC.Message loaded) {
        return loaded.id > 0 ? injected.id > loaded.id : injected.date > loaded.date;
    }

    private static void appendDicts(
            int currentAccount, TLRPC.messages_Messages messagesRes,
            LongSparseArray<TLRPC.User> usersDict, LongSparseArray<TLRPC.Chat> chatsDict,
            ArrayList<Long> usersToLoad, ArrayList<Long> chatsToLoad
    ) {
        MessagesController messagesController = MessagesController.getInstance(currentAccount);
        try {
            for (Long uid : usersToLoad) {
                if (usersDict.indexOfKey(uid) >= 0) continue;
                TLRPC.User user = messagesController.getUser(uid);
                if (user != null) {
                    usersDict.put(user.id, user);
                    messagesRes.users.add(user);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        try {
            for (Long cid : chatsToLoad) {
                if (chatsDict.indexOfKey(cid) >= 0) continue;
                TLRPC.Chat chat = messagesController.getChat(cid);
                if (chat != null) {
                    chatsDict.put(chat.id, chat);
                    messagesRes.chats.add(chat);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static void appendUsersAndChats(
            int currentAccount, TLRPC.messages_Messages messagesRes,
            ArrayList<Long> usersToLoad, ArrayList<Long> chatsToLoad
    ) {
        MessagesController messagesController = MessagesController.getInstance(currentAccount);
        Set<Long> existingUsers = new HashSet<>();
        for (int i = 0; i < messagesRes.users.size(); i++) {
            existingUsers.add(messagesRes.users.get(i).id);
        }
        Set<Long> existingChats = new HashSet<>();
        for (int i = 0; i < messagesRes.chats.size(); i++) {
            existingChats.add(messagesRes.chats.get(i).id);
        }
        try {
            for (Long uid : usersToLoad) {
                if (!existingUsers.add(uid)) continue;
                TLRPC.User user = messagesController.getUser(uid);
                if (user != null) {
                    messagesRes.users.add(user);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        try {
            for (Long cid : chatsToLoad) {
                if (!existingChats.add(cid)) continue;
                TLRPC.Chat chat = messagesController.getChat(cid);
                if (chat != null) {
                    messagesRes.chats.add(chat);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static boolean isMonoForum(int currentAccount, long dialogId) {
        try {
            return MessagesController.getInstance(currentAccount).isMonoForum(dialogId);
        } catch (Exception e) {
            FileLog.e("AyuHistoryHook.isMonoForum", e);
            return false;
        }
    }

    private static final class ReplyKey {
        final long dialogId;
        final int messageId;

        ReplyKey(long dialogId, int messageId) {
            this.dialogId = dialogId;
            this.messageId = messageId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ReplyKey)) return false;
            ReplyKey other = (ReplyKey) o;
            return dialogId == other.dialogId && messageId == other.messageId;
        }

        @Override
        public int hashCode() {
            return Long.hashCode(dialogId) * 31 + messageId;
        }
    }

    private static ReplyKey replyKeyOf(TLRPC.Message msg, long defaultDialogId) {
        long targetDialogId = MessageObject.getReplyToDialogId(msg);
        if (targetDialogId == 0) {
            targetDialogId = msg.dialog_id != 0 ? msg.dialog_id : defaultDialogId;
        }
        return new ReplyKey(targetDialogId, msg.reply_to.reply_to_msg_id);
    }

    private static void collectReplyId(TLRPC.Message msg, Set<ReplyKey> replyIds, long defaultDialogId) {
        if (msg == null || msg.reply_to == null) {
            return;
        }
        if (msg.reply_to.story_id != 0 || msg.replyMessage != null) {
            return;
        }
        int replyToMsgId = msg.reply_to.reply_to_msg_id;
        if (replyToMsgId > 0) {
            replyIds.add(replyKeyOf(msg, defaultDialogId));
        }
    }

    private static void fixReplies(
            int currentAccount, long clientUserId, long dialogId,
            TLRPC.messages_Messages messagesRes,
            ArrayList<Long> usersToLoad, ArrayList<Long> chatsToLoad, ArrayList<Long> emojiToLoad
    ) {
        Set<ReplyKey> replyIds = new HashSet<>();
        for (int i = 0; i < messagesRes.messages.size(); i++) {
            collectReplyId(messagesRes.messages.get(i), replyIds, dialogId);
        }
        if (replyIds.isEmpty()) {
            return;
        }

        Map<Long, ArrayList<Integer>> idsByDialog = new HashMap<>();
        for (ReplyKey key : replyIds) {
            idsByDialog.computeIfAbsent(key.dialogId, k -> new ArrayList<>()).add(key.messageId);
        }

        Map<ReplyKey, TLRPC.Message> replyTargets = new HashMap<>();
        try {
            for (Map.Entry<Long, ArrayList<Integer>> entry : idsByDialog.entrySet()) {
                for (DeletedMessageFull full : AyuMessagesController.getInstance()
                        .getMessagesByIds(clientUserId, entry.getKey(), entry.getValue())) {
                    if (!hasContent(full)) {
                        continue;
                    }
                    TLRPC.TL_message target = map(full, currentAccount);
                    replyTargets.put(new ReplyKey(entry.getKey(), target.id), target);
                }
            }
        } catch (Exception e) {
            FileLog.e("AyuHistoryHook.fixReplies#deleted", e);
        }

        Set<ReplyKey> missing = new HashSet<>();
        for (ReplyKey replyId : replyIds) {
            if (!replyTargets.containsKey(replyId)) {
                missing.add(replyId);
            }
        }
        for (Map.Entry<ReplyKey, TLRPC.Message> entry : loadCachedReplies(currentAccount, missing).entrySet()) {
            replyTargets.putIfAbsent(entry.getKey(), entry.getValue());
        }

        if (replyTargets.isEmpty()) {
            return;
        }

        for (int i = 0; i < messagesRes.messages.size(); i++) {
            TLRPC.Message msg = messagesRes.messages.get(i);
            if (msg == null || msg.reply_to == null || msg.replyMessage != null) {
                continue;
            }
            if (msg.reply_to.story_id != 0) {
                continue;
            }
            TLRPC.Message target = replyTargets.get(replyKeyOf(msg, dialogId));
            if (target == null || target.id == msg.id && MessageObject.getDialogId(target) == MessageObject.getDialogId(msg)) {
                continue;
            }
            msg.replyMessage = target;
            if (msg.reply_to.reply_to_peer_id == null && target.peer_id != null) {
                msg.reply_to.reply_to_peer_id = target.peer_id;
            }
            MessagesStorage.addUsersAndChatsFromMessage(target, usersToLoad, chatsToLoad, emojiToLoad);
        }
    }

    private static void appendAnimatedEmoji(int currentAccount, TLRPC.messages_Messages messagesRes, ArrayList<Long> emojiToLoad) {
        if (emojiToLoad.isEmpty()) {
            return;
        }
        MessagesStorage storage = MessagesStorage.getInstance(currentAccount);
        ArrayList<TLRPC.Document> documents = new ArrayList<>();
        try {
            if (Thread.currentThread() == storage.getStorageQueue()) {
                storage.getAnimatedEmoji(TextUtils.join(",", emojiToLoad), documents);
            } else {
                CountDownLatch latch = new CountDownLatch(1);
                storage.getStorageQueue().postRunnable(() -> {
                    try {
                        storage.getAnimatedEmoji(TextUtils.join(",", emojiToLoad), documents);
                    } catch (Exception e) {
                        FileLog.e("AyuHistoryHook.appendAnimatedEmoji#query", e);
                    } finally {
                        latch.countDown();
                    }
                });
                latch.await();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        } catch (Exception e) {
            FileLog.e("AyuHistoryHook.appendAnimatedEmoji", e);
            return;
        }

        if (documents.isEmpty()) {
            return;
        }
        if (messagesRes.animatedEmoji == null) {
            messagesRes.animatedEmoji = new ArrayList<>();
        }
        Set<Long> existing = new HashSet<>();
        for (int i = 0; i < messagesRes.animatedEmoji.size(); i++) {
            existing.add(messagesRes.animatedEmoji.get(i).id);
        }
        for (TLRPC.Document document : documents) {
            if (existing.add(document.id)) {
                messagesRes.animatedEmoji.add(document);
            }
        }
    }

    private static Map<ReplyKey, TLRPC.Message> loadCachedReplies(int currentAccount, Set<ReplyKey> keys) {
        Map<ReplyKey, TLRPC.Message> result = new HashMap<>();
        for (ReplyKey key : keys) {
            if (key.dialogId == 0) {
                continue;
            }
            try {
                TLRPC.Message message = MessageHelper.getInstance(currentAccount).getMessage(key.dialogId, key.messageId);
                if (message != null && !(message instanceof TLRPC.TL_messageEmpty)) {
                    if (message.dialog_id == 0) {
                        message.dialog_id = key.dialogId;
                    }
                    message.id = key.messageId;
                    MessageObject.normalizeFlags(message);
                    result.put(key, message);
                }
            } catch (Exception e) {
                FileLog.e("AyuHistoryHook.loadCachedReplies", e);
            }
        }
        return result;
    }

    private static boolean reachesDialogEnd(
            int currentAccount,
            long dialogId, long topicId, boolean isTopic, int maxId
    ) {
        try {
            MessagesController messagesController = MessagesController.getInstance(currentAccount);
            if (isTopic && topicId != 0) {
                TLRPC.TL_forumTopic topic = messagesController.getTopicsController().findTopic(-dialogId, topicId);
                if (topic != null) {
                    return topic.top_message <= maxId;
                }
            } else {
                TLRPC.Dialog dialog = messagesController.getDialog(dialogId);
                if (dialog != null) {
                    return dialog.top_message <= maxId;
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return false;
    }

    private static TLRPC.TL_message map(DeletedMessageFull deletedMessageFull, int accountId) {
        TLRPC.Reaction reaction;
        TLRPC.TL_message tlMessage = new TLRPC.TL_message();
        AyuMessageUtils.map(deletedMessageFull.message, tlMessage, accountId);
        List<DeletedMessageReaction> reactionsList = deletedMessageFull.reactions;
        if (reactionsList != null && !reactionsList.isEmpty()) {
            tlMessage.reactions = new TLRPC.TL_messageReactions();
            int orderIndex = 0;
            for (DeletedMessageReaction deletedMessageReaction : deletedMessageFull.reactions) {
                TLRPC.TL_reactionCount reactionCount = new TLRPC.TL_reactionCount();
                reactionCount.count = deletedMessageReaction.count;
                reactionCount.chosen = deletedMessageReaction.selfSelected;
                orderIndex++;
                reactionCount.chosen_order = orderIndex;
                if (deletedMessageReaction.isCustom) {
                    var customEmoji = new TLRPC.TL_reactionCustomEmoji();
                    customEmoji.document_id = deletedMessageReaction.documentId;
                    reaction = customEmoji;
                } else {
                    var emoji = new TLRPC.TL_reactionEmoji();
                    emoji.emoticon = deletedMessageReaction.emoticon;
                    reaction = emoji;
                }
                reactionCount.reaction = reaction;
                tlMessage.reactions.results.add(reactionCount);
            }
        }
        tlMessage.ayuDeleted = true;
        AyuMessageUtils.mapMedia(deletedMessageFull.message, tlMessage, accountId);
        MessageObject.normalizeFlags(tlMessage);
        return tlMessage;
    }

    public static boolean isHistoryPage(Object page) {
        return page instanceof AyuHistoryPagination.Page<?>;
    }

    public static boolean pageHasMoreOlder(Object page) {
        return page instanceof AyuHistoryPagination.Page<?> historyPage && historyPage.hasMoreOlder;
    }

    public static boolean pageHasMoreNewer(Object page) {
        return page instanceof AyuHistoryPagination.Page<?> historyPage && historyPage.hasMoreNewer;
    }

    private static void scheduleDeletedMediaDownloads(int currentAccount, long dialogId, ArrayList<DeletedMessageFull> fulls, Map<Integer, TLRPC.TL_message> mappedMessages) {
        ArrayList<MessageObject> toDownload = new ArrayList<>();
        ArrayList<DeletedMessageFull> targets = new ArrayList<>();
        long limit = ApplicationLoader.isConnectedToWiFi()
                ? NaConfig.INSTANCE.getSaveMediaOnWiFiLimit().Long()
                : NaConfig.INSTANCE.getSaveMediaOnCellularDataLimit().Long();
        for (DeletedMessageFull full : fulls) {
            TLRPC.TL_message msg = mappedMessages.get(full.message.messageId);
            if (msg == null) {
                continue;
            }
            if (!TextUtils.isEmpty(full.message.mediaPath) && new File(full.message.mediaPath).exists()) {
                continue;
            }
            long size = MessageObject.getMessageSize(msg);
            if (size > 0 && size > limit) {
                continue;
            }
            MessageObject messageObject = new MessageObject(currentAccount, msg, false, true);
            if (!AyuMessageUtils.isMediaDownloadable(messageObject, false)) {
                continue;
            }
            toDownload.add(messageObject);
            targets.add(full);
        }
        if (toDownload.isEmpty()) {
            return;
        }
        AyuMessagesController.getInstance().executeAsync(() -> {
            AyuSequentialUtils.loadDocumentsSync(currentAccount, toDownload);
            AyuMessagesController ayuController = AyuMessagesController.getInstance();
            for (int i = 0; i < targets.size(); i++) {
                DeletedMessageFull full = targets.get(i);
                File saved = AyuMessageUtils.saveMediaToAttachments(currentAccount, full.message, toDownload.get(i));
                if (saved != null) {
                    ayuController.updateMediaPath(full.message.userId, dialogId, full.message.messageId, saved.getAbsolutePath());
                }
            }
        }, "downloadDeletedMedia");
    }

    private static boolean hasContent(DeletedMessageFull messageFull) {
        return messageFull != null && AyuMessageUtils.hasContent(messageFull.message);
    }
}
