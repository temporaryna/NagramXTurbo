package xyz.nextalone.nagram.helper

import android.graphics.drawable.Drawable
import org.telegram.messenger.ChatObject
import org.telegram.messenger.ImageLocation
import org.telegram.messenger.MessagesController
import org.telegram.tgnet.TLRPC
import org.telegram.ui.Components.AvatarDrawable
import org.telegram.ui.Components.VectorAvatarThumbDrawable
import xyz.nextalone.nagram.NaConfig

object AvatarCornerHelper {

    const val DEFAULT_PERCENT = 100

    @JvmStatic
    fun getPercent(): Int = NaConfig.avatarCorners.Int().coerceIn(0, DEFAULT_PERCENT)

    @JvmStatic
    fun hasCustomRadius(): Boolean = getPercent() != DEFAULT_PERCENT

    @JvmStatic
    fun getRadius(size: Float): Float = size / 2f * getPercent() / 100f

    @JvmStatic
    fun isAvatar(
        currentAccount: Int,
        parentObject: Any?,
        thumb: Drawable?,
        mediaLocation: ImageLocation?,
        imageLocation: ImageLocation?,
        thumbLocation: ImageLocation?
    ): Boolean {
        val peer = mediaLocation?.photoPeer ?: imageLocation?.photoPeer ?: thumbLocation?.photoPeer
        if (peer == null && thumb !is AvatarDrawable && thumb !is VectorAvatarThumbDrawable) {
            return false
        }
        val chat = parentObject as? TLRPC.Chat
            ?: peer?.channel_id?.takeIf { it != 0L }?.let {
                MessagesController.getInstance(currentAccount).getChat(it)
            }
        return !shouldKeepOwnShape(chat)
    }

    @JvmStatic
    fun shouldKeepOwnShape(currentAccount: Int, dialogId: Long): Boolean =
        dialogId < 0 && shouldKeepOwnShape(MessagesController.getInstance(currentAccount).getChat(-dialogId))

    private fun shouldKeepOwnShape(chat: TLRPC.Chat?): Boolean =
        !NaConfig.singleCornerRadius.Bool() && chat != null &&
            (ChatObject.isForum(chat) || ChatObject.isMonoForum(chat) || ChatObject.isCommunity(chat))
}
