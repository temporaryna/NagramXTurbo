package com.radolyn.ayugram.proprietary;

import android.text.TextUtils;
import android.util.Pair;
import android.util.SparseArray;

import androidx.collection.LongSparseArray;

import com.radolyn.ayugram.database.entities.DeletedMessageFull;
import com.radolyn.ayugram.database.entities.DeletedMessageReaction;
import com.radolyn.ayugram.messages.AyuMessagesController;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.TLRPC.MessageReplyHeader;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public abstract class AyuHistoryHook {

    private static final int GHOST_PAGE_SIZE = 100;
    private static final int GHOST_RANGE_LIMIT = 16;
    private static final int GHOST_CHAT_LIMIT = 64;

    private static final class PendingGhostPages {
        final ArrayDeque<int[]> ranges = new ArrayDeque<>();
        boolean isLoading;
    }

    private static final SparseArray<PendingGhostPages> ghostPagesByChat = new SparseArray<>();

    public interface GhostPageCallback {
        void onPageLoaded(int fetchedCount, int lowestFetchedId);
    }

    public static void enqueueGhostPage(int classGuid, int lowestId, int highestId) {
        if (highestId <= 0 || lowestId > highestId) {
            return;
        }
        PendingGhostPages pages;
        synchronized (ghostPagesByChat) {
            pages = ghostPagesByChat.get(classGuid);
            if (pages == null) {
                while (ghostPagesByChat.size() >= GHOST_CHAT_LIMIT) {
                    ghostPagesByChat.removeAt(0);
                }
                pages = new PendingGhostPages();
                ghostPagesByChat.put(classGuid, pages);
            }
        }
        synchronized (pages) {
            // окно самой свежей загрузки первое; при быстром скролле старые окна вытесняются —
            // их ghost'ы догрузятся при следующем открытии чата, а не лавиной прямо сейчас
            pages.ranges.addFirst(new int[]{lowestId, highestId});
            while (pages.ranges.size() > GHOST_RANGE_LIMIT) {
                pages.ranges.removeLast();
            }
        }
    }

    public static void requestGhostPage(int currentAccount, int classGuid, long dialogId, long topicId, boolean isChannelComment, long threadMessageId, boolean isTopic) {
        PendingGhostPages pages;
        synchronized (ghostPagesByChat) {
            pages = ghostPagesByChat.get(classGuid);
        }
        if (pages == null) {
            return;
        }
        int[] range;
        synchronized (pages) {
            if (pages.isLoading || pages.ranges.isEmpty()) {
                return;
            }
            range = pages.ranges.peekFirst();
            pages.isLoading = true;
        }
        requestPageAsync(currentAccount, dialogId, range[0], range[1], topicId, isChannelComment, threadMessageId, isTopic, (fetchedCount, lowestFetchedId) -> {
            synchronized (pages) {
                pages.isLoading = false;
                if (fetchedCount < GHOST_PAGE_SIZE || lowestFetchedId == Integer.MAX_VALUE || lowestFetchedId <= range[0]) {
                    pages.ranges.remove(range);
                } else {
                    range[1] = lowestFetchedId - 1;
                }
            }
        });
    }

    public static void clearGhostPages(int classGuid) {
        synchronized (ghostPagesByChat) {
            ghostPagesByChat.remove(classGuid);
        }
    }

    private static void requestPageAsync(int currentAccount, long dialogId, long startId, long endId, long topicId, boolean isChannelComment, long threadMessageId, boolean isTopic, GhostPageCallback callback) {
        MessagesStorage storage = MessagesStorage.getInstance(currentAccount);
        storage.getStorageQueue().postRunnable(() -> {
            boolean[] isPageDelivered = new boolean[1];
            try {
                deliverGhostPage(storage, currentAccount, dialogId, startId, endId, topicId, isChannelComment, threadMessageId, isTopic, callback, isPageDelivered);
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (!isPageDelivered[0]) {
                    callback.onPageLoaded(0, 0);
                }
            }
        });
    }

    private static void deliverGhostPage(MessagesStorage storage, int currentAccount, long dialogId, long startId, long endId, long topicId, boolean isChannelComment, long threadMessageId, boolean isTopic, GhostPageCallback callback, boolean[] isPageDelivered) {
        MessagesController messagesController = MessagesController.getInstance(currentAccount);
        long clientUserId = UserConfig.getInstance(currentAccount).clientUserId;
        AyuMessagesController ayuController = AyuMessagesController.getInstance();
        LongSparseArray<TLRPC.TL_message> messagesById = new LongSparseArray<>();
        Set<Long> groupIds = new HashSet<>();
        Set<Integer> replyIds = new HashSet<>();
        List<DeletedMessageFull> deletedMessages;

        if (isChannelComment) {
            deletedMessages = ayuController.getThreadMessagesNewestFirst(clientUserId, dialogId, threadMessageId, startId, endId, GHOST_PAGE_SIZE);
        } else if (isTopic && topicId != 0) {
            deletedMessages = ayuController.getTopicMessagesNewestFirst(clientUserId, dialogId, topicId, startId, endId, GHOST_PAGE_SIZE);
        } else {
            deletedMessages = ayuController.getMessagesNewestFirst(clientUserId, dialogId, startId, endId, GHOST_PAGE_SIZE);
        }

        if (deletedMessages.isEmpty()) {
            isPageDelivered[0] = true;
            callback.onPageLoaded(0, 0);
            return;
        }

        int lowestFetchedId = Integer.MAX_VALUE;
        for (DeletedMessageFull deletedMessageFull : deletedMessages) {
            if (deletedMessageFull.message != null && deletedMessageFull.message.messageId < lowestFetchedId) {
                lowestFetchedId = deletedMessageFull.message.messageId;
            }
        }
        final int fetchedCount = deletedMessages.size();
        final int lowestFetchedIdValue = lowestFetchedId;
        isPageDelivered[0] = true;
        callback.onPageLoaded(fetchedCount, lowestFetchedIdValue);

        ArrayList<Long> usersToLoad = new ArrayList<>();
        ArrayList<Long> chatsToLoad = new ArrayList<>();
        for (DeletedMessageFull deletedMessageFull : deletedMessages) {
            if (hasContent(deletedMessageFull)) {
                TLRPC.TL_message mappedMessage = map(deletedMessageFull, currentAccount);
                long groupId = mappedMessage.grouped_id;
                if (groupId != 0) {
                    groupIds.add(groupId);
                }
                MessageReplyHeader replyHeader = mappedMessage.reply_to;
                if (replyHeader != null) {
                    replyIds.add(replyHeader.reply_to_msg_id);
                }

                messagesById.put(mappedMessage.id, mappedMessage);
                MessagesStorage.addUsersAndChatsFromMessage(mappedMessage, usersToLoad, chatsToLoad, null);
            }
        }

        ArrayList<Long> uniqueGroupIds = new ArrayList<>(groupIds);
        for (DeletedMessageFull groupedMessageFull : ayuController.getMessagesGroupedIn(clientUserId, dialogId, uniqueGroupIds)) {
            if (hasContent(groupedMessageFull)) {
                if (!messagesById.containsKey(groupedMessageFull.message.messageId)) {
                    TLRPC.TL_message mappedMessage = map(groupedMessageFull, currentAccount);
                    MessageReplyHeader replyHeader = mappedMessage.reply_to;
                    if (replyHeader != null) {
                        replyIds.add(replyHeader.reply_to_msg_id);
                    }
                    messagesById.put(mappedMessage.id, mappedMessage);
                    MessagesStorage.addUsersAndChatsFromMessage(mappedMessage, usersToLoad, chatsToLoad, null);
                }
            }
        }

        ArrayList<Integer> uniqueReplyIds = new ArrayList<>(replyIds);
        for (DeletedMessageFull replyMessageFull : ayuController.getMessagesByIds(clientUserId, dialogId, uniqueReplyIds)) {
            if (hasContent(replyMessageFull)) {
                if (!messagesById.containsKey(replyMessageFull.message.messageId)) {
                    TLRPC.TL_message mappedMessage = map(replyMessageFull, currentAccount);
                    messagesById.put(mappedMessage.id, mappedMessage);
                    MessagesStorage.addUsersAndChatsFromMessage(mappedMessage, usersToLoad, chatsToLoad, null);
                }
            }
        }

        ArrayList<TLRPC.User> fetchedUsers = new ArrayList<>();
        ArrayList<TLRPC.Chat> fetchedChats = new ArrayList<>();
        try {
            if (!usersToLoad.isEmpty()) {
                ArrayList<Long> missingUserIds = new ArrayList<>();
                for (Long userId : usersToLoad) {
                    TLRPC.User user = messagesController.getUser(userId);
                    if (user != null) {
                        fetchedUsers.add(user);
                    } else {
                        missingUserIds.add(userId);
                    }
                }
                if (!missingUserIds.isEmpty()) {
                    storage.getUsersInternal(missingUserIds, fetchedUsers);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        try {
            if (!chatsToLoad.isEmpty()) {
                ArrayList<Long> missingChatIds = new ArrayList<>();
                for (Long chatId : chatsToLoad) {
                    TLRPC.Chat chat = messagesController.getChat(chatId);
                    if (chat != null) {
                        fetchedChats.add(chat);
                    } else {
                        missingChatIds.add(chatId);
                    }
                }
                if (!missingChatIds.isEmpty()) {
                    storage.getChatsInternal(TextUtils.join(",", missingChatIds), fetchedChats);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }

        LongSparseArray<TLRPC.User> usersById = new LongSparseArray<>();
        LongSparseArray<TLRPC.Chat> chatsById = new LongSparseArray<>();
        for (TLRPC.User user : fetchedUsers) {
            usersById.put(user.id, user);
        }
        for (TLRPC.Chat chat : fetchedChats) {
            chatsById.put(chat.id, chat);
        }

        Comparator<MessageObject> messageComparator = AyuHistoryHook::doHook_compareMessages;

        final ArrayList<MessageObject> messageObjects = new ArrayList<>();
        for (int i = 0; i < messagesById.size(); i++) {
            messageObjects.add(createMessageObject(currentAccount, messagesById.get(messagesById.keyAt(i)), usersById, chatsById, messagesController));
        }

        SparseArray<MessageObject> indexById = new SparseArray<>(messageObjects.size());
        for (MessageObject messageObj : messageObjects) {
            indexById.put(messageObj.getId(), messageObj);
        }
        for (int idx = 0; idx < messageObjects.size(); idx++) {
            MessageObject messageObj = messageObjects.get(idx);
            if (messageObj.messageOwner.reply_to != null) {
                int replyId = messageObj.messageOwner.reply_to.reply_to_msg_id;
                MessageObject candidate = indexById.get(replyId);
                if (candidate != null) {
                    messageObj.messageOwner.replyMessage = candidate.messageOwner;
                    messageObj.replyMessageObject = candidate;
                }
            }
        }

        messageObjects.sort(messageComparator);

        AndroidUtilities.runOnUIThread(() -> {
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.didReceiveNewMessages, dialogId, messageObjects, false, 0);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.replyMessagesDidLoad, dialogId, messageObjects, null);
        });
    }

    public static Pair<Integer, Integer> getMinAndMaxIds(ArrayList<MessageObject> messages) {
        int minId = ConnectionsManager.DEFAULT_DATACENTER_ID;
        int maxId = Integer.MIN_VALUE;
        for (MessageObject messageObj : messages) {
            if (!messageObj.isSending()) {
                int messageId = messageObj.getId();
                if (messageId < minId) {
                    minId = messageId;
                }
                if (messageId > maxId) {
                    maxId = messageId;
                }
            }
        }
        return new Pair<>(minId, maxId);
    }

    private static int doHook_compareMessages(MessageObject a, MessageObject b) {
        int aId = a.getId();
        int bId = b.getId();
        int aDate = a.messageOwner.date;
        int bDate = b.messageOwner.date;
        if (aId > 0 && bId > 0) {
            return Integer.compare(bId, aId);
        } else if (aId >= 0 || bId >= 0) {
            return Integer.compare(bDate, aDate);
        } else {
            if (aDate != bDate) {
                return Integer.compare(bDate, aDate);
            } else {
                return Integer.compare(aId, bId);
            }
        }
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
        return tlMessage;
    }

    private static MessageObject createMessageObject(int currentAccount, TLRPC.TL_message message, LongSparseArray<TLRPC.User> usersById, LongSparseArray<TLRPC.Chat> chatsById, MessagesController messagesController) {
        MessageObject messageObj = new MessageObject(currentAccount, message, usersById, chatsById, false, true);
        messageObj.setIsRead();
        messageObj.setContentIsRead();
        return messageObj;
    }

    private static boolean hasContent(DeletedMessageFull messageFull) {
        return messageFull != null && messageFull.message != null && (!TextUtils.isEmpty(messageFull.message.text) || !TextUtils.isEmpty(messageFull.message.mediaPath) || messageFull.message.documentSerialized != null);
    }
}
