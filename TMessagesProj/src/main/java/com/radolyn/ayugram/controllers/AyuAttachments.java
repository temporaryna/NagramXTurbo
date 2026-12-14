/*
 * This is the source code of AyuGram for Android.
 *
 * We do not and cannot prevent the use of our code,
 * but be respectful and credit the original author.
 *
 * Copyright @Radolyn, 2023
 */

package com.radolyn.ayugram.controllers;

import android.text.TextUtils;

import com.radolyn.ayugram.utils.seq.AyuSequentialUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.secretmedia.EncryptedFileInputStream;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;

import xyz.nextalone.nagram.NaConfig;

public class AyuAttachments {

    private static final AyuAttachments[] INSTANCES = new AyuAttachments[16];


    private final int currentAccount;

    public static AyuAttachments getInstance(int currentAccount) {
        AyuAttachments instance = INSTANCES[currentAccount];
        if (instance != null) {
            return instance;
        }
        synchronized (AyuAttachments.class) {
            instance = INSTANCES[currentAccount];
            if (instance == null) {
                instance = new AyuAttachments(currentAccount);
                INSTANCES[currentAccount] = instance;
            }
        }
        return instance;
    }

    public AyuAttachments(int currentAccount) {
        this.currentAccount = currentAccount;
    }

    public String getExistingPath(TLRPC.Message message, boolean forceLoad) {
        if (message == null) {
            return "/";
        }
        return getExistingPath(new MessageObject(currentAccount, message, false, true), forceLoad);
    }

    public String getExistingPath(MessageObject messageObject) {
        return getExistingPath(messageObject, true);
    }

    public String getExistingPath(MessageObject messageObject, boolean forceLoad) {
        if (messageObject == null || messageObject.messageOwner == null) {
            return "/";
        }

        FileLoader fileLoader = FileLoader.getInstance(messageObject.currentAccount);
        long messageSize = MessageObject.getMessageSize(messageObject.messageOwner);
        String path = messageObject.messageOwner.attachPath;
        if (!TextUtils.isEmpty(path)) {
            File file = new File(path);
            if (!file.exists() || file.isDirectory() || (messageSize > 0 && file.length() != messageSize)) {
                path = null;
            }
        }

        if (TextUtils.isEmpty(path)) {
            String pathToMessage = fileLoader.getPathToMessage(messageObject.messageOwner).toString();
            File file = new File(pathToMessage);
            if (!file.exists() || file.isDirectory() || (messageSize > 0 && file.length() != messageSize)) {
                path = null;
            }
            if (!TextUtils.isEmpty(pathToMessage)) {
                File decrypted = tryEncrypted(file, new File(pathToMessage), !forceLoad);
                if (!"/".equals(decrypted.getAbsolutePath())) {
                    return decrypted.getAbsolutePath();
                }
            }
        }

        if (TextUtils.isEmpty(path) && messageObject.getDocument() != null) {
            path = fileLoader.getPathToAttach(messageObject.getDocument(), null, false).toString();
            File file = new File(path);
            if (!file.exists() || file.isDirectory() || (messageSize > 0 && file.length() != messageSize)) {
                path = null;
            }
        }

        if (TextUtils.isEmpty(path) && messageObject.getDocument() != null) {
            path = fileLoader.getPathToAttach(messageObject.getDocument(), null, true).toString();
            File file = new File(path);
            if (!file.exists() || file.isDirectory() || (messageSize > 0 && file.length() != messageSize)) {
                path = null;
            }
        }

        if (TextUtils.isEmpty(path) && messageObject.messageOwner.media != null && messageObject.messageOwner.media.photo != null) {
            path = fileLoader.getPathToAttach(messageObject.messageOwner.media.photo, null, false).toString();
            File file = new File(path);
            if (!file.exists() || file.isDirectory()) {
                path = null;
            }
        }

        if (TextUtils.isEmpty(path) && messageObject.messageOwner.media != null && messageObject.messageOwner.media.photo != null) {
            path = fileLoader.getPathToAttach(messageObject.messageOwner.media.photo, null, true).toString();
            File file = new File(path);
            if (!file.exists() || file.isDirectory()) {
                path = null;
            }
        }

        TLObject media = MessageObject.getMedia(messageObject.messageOwner);
        if (TextUtils.isEmpty(path) && media != null) {
            path = fileLoader.getPathToAttach(media, null, false).toString();
            File file = new File(path);
            if (!file.exists() || file.isDirectory()) {
                path = null;
            }
        }

        if (forceLoad && TextUtils.isEmpty(path)) {
            if (Thread.currentThread() == ApplicationLoader.applicationHandler.getLooper().getThread()) {
                return "/";
            }
            if (messageSize > 0) {
                long limit = ApplicationLoader.isConnectedToWiFi()
                        ? NaConfig.INSTANCE.getSaveMediaOnWiFiLimit().Long()
                        : NaConfig.INSTANCE.getSaveMediaOnCellularDataLimit().Long();
                if (messageSize > limit) {
                    return "/";
                }
            }
            ArrayList<MessageObject> messages = new ArrayList<>(1);
            messages.add(messageObject);
            AyuSequentialUtils.loadDocumentsSync(messageObject.currentAccount, messages);
            return getExistingPath(messageObject, false);
        }

        if (TextUtils.isEmpty(path) || new File(path).isDirectory()) {
            path = fileLoader.getPathToMessage(messageObject.messageOwner).toString();
        }
        if ((TextUtils.isEmpty(path) || new File(path).isDirectory()) && messageObject.getDocument() != null) {
            path = fileLoader.getPathToAttach(messageObject.getDocument(), null, false).toString();
        }
        if ((TextUtils.isEmpty(path) || new File(path).isDirectory()) && messageObject.getDocument() != null) {
            path = fileLoader.getPathToAttach(messageObject.getDocument(), null, true).toString();
        }
        if ((TextUtils.isEmpty(path) || new File(path).isDirectory()) && media != null) {
            path = fileLoader.getPathToAttach(media, null, false).toString();
        }
        return (TextUtils.isEmpty(path) || new File(path).isDirectory()) ? "/" : path;
    }

    public String resolvePath(MessageObject messageObject) {
        return getExistingPath(messageObject, false);
    }

    private File tryEncrypted(File source, File target, boolean sizeGuard) {
        File encryptedFile = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), source.getName() + ".enc");
        if (!encryptedFile.exists() || (sizeGuard && encryptedFile.length() > 8 * 1024 * 1024L)) {
            return new File("/");
        }
        File keyFile = new File(FileLoader.getInternalCacheDir(), encryptedFile.getName() + ".key");
        if (!keyFile.exists()) {
            return new File("/");
        }
        try (EncryptedFileInputStream inputStream = new EncryptedFileInputStream(encryptedFile, keyFile);
             FileOutputStream outputStream = new FileOutputStream(target)) {
            byte[] buffer = new byte[1024];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, read);
            }
            return target;
        } catch (Exception ignored) {
            return new File("/");
        }
    }
}
