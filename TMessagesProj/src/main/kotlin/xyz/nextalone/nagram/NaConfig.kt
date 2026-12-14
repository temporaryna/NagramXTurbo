package xyz.nextalone.nagram

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.core.content.edit
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.BuildVars
import org.telegram.messenger.FileLog
import org.telegram.messenger.SharedConfig
import tw.nekomimi.nekogram.NekoConfig
import tw.nekomimi.nekogram.config.ConfigItem
import tw.nekomimi.nekogram.config.ConfigItemKeyLinked
import tw.nekomimi.nekogram.llm.utils.UrlNormalizer
import java.io.ByteArrayInputStream
import java.io.ObjectInputStream


object NaConfig {
    const val MEDIA_AUTO_ROTATE_OFF = 0
    const val MEDIA_AUTO_ROTATE_FILL = 1
    const val MEDIA_AUTO_ROTATE_GYRO = 2
    const val MEDIA_AUTO_ROTATE_MODE_COUNT = 3
    const val CALL_VIDEO_FIT_FILL = 0
    const val CALL_VIDEO_FIT_FULL_FRAME = 1
    const val CALL_VIDEO_FIT_MODE_COUNT = 2
    const val FORWARD_PROTECTED_ASK = 0
    const val FORWARD_PROTECTED_ALWAYS = 1
    const val FORWARD_PROTECTED_NEVER = 2
    const val ONLINE_STATUS_MODE_OFF = 0
    const val ONLINE_STATUS_MODE_ONLINE = 1
    const val ONLINE_STATUS_MODE_ONLINE_AND_RECENT = 2

    @Volatile
    private var initialized = false

    @JvmStatic
    fun getPreferences(): SharedPreferences {
        return NekoConfig.getPreferences()
    }

    @JvmStatic
    fun init() {
        if (initialized) return
        synchronized(sync) {
            if (initialized) return
            if (ApplicationLoader.applicationContext == null) return

            loadConfig(false)
            updatePreferredTranslateTargetLangList()
            fixConfig()
            if (!BuildVars.LOGS_ENABLED) {
                showRPCError.setConfigBool(false)
            }
            initialized = true
        }
    }

    val sync = Any()
    private var configLoaded = false
    private val configs = ArrayList<ConfigItem>()

    // Configs
    val showTextBold =
        addConfig(
            "TextBold",
            ConfigItem.configTypeBool,
            true
        )
    val showTextItalic =
        addConfig(
            "TextItalic",
            ConfigItem.configTypeBool,
            true
        )
    val showTextMono =
        addConfig(
            "TextMonospace",
            ConfigItem.configTypeBool,
            true
        )
    val showTextStrikethrough =
        addConfig(
            "TextStrikethrough",
            ConfigItem.configTypeBool,
            true
        )
    val showTextUnderline =
        addConfig(
            "TextUnderline",
            ConfigItem.configTypeBool,
            true
        )
    val showTextQuote =
        addConfig(
            "TextQuote",
            ConfigItem.configTypeBool,
            true
        )
    val showTextSpoiler =
        addConfig(
            "TextSpoiler",
            ConfigItem.configTypeBool,
            true
        )
    val showTextCreateLink =
        addConfig(
            "TextLink",
            ConfigItem.configTypeBool,
            true
        )
    val showTextCreateMention =
        addConfig(
            "TextCreateMention",
            ConfigItem.configTypeBool,
            true
        )
    val showTextCreateDate =
        addConfig(
            "TextCreateDate",
            ConfigItem.configTypeBool,
            true
        )
    val showTextRegular =
        addConfig(
            "TextRegular",
            ConfigItem.configTypeBool,
            true
        )
    val showTextTranslate =
        addConfig(
            "TextTranslate",
            ConfigItem.configTypeBool,
            true
        )
    val textStyleOrder =
        addConfig(
            "TextStyleOrder",
            ConfigItem.configTypeString,
            "translate,bold,italic,mono,code,strike,underline,quote,spoiler,link,mention,date,regular"
        )
    val combineMessage =
        addConfig(
            "CombineMessage",
            ConfigItem.configTypeInt,
            0
        )
    val noiseSuppressAndVoiceEnhance =
        addConfig(
            "NoiseSuppressAndVoiceEnhance",
            ConfigItem.configTypeBool,
            false
        )
    val showFastForward =
        addConfig(
            "FastForward",
            ConfigItem.configTypeBool,
            true
        )
    val showNoQuoteForward =
        addConfig(
            "NoQuoteForward",
            ConfigItem.configTypeBool,
            false
        )
    val showRepeatAsCopy =
        addConfig(
            "RepeatAsCopy",
            ConfigItem.configTypeBool,
            false
        )
    val doubleTapAction =
        addConfig(
            "DoubleTapAction",
            ConfigItem.configTypeInt,
            3
        )
    val doubleTapActionOut =
        addConfig(
            "DoubleTapActionOut",
            ConfigItem.configTypeInt,
            8
        )
    val showCopyPhoto =
        addConfig(
            "CopyPhoto",
            ConfigItem.configTypeBool,
            false
        )
    val showReactions =
        addConfig(
            "Reactions",
            ConfigItem.configTypeBool,
            true
        )
    val customTitle =
        addConfig(
            "CustomTitle",
            ConfigItem.configTypeString,
            "Nagram X Turbo"
        )
    val dateOfForwardedMsg =
        addConfig(
            "DateOfForwardedMsg",
            ConfigItem.configTypeBool,
            false
        )
    val showMessageID =
        addConfig(
            "ShowMessageID",
            ConfigItem.configTypeBool,
            false
        )
    val showRPCError =
        addConfig(
            "ShowRPCError",
            ConfigItem.configTypeBool,
            false
        )
    val zalgoFilter =
        addConfig(
            "ZalgoFilter",
            ConfigItem.configTypeBool,
            false
        )
    val alwaysShowDownloadIcon =
        addConfig(
            "AlwaysShowDownloadIcon",
            ConfigItem.configTypeBool,
            false
        )
    val customEditedMessage =
        addConfig(
            "CustomEditedMessage",
            ConfigItem.configTypeString,
            ""
        )
    val disableProxyWhenVpnEnabled =
        addConfig(
            "DisableProxyWhenVpnEnabled",
            ConfigItem.configTypeBool,
            false
        )
    val notificationIcon =
        addConfig(
            "NotificationIcon",
            ConfigItem.configTypeInt,
            1
        )
    val launcherIcon =
        addConfig(
            "LauncherIcon",
            ConfigItem.configTypeString,
            ""
        )
    val easterEggUnlocked =
        addConfig(
            "EasterEggUnlocked",
            ConfigItem.configTypeBool,
            false
        )
    val modernClassicIcons =
        addConfig(
            "ModernClassicIcons",
            ConfigItem.configTypeBool,
            false
        )
    val notificationIconAsAppIcon =
        addConfig(
            "NotificationIconAsAppIcon",
            ConfigItem.configTypeBool,
            true
        )
    private val notificationIconMigrated =
        addConfig(
            "NotificationIconMigrated",
            ConfigItem.configTypeBool,
            false
        )
    val showSetReminder =
        addConfig(
            "SetReminder",
            ConfigItem.configTypeBool,
            false
        )
    val showOnlineStatus =
        addConfig(
            "ShowOnlineStatus",
            ConfigItem.configTypeBool,
            false
        )
    val showRecentOnlineStatus =
        addConfig(
            "ShowRecentOnlineStatus",
            ConfigItem.configTypeBool,
            false
        )
    val onlineStatusMode =
        addConfig(
            "OnlineStatusMode",
            ConfigItem.configTypeInt,
            ONLINE_STATUS_MODE_OFF
        )
    val showFullAbout =
        addConfig(
            "ShowFullAbout",
            ConfigItem.configTypeBool,
            true
        )
    val typeMessageHintUseGroupName =
        addConfig(
            "TypeMessageHintUseGroupName",
            ConfigItem.configTypeBool,
            false
        )
    val showSendAsUnderMessageHint =
        addConfig(
            "ShowSendAsUnderMessageHint",
            ConfigItem.configTypeBool,
            false
        )
    val hideBotButtonInInputField =
        addConfig(
            "HideBotButtonInInputField",
            ConfigItem.configTypeBool,
            false
        )
    val hideAiButtonInInputField =
        addConfig(
            "HideAiButtonInInputField",
            ConfigItem.configTypeBool,
            false
        )
    val hideCallEncryptionEmoji =
        addConfig(
            "HideCallEncryptionEmoji",
            ConfigItem.configTypeBool,
            false
        )
    val callVideoFitMode =
        addConfig(
            "CallVideoFitMode",
            ConfigItem.configTypeInt,
            CALL_VIDEO_FIT_FULL_FRAME
        )
    val autoMuteOnJoin =
        addConfig(
            "AutoMuteOnJoin",
            ConfigItem.configTypeBool,
            false
        )
    val chatDecoration =
        addConfig(
            "ChatDecoration",
            ConfigItem.configTypeInt,
            0
        )
    val doNotUnarchiveBySwipe =
        addConfig(
            "DoNotUnarchiveBySwipe",
            ConfigItem.configTypeBool,
            false
        )
    val defaultDeleteMenu =
        addConfig(
            "DefaultDeleteMenu",
            ConfigItem.configTypeInt,
            0
        )
    val defaultDeleteMenuBanUsers =
        addConfig(
            "DeleteBanUsers",
            defaultDeleteMenu,
            3,
            false
        )
    val defaultDeleteMenReportSpam =
        addConfig(
            "DeleteReportSpam",
            defaultDeleteMenu,
            2,
            false
        )
    val defaultDeleteMenuDeleteAll =
        addConfig(
            "DeleteAll",
            defaultDeleteMenu,
            1,
            false
        )
    val defaultDeleteMenuDoActionsInCommonGroups =
        addConfig(
            "DoActionsInCommonGroups",
            defaultDeleteMenu,
            0,
            false
        )
    val disableStories =
        addConfig(
            "DisableStories",
            ConfigItem.configTypeBool,
            false
        )
    val useLocalQuoteColorData =
        addConfig(
            "useLocalQuoteColorData",
            ConfigItem.configTypeString,
            ""
        )
    val useLocalEmojiStatusData =
        addConfig(
            "useLocalEmojiStatusData",
            ConfigItem.configTypeString,
            ""
        )
    val disableMarkdown =
        addConfig(
            "DisableMarkdown",
            ConfigItem.configTypeBool,
            false
        )
    val showSmallGIF =
        addConfig(
            "ShowSmallGIF",
            ConfigItem.configTypeBool,
            false
        )
    val disableClickCommandToSend =
        addConfig(
            "DisableClickCommandToSend",
            ConfigItem.configTypeBool,
            false
        )
    val disableDialogsFloatingButton =
        addConfig(
            "DisableDialogsFloatingButton",
            ConfigItem.configTypeBool,
            false
        )
    val centerActionBarTitle =
        addConfig(
            "CenterActionBarTitle",
            ConfigItem.configTypeBool,
            false
        )
    val showQuickReplyInBotCommands =
        addConfig(
            "ShowQuickReplyInBotCommands",
            ConfigItem.configTypeBool,
            false
        )
    val pushServiceType =
        addConfig(
            "PushServiceType",
            ConfigItem.configTypeInt,
            1
        )
    val pushServiceTypeInAppDialog =
        addConfig(
            "PushServiceTypeInAppDialog",
            ConfigItem.configTypeBool,
            false
        )
    val pushServiceTypeUnifiedGateway =
        addConfig(
            "PushServiceTypeUnifiedGateway",
            ConfigItem.configTypeString,
            ""
        )
    val pushServiceTypeUnifiedSimple =
        addConfig(
            "PushServiceTypeUnifiedSimple",
            ConfigItem.configTypeString,
            ""
        )
    val pushServiceTypeUnifiedWebPushPrivateKey =
        addConfig(
            "PushServiceTypeUnifiedWebPushPrivateKey",
            ConfigItem.configTypeString,
            ""
        )
    val pushServiceTypeUnifiedWebPushPublicKey =
        addConfig(
            "PushServiceTypeUnifiedWebPushPublicKey",
            ConfigItem.configTypeString,
            ""
        )
    val pushServiceTypeUnifiedWebPushAuthSecret =
        addConfig(
            "PushServiceTypeUnifiedWebPushAuthSecret",
            ConfigItem.configTypeString,
            ""
        )
    val sendMp4DocumentAsVideo =
        addConfig(
            "SendMp4DocumentAsVideo",
            ConfigItem.configTypeBool,
            true
        )
    val disableChannelMuteButton =
        addConfig(
            "DisableChannelMuteButton",
            ConfigItem.configTypeBool,
            false
        )
    val disablePreviewVideoSoundShortcut =
        addConfig(
            "DisablePreviewVideoSoundShortcut",
            ConfigItem.configTypeBool,
            true
        )
    val regexFiltersEnabled =
        addConfig(
            "RegexFilters",
            ConfigItem.configTypeBool,
            false
        )
    val regexFiltersData =
        addConfig(
            "RegexFiltersData",
            ConfigItem.configTypeString,
            "[]"
        )
    val regexFiltersEnableInChats =
        addConfig(
            "RegexFiltersEnableInChats",
            ConfigItem.configTypeBool,
            false
        )
    val regexChatFiltersData =
        addConfig(
            "RegexChatFiltersData",
            ConfigItem.configTypeString,
            "[]"
        )
    val regexFiltersExcludedDialogs =
        addConfig(
            "RegexFiltersExcludedDialogs",
            ConfigItem.configTypeString,
            "[]"
        )
    val blockedChannelsData =
        addConfig(
            "BlockedChannelsData",
            ConfigItem.configTypeString,
            "[]"
        )
    val customFilteredUsersData =
        addConfig(
            "CustomFilteredUsersData",
            ConfigItem.configTypeString,
            "[]"
        )
    val showTimeHint =
        addConfig(
            "ShowTimeHint",
            ConfigItem.configTypeBool,
            false
        )
    val searchHashtagDefaultPageChannel =
        addConfig(
            "SearchHashtagDefaultPageChannel",
            ConfigItem.configTypeInt,
            0
        )
    val searchHashtagDefaultPageChat =
        addConfig(
            "SearchHashtagDefaultPageChat",
            ConfigItem.configTypeInt,
            0
        )
    val enablePanguOnSending =
        addConfig(
            "EnablePanguOnSending",
            ConfigItem.configTypeBool,
            false
        )
    val defaultHlsVideoQuality =
        addConfig(
            "DefaultHlsVideoQuality",
            ConfigItem.configTypeInt,
            0
        )
    val disableBotOpenButton =
        addConfig(
            "DisableBotOpenButton",
            ConfigItem.configTypeBool,
            false
        )
    val customTitleUserName =
        addConfig(
            "CustomTitleUserName",
            ConfigItem.configTypeBool,
            false
        )
    val enhancedVideoBitrate =
        addConfig(
            "EnhancedVideoBitrate",
            ConfigItem.configTypeBool,
            false
        )
    val ActionBarButtonReply =
        addConfig(
            "Reply",
            ConfigItem.configTypeBool,
            false
        )
    val ActionBarButtonEdit =
        addConfig(
            "Edit",
            ConfigItem.configTypeBool,
            true
        )
    val ActionBarButtonSelectBetween =
        addConfig(
            "SelectBetween",
            ConfigItem.configTypeBool,
            true
        )
    val ActionBarButtonCopy =
        addConfig(
            "Copy",
            ConfigItem.configTypeBool,
            true
        )
    val ActionBarButtonForward =
        addConfig(
            "Forward",
            ConfigItem.configTypeBool,
            true
        )
    val playerDecoder =
        addConfig(
            "VideoPlayerDecoder",
            ConfigItem.configTypeInt,
            1
        )

    // NagramX
    val enableSaveDeletedMessages =
        addConfig(
            "EnableSaveDeletedMessages",
            ConfigItem.configTypeBool,
            false
        )
    val enableSaveEditsHistory =
        addConfig(
            "EnableSaveEditsHistory",
            ConfigItem.configTypeBool,
            false
        )
    // Save deleted messages — category filter (source of truth; media requires deleted messages).
    val saveDeletedInPrivateChats =
        addConfig(
            "SaveDeletedInPrivateChats",
            ConfigItem.configTypeBool,
            true
        )
    val saveDeletedInPublicChannels =
        addConfig(
            "SaveDeletedInPublicChannels",
            ConfigItem.configTypeBool,
            true
        )
    val saveDeletedInPrivateChannels =
        addConfig(
            "SaveDeletedInPrivateChannels",
            ConfigItem.configTypeBool,
            true
        )
    val saveDeletedInPublicGroups =
        addConfig(
            "SaveDeletedInPublicGroups",
            ConfigItem.configTypeBool,
            true
        )
    val saveDeletedInPrivateGroups =
        addConfig(
            "SaveDeletedInPrivateGroups",
            ConfigItem.configTypeBool,
            true
        )
    val saveLocalLastSeen =
        addConfig(
            "SaveLocalLastSeen",
            ConfigItem.configTypeBool,
            false
        )
    val messageSavingSaveMedia =
        addConfig(
            "MessageSavingSaveMedia",
            ConfigItem.configTypeBool,
            true
        )
    val saveMediaInPrivateChats =
        addConfig(
            "SaveMediaInPrivateChats",
            ConfigItem.configTypeBool,
            true
        )
    val saveMediaInPublicChannels =
        addConfig(
            "SaveMediaInPublicChannels",
            ConfigItem.configTypeBool,
            true
        )
    val saveMediaInPrivateChannels =
        addConfig(
            "SaveMediaInPrivateChannels",
            ConfigItem.configTypeBool,
            true
        )
    val saveMediaInPublicGroups =
        addConfig(
            "SaveMediaInPublicGroups",
            ConfigItem.configTypeBool,
            true
        )
    val saveMediaInPrivateGroups =
        addConfig(
            "SaveMediaInPrivateGroups",
            ConfigItem.configTypeBool,
            true
        )
    val saveDeletedMessageForBot =
        addConfig(
            "SaveDeletedMessageForBot", // save in bot chats
            ConfigItem.configTypeBool,
            false
        )
    val saveDeletedMessageForBotUser =
        addConfig(
            "SaveDeletedMessageForBotUser", // all messages from bot
            ConfigItem.configTypeBool,
            false
        )
    val customDeletedMark =
        addConfig(
            "CustomDeletedMark",
            ConfigItem.configTypeString,
            ""
        )
    val saveMediaOnWiFiLimit =
        addConfig(
            "SaveMediaOnWiFiLimit",
            ConfigItem.configTypeLong,
            64L * 1024L * 1024L
        )
    val saveMediaOnCellularDataLimit =
        addConfig(
            "SaveMediaOnCellularDataLimit",
            ConfigItem.configTypeLong,
            16L * 1024L * 1024L
        )
    val attachmentFolderSizeLimitPreset =
        addConfig(
            "AttachmentFolderSizeLimitPreset",
            ConfigItem.configTypeInt,
            3
        )
    val enableSaveDeletedMediaEagerDownload =
        addConfig(
            "EnableSaveDeletedMediaEagerDownload",
            ConfigItem.configTypeBool,
            false
        )
    val hidePremiumSection =
        addConfig(
            "HidePremiumSection",
            ConfigItem.configTypeBool,
            false
        )
    val hideHelpSection =
        addConfig(
            "HideHelpSection",
            ConfigItem.configTypeBool,
            true
        )
    val llmApiUrl =
        addConfig(
            "LlmApiUrl",
            ConfigItem.configTypeString,
            ""
        )
    val llmApiKey =
        addConfig(
            "LlmApiKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmModelName =
        addConfig(
            "LlmModelName",
            ConfigItem.configTypeString,
            ""
        )
    val llmSystemPrompt =
        addConfig(
            "LlmSystemPrompt",
            ConfigItem.configTypeString,
            ""
        )
    val llmUserPrompt =
        addConfig(
            "LlmUserPrompt",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderPreset =
        addConfig(
            "LlmProviderPreset",
            ConfigItem.configTypeInt,
            0
        )
    val llmProviderOpenAIKey =
        addConfig(
            "LlmProviderOpenAIKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderOpenAIModel =
        addConfig(
            "LlmProviderOpenAIModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderGeminiKey =
        addConfig(
            "LlmProviderGeminiKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderGeminiModel =
        addConfig(
            "LlmProviderGeminiModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderXAIKey =
        addConfig(
            "LlmProviderXAIKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderXAIModel =
        addConfig(
            "LlmProviderXAIModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderGroqKey =
        addConfig(
            "LlmProviderGroqKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderGroqModel =
        addConfig(
            "LlmProviderGroqModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderDeepSeekKey =
        addConfig(
            "LlmProviderDeepSeekKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderDeepSeekModel =
        addConfig(
            "LlmProviderDeepSeekModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderCerebrasKey =
        addConfig(
            "LlmProviderCerebrasKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderCerebrasModel =
        addConfig(
            "LlmProviderCerebrasModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderOllamaCloudKey =
        addConfig(
            "LlmProviderOllamaCloudKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderOllamaCloudModel =
        addConfig(
            "LlmProviderOllamaCloudModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderOpenRouterKey =
        addConfig(
            "LlmProviderOpenRouterKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderOpenRouterModel =
        addConfig(
            "LlmProviderOpenRouterModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderVercelAIGatewayKey =
        addConfig(
            "LlmProviderVercelAIGatewayKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderVercelAIGatewayModel =
        addConfig(
            "LlmProviderVercelAIGatewayModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderVertexKey =
        addConfig(
            "LlmProviderVertexKey",
            ConfigItem.configTypeString,
            ""
        )
    val llmProviderVertexModel =
        addConfig(
            "LlmProviderVertexModel",
            ConfigItem.configTypeString,
            ""
        )
    val llmTemperature =
        addConfig(
            "LlmTemperature",
            ConfigItem.configTypeFloat,
            0.7f
        )
    val llmUseContext =
        addConfig(
            "LlmUseContext",
            ConfigItem.configTypeBool,
            false
        )
    val llmContextSize =
        addConfig(
            "LlmContextSize",
            ConfigItem.configTypeInt,
            2
        )
    val llmUseContextInAutoTranslate =
        addConfig(
            "LlmUseContextInAutoTranslate",
            ConfigItem.configTypeBool,
            false
        )
    val translucentDeletedMessages =
        addConfig(
            "TranslucentDeletedMessages",
            ConfigItem.configTypeBool,
            true
        )
    val enableSeparateArticleTranslator =
        addConfig(
            "EnableSeparateArticleTranslator",
            ConfigItem.configTypeBool,
            false
        )
    val articleTranslationProvider =
        addConfig(
            "ArticleTranslationProvider",
            ConfigItem.configTypeInt,
            1
        )
    val disableCrashlyticsCollection =
        addConfig(
            "DisableCrashlyticsCollection",
            ConfigItem.configTypeBool,
            false
        )
    val showStickersRowToplevel =
        addConfig(
            "ShowStickersRowToplevel",
            ConfigItem.configTypeBool,
            true
        )
    val hideShareButtonInChannel =
        addConfig(
            "HideShareButtonInChannel",
            ConfigItem.configTypeBool,
            false
        )
    val preferredTranslateTargetLang =
        addConfig(
            "PreferredTranslateTargetLang",
            ConfigItem.configTypeString,
            ""
        )
    val telegramUIAutoTranslate =
        addConfig(
            "TelegramUIAutoTranslate",
            ConfigItem.configTypeBool,
            true
        )
    val translatorMode =
        addConfig(
            "TranslatorMode",
            ConfigItem.configTypeInt,
            0 // 0: off; 1: manual only; 2: all
        )
    val translatorModeWithOriginalMigrated =
        addConfig(
            "TranslatorModeWithOriginalMigrated",
            ConfigItem.configTypeBool,
            false
        )
    val centerActionBarTitleType =
        addConfig(
            "CenterActionBarTitleType",
            ConfigItem.configTypeInt,
            1 // 0: off; 1: always on; 2: settings only; 3: chats only
        )
    val hideArchive =
        addConfig(
            "HideArchive",
            ConfigItem.configTypeBool,
            false
        )
    val confirmAllLinks =
        addConfig(
            "ConfirmAllLinks",
            ConfigItem.configTypeBool,
            false
        )
    val useDeletedIcon =
        addConfig(
            "UseDeletedIcon",
            ConfigItem.configTypeBool,
            true
        )
    val useEditedIcon =
        addConfig(
            "UseEditedIcon",
            ConfigItem.configTypeBool,
            true
        )
    val saveToChatSubfolder =
        addConfig(
            "SaveToChatSubfolder",
            ConfigItem.configTypeBool,
            false
        )
    val silentMessageByDefault =
        addConfig(
            "SilentMessageByDefault",
            ConfigItem.configTypeBool,
            false
        )
    val folderNameAsTitle =
        addConfig(
            "FolderNameAsTitle",
            ConfigItem.configTypeBool,
            false
        )
    val translatorKeepMarkdown =
        addConfig(
            "TranslatorKeepMarkdown",
            ConfigItem.configTypeBool,
            true
        )
    val googleTranslateExp =
        addConfig(
            "GoogleTranslateExp",
            ConfigItem.configTypeBool,
            true
        )
    val springAnimationCrossfade =
        addConfig(
            "SpringAnimationCrossfade",
            ConfigItem.configTypeBool,
            true
        )
    val forwardHideSenderName =
        addConfig(
            "ForwardHideSenderName",
            ConfigItem.configTypeBool,
            false
        )
    val forwardHideCaption =
        addConfig(
            "ForwardHideCaption",
            ConfigItem.configTypeBool,
            false
        )
    val forwardNotify =
        addConfig(
            "ForwardNotify",
            ConfigItem.configTypeBool,
            true
        )
    val shareForwardLastFolder =
        addConfig(
            "ShareForwardLastFolder",
            ConfigItem.configTypeInt,
            0
        )
    val dontAutoPlayNextVoice =
        addConfig(
            "DontAutoPlayNextVoice",
            ConfigItem.configTypeBool,
            false
        )
    val messageColoredBackground =
        addConfig(
            "MessageColoredBackground",
            ConfigItem.configTypeBool,
            true
        )
    val chatMenuItemBoostGroup =
        addConfig(
            "ChatMenuItemBoostGroup",
            ConfigItem.configTypeBool,
            true
        )
    val chatMenuItemLinkedChat =
        addConfig(
            "ChatMenuItemLinkedChat",
            ConfigItem.configTypeBool,
            true
        )
    val chatMenuItemToBeginning =
        addConfig(
            "ChatMenuItemToBeginning",
            ConfigItem.configTypeBool,
            true
        )
    val chatMenuItemGoToMessage =
        addConfig(
            "ChatMenuItemGoToMessage",
            ConfigItem.configTypeBool,
            true
        )
    val chatMenuItemHideTitle =
        addConfig(
            "ChatMenuItemHideTitle",
            ConfigItem.configTypeBool,
            true
        )
    val chatMenuItemViewDeleted =
        addConfig(
            "ChatMenuItemViewDeleted",
            ConfigItem.configTypeBool,
            true
        )
    val chatMenuItemClearDeleted =
        addConfig(
            "ChatMenuItemClearDeleted",
            ConfigItem.configTypeBool,
            true
        )
    val chatMenuItemDeleteOwnMessages =
        addConfig(
            "ChatMenuItemDeleteOwnMessages",
            ConfigItem.configTypeBool,
            true
        )
    val mediaViewerMenuItemForward =
        addConfig(
            "MediaViewerMenuItemForward",
            ConfigItem.configTypeBool,
            true
        )
    val mediaViewerMenuItemFastForward =
        addConfig(
            "MediaViewerMenuItemFastForward",
            ConfigItem.configTypeBool,
            true
        )
    val mediaViewerMenuItemNoQuoteForward =
        addConfig(
            "MediaViewerMenuItemNoQuoteForward",
            ConfigItem.configTypeBool,
            true
        )
    val mediaViewerMenuItemCopyFrame =
        addConfig(
            "MediaViewerMenuItemCopyFrame",
            ConfigItem.configTypeBool,
            true
        )
    val mediaViewerMenuItemCopyPhoto =
        addConfig(
            "MediaViewerMenuItemCopyPhoto",
            ConfigItem.configTypeBool,
            true
        )
    val mediaViewerMenuItemSetProfilePhoto =
        addConfig(
            "MediaViewerMenuItemSetProfilePhoto",
            ConfigItem.configTypeBool,
            true
        )
    val mediaViewerMenuItemScanQRCode =
        addConfig(
            "MediaViewerMenuItemScanQRCode",
            ConfigItem.configTypeBool,
            true
        )
    val mediaAutoRotateMode =
        addConfig(
            "MediaAutoRotateMode",
            ConfigItem.configTypeInt,
            MEDIA_AUTO_ROTATE_OFF
        )
    val showMediaRotateButton =
        addConfig(
            "ShowMediaRotateButton",
            ConfigItem.configTypeBool,
            true
        )
    val scrollToCurrentPhoto =
        addConfig(
            "ScrollToCurrentPhoto",
            ConfigItem.configTypeBool,
            false
        )
    val swipeAllMedia =
        addConfig(
            "SwipeAllMedia",
            ConfigItem.configTypeBool,
            false
        )
    val seamlessVideoHandoff =
        addConfig(
            "SeamlessVideoHandoff",
            ConfigItem.configTypeBool,
            false
        )
    val hideReactions =
        addConfig(
            "HideReactions",
            ConfigItem.configTypeBool,
            false
        )
    val performanceClass =
        addConfig(
            "PerformanceClass",
            ConfigItem.configTypeInt,
            0
        )
    val transcribeProvider =
        addConfig(
            "TranscribeProvider",
            ConfigItem.configTypeInt,
            0
        )
    val transcribeProviderCfAccountID =
        addConfig(
            "TranscribeProviderCfAccountID",
            ConfigItem.configTypeString,
            ""
        )
    val transcribeProviderCfApiToken =
        addConfig(
            "TranscribeProviderCfApiToken",
            ConfigItem.configTypeString,
            ""
        )
    val transcribeProviderGeminiApiKey =
        addConfig(
            "TranscribeProviderGeminiApiKey",
            ConfigItem.configTypeString,
            ""
        )
    val transcribeProviderOpenAiApiBase =
        addConfig(
            "TranscribeProviderOpenAiApiBase",
            ConfigItem.configTypeString,
            ""
        )
    val transcribeProviderOpenAiModel =
        addConfig(
            "TranscribeProviderOpenAiModel",
            ConfigItem.configTypeString,
            ""
        )
    val transcribeProviderOpenAiApiKey =
        addConfig(
            "TranscribeProviderOpenAiApiKey",
            ConfigItem.configTypeString,
            ""
        )
    val transcribeProviderOpenAiPrompt =
        addConfig(
            "TranscribeProviderOpenAiPrompt",
            ConfigItem.configTypeString,
            ""
        )
    val showReplyInPrivate =
        addConfig(
            "ReplyInPrivate",
            ConfigItem.configTypeBool,
            false
        )
    val transcribeProviderGeminiPrompt =
        addConfig(
            "TranscribeProviderGeminiPrompt",
            ConfigItem.configTypeString,
            ""
        )
    val hideDividers =
        addConfig(
            "HideDividers",
            ConfigItem.configTypeBool,
            false
        )
    val iconReplacements =
        addConfig(
            "IconReplacements",
            ConfigItem.configTypeInt,
            0
        )
    val showCopyAsSticker =
        addConfig(
            "CopyPhotoAsSticker",
            ConfigItem.configTypeBool,
            false
        )
    val showAddToStickers =
        addConfig(
            "AddToStickers",
            ConfigItem.configTypeBool,
            false
        )
    val showAddToFavorites =
        addConfig(
            "AddToFavorites",
            ConfigItem.configTypeBool,
            true
        )
    val showTranslateMessageLLM =
        addConfig(
            "TranslateMessageLLM",
            ConfigItem.configTypeBool,
            false
        )
    val shortcutsAdministrators =
        addConfig(
            "ChannelAdministrators",
            ConfigItem.configTypeBool,
            false
        )
    val shortcutsRecentActions =
        addConfig(
            "EventLog",
            ConfigItem.configTypeBool,
            true
        )
    val shortcutsStatistics =
        addConfig(
            "Statistics",
            ConfigItem.configTypeBool,
            false
        )
    val shortcutsPermissions =
        addConfig(
            "ChannelPermissions",
            ConfigItem.configTypeBool,
            false
        )
    val shortcutsMembers =
        addConfig(
            "GroupMembers",
            ConfigItem.configTypeBool,
            false
        )
    val rightBottomButton =
        addConfig(
            "RightBottomButtonAction",
            ConfigItem.configTypeInt,
            0
        )
    val leftBottomButton =
        addConfig(
            "LeftBottomButtonAction",
            ConfigItem.configTypeInt,
            0
        )
    val showTextMonoCode =
        addConfig(
            "TextMonoCode",
            ConfigItem.configTypeBool,
            true
        )
    val showCopyLink =
        addConfig(
            "CopyLink",
            ConfigItem.configTypeBool,
            true
        )
    val preferCommonGroupsTab =
        addConfig(
            "PreferCommonGroupsTab",
            ConfigItem.configTypeBool,
            true
        )
    val groupedMessageMenu =
        addConfig(
            "GroupedMessageMenu",
            ConfigItem.configTypeBool,
            true
        )
    val autoUpdateChannel =
        addConfig(
            "AutoUpdateChannel",
            ConfigItem.configTypeInt,
            1 // 0: off; 1: release; 2: beta
        )
    val premiumItemEmojiStatus =
        addConfig(
            "PremiumItemEmojiStatus",
            ConfigItem.configTypeBool,
            true
        )
    val premiumItemEmojiInReplies =
        addConfig(
            "PremiumItemEmojiInReplies",
            ConfigItem.configTypeBool,
            true
        )
    val premiumItemCustomColorInReplies =
        addConfig(
            "PremiumItemCustomColorInReplies",
            ConfigItem.configTypeBool,
            true
        )
    val premiumItemCustomWallpaper =
        addConfig(
            "PremiumItemCustomWallpaper",
            ConfigItem.configTypeBool,
            true
        )
    val premiumItemVideoAvatar =
        addConfig(
            "PremiumItemVideoAvatar",
            ConfigItem.configTypeBool,
            true
        )
    val premiumItemStarInReactions =
        addConfig(
            "PremiumItemStarInReactions",
            ConfigItem.configTypeBool,
            true
        )
    val premiumItemStickerEffects =
        addConfig(
            "PremiumItemStickerEffects",
            ConfigItem.configTypeBool,
            true
        )
    val premiumItemBoosts =
        addConfig(
            "PremiumItemBoosts",
            ConfigItem.configTypeBool,
            true
        )
    val switchStyle =
        addConfig(
            "SwitchStyle",
            ConfigItem.configTypeInt,
            0 // 0: default; 1: Modern; 2: MD3
        )
    val sliderStyle =
        addConfig(
            "SliderStyle",
            ConfigItem.configTypeInt,
            0 // 0: default; 1: Modern; 2: MD3
        )
    val iosButtonPlacement =
        addConfig(
            "IosButtonPlacement",
            ConfigItem.configTypeBool,
            false
        )
    val iosInputAppearance =
        addConfig(
            "IosInputAppearance",
            ConfigItem.configTypeBool,
            false
        )
    val compactInputSize =
        addConfig(
            "CompactInputSize",
            ConfigItem.configTypeBool,
            false
        )
    val inputBarTextSizeSameAsChat =
        addConfig(
            "InputBarTextSizeSameAsChat",
            ConfigItem.configTypeBool,
            true
        )
    val inputBarTextSizeValue =
        addConfig(
            "InputBarTextSizeValue",
            ConfigItem.configTypeInt,
            0
        )
    val actionButtonStyle =
        addConfig(
            "ActionButtonStyle",
            ConfigItem.configTypeInt,
            0
        )
    val buttonOutlineEnabled =
        addConfig(
            "ButtonOutlineEnabled",
            ConfigItem.configTypeBool,
            true
        )
    val dateFormatInBubble =
        addConfig(
            "DateFormatInBubble",
            ConfigItem.configTypeInt,
            0
        )
    val forwardProtectedMode =
        addConfig(
            "ForwardProtectedMode",
            ConfigItem.configTypeInt,
            FORWARD_PROTECTED_ASK
        )
    val ignoreUnreadCount =
        addConfig(
            "IgnoreUnreadCount",
            ConfigItem.configTypeInt,
            getIgnoreMutedCountLegacy()
        )
    val markdownParser =
        addConfig(
            "MarkdownParser",
            ConfigItem.configTypeInt,
            NekoConfig.MARKDOWN_PARSER_NEKO
        )
    val defaultScheduledTime =
        addConfig(
            "DefaultScheduledTime",
            ConfigItem.configTypeInt,
            10
        )
    val keepTranslatorPreferences =
        addConfig(
            "KeepTranslatorPreferences",
            ConfigItem.configTypeBool,
            false
        )
    val usePinnedReactionsChats =
        addConfig(
            "UsePinnedReactionsChats",
            ConfigItem.configTypeBool,
            false
        )
    val pinnedReactionsChats =
        addConfig(
            "PinnedReactionsChats",
            ConfigItem.configTypeString,
            "[]"
        )
    val usePinnedReactionsChannels =
        addConfig(
            "UsePinnedReactionsChannels",
            ConfigItem.configTypeBool,
            false
        )
    val pinnedReactionsChannels =
        addConfig(
            "PinnedReactionsChannels",
            ConfigItem.configTypeString,
            "[]"
        )
    val hideStoriesFromHeader =
        addConfig(
            "HideStoriesFromHeader",
            ConfigItem.configTypeBool,
            true
        )
    val hidePinnedMessagesBar =
        addConfig(
            "HidePinnedMessagesBar",
            ConfigItem.configTypeBool,
            false
        )
    val folderTabsOutline =
        addConfig(
            "FolderTabsOutline",
            ConfigItem.configTypeBool,
            false
        )
    val folderTabsCounter =
        addConfig(
            "FolderTabsCounter",
            ConfigItem.configTypeBool,
            true
        )
    val disableFolderSwipeSwitching =
        addConfig(
            "DisableFolderSwipeSwitching",
            ConfigItem.configTypeBool,
            false
        )
    val disableAvatarBlur =
        addConfig(
            "DisableAvatarBlur",
            ConfigItem.configTypeBool,
            false
        )
    val avatarCorners =
        addConfig(
            "AvatarCorners",
            ConfigItem.configTypeInt,
            100
        )
    val singleCornerRadius =
        addConfig(
            "SingleCornerRadius",
            ConfigItem.configTypeBool,
            false
        )
    val disableComplexAnimations =
        addConfig(
            "DisableComplexAnimations",
            ConfigItem.configTypeBool,
            false
        )
    val disableInAppBrowserGestures =
        addConfig(
            "DisableInAppBrowserGestures",
            ConfigItem.configTypeBool,
            false
        )
    val idDcType =
        addConfig(
            "IdDcType",
            ConfigItem.configTypeInt,
            1
        )
    val fixLinkPreview =
        addConfig(
            "FixLinkPreview",
            ConfigItem.configTypeBool,
            true
        )
    val showAddToBookmark =
        addConfig(
            "ShowAddToBookmark",
            ConfigItem.configTypeBool,
            false
        )
    val sortByUnread =
        addConfig(
            "SortByUnread",
            ConfigItem.configTypeBool,
            false
        )
    val cameraInVideoMessages =
        addConfig(
            "CameraInVideoMessages",
            ConfigItem.configTypeInt,
            1 // 0: front; 1: rear; 2: ask
        )
    val showCopyFrame =
        addConfig(
            "MessageMenuCopyFrame",
            ConfigItem.configTypeBool,
            false
        )
    val deleteChatForBothSides =
        addConfig(
            "DeleteChatForBothSides",
            ConfigItem.configTypeBool,
            true
        )
    val backAnimationStyle =
        addConfig(
            "BackAnimationStyle",
            ConfigItem.configTypeInt,
            0 // 0: Classic, 1: Spring, 2: Predictive Back
        )
    val mainTabsHideTitles =
        addConfig(
            "MainTabsHideTitles",
            ConfigItem.configTypeBool,
            false
        )
    val mainTabsHideContacts =
        addConfig(
            "MainTabsHideContacts",
            ConfigItem.configTypeBool,
            false
        )
    val mainTabsHideNews =
        addConfig(
            "MainTabsHideNews",
            ConfigItem.configTypeBool,
            false
        )
    val newsHideAds =
        addConfig(
            "NewsHideAds",
            ConfigItem.configTypeBool,
            false
        )
    val showNotificationPreviewWhenLocked =
        addConfig(
            "ShowNotificationPreviewWhenLocked",
            ConfigItem.configTypeBool,
            false
        )
    val strokeOnViews =
        addConfig(
            "StrokeOnViews",
            ConfigItem.configTypeBool,
            true
        )
    val hideBottomNavigationBar =
        addConfig(
            "HideBottomNavigationBar",
            ConfigItem.configTypeBool,
            false
        )
    val hideDialogsSearchField =
        addConfig(
            "HideDialogsSearchField",
            ConfigItem.configTypeBool,
            false
        )
    val downloadSpeedBoost =
        addConfig(
            "DownloadSpeedBoost",
            ConfigItem.configTypeBool,
            false
        )
    val fontBoldSyntheticThickening =
        addConfig(
            "FontBoldSyntheticThickening",
            ConfigItem.configTypeBool,
            true
        )
    val deepLTranslateKey =
        addConfig(
            "DeepLTranslateKey",
            ConfigItem.configTypeString,
            ""
        )

    val preferredTranslateTargetLangList = ArrayList<String>()
    fun updatePreferredTranslateTargetLangList() {
        AndroidUtilities.runOnUIThread({
            preferredTranslateTargetLangList.clear()
            val str = preferredTranslateTargetLang.String().trim()

            if (str.isEmpty()) return@runOnUIThread

            val languages = str.replace('-', '_').split(",")
            if (languages.isEmpty() || languages[0].trim().isEmpty()) return@runOnUIThread

            languages.forEach { lang ->
                preferredTranslateTargetLangList.add(lang.trim().lowercase())
            }
        }, 1000)
    }

    private fun getIgnoreMutedCountLegacy(): Int {
        return when {
            getPreferences().getBoolean(
                "IgnoreFolderCount", false
            ) -> NekoConfig.DIALOG_FILTER_EXCLUDE_ALL

            getPreferences().getBoolean(
                "IgnoreMutedCount", true
            ) -> NekoConfig.DIALOG_FILTER_EXCLUDE_MUTED

            else -> NekoConfig.DIALOG_FILTER_EXCLUDE_NONE
        }
    }

    private fun freezeSaveDeletedLegacyDefaults() {
        if (!getPreferences().contains(enableSaveDeletedMessages.key)) {
            return
        }
        val itemsWithFlippedDefaults = listOf(
            saveDeletedInPublicChannels,
            saveDeletedInPrivateChannels,
            saveDeletedInPublicGroups
        )
        for (configItem in itemsWithFlippedDefaults) {
            if (!getPreferences().contains(configItem.key)) {
                configItem.setConfigBool(false)
            }
        }
    }

    private fun fixConfig() {
        if (ApplicationLoader.applicationContext == null) {
            return
        }
        freezeSaveDeletedLegacyDefaults()
        if (!notificationIconMigrated.Bool()) {
            if (getPreferences().contains(notificationIcon.key)) {
                when (notificationIcon.Int()) {
                    0 -> {
                        notificationIconAsAppIcon.setConfigBool(false)
                        notificationIcon.setConfigInt(0)
                    }
                    3 -> {
                        notificationIconAsAppIcon.setConfigBool(false)
                        notificationIcon.setConfigInt(2)
                    }
                    else -> {
                        notificationIconAsAppIcon.setConfigBool(true)
                        notificationIcon.setConfigInt(1)
                    }
                }
            }
            notificationIconMigrated.setConfigBool(true)
        }
        if (notificationIcon.Int() !in 0..2) {
            notificationIcon.setConfigInt(1)
        }
        if (!translatorModeWithOriginalMigrated.Bool()) {
            if (getPreferences().contains(translatorMode.key)) {
                translatorMode.setConfigInt(
                    when (translatorMode.Int()) {
                        0 -> 1
                        1 -> 0
                        else -> 0
                    }
                )
            }
            translatorModeWithOriginalMigrated.setConfigBool(true)
        }
        if (translatorMode.Int() !in 0..2) {
            translatorMode.setConfigInt(0)
        }
        // autoUpdateChannel: 0=OFF, 1=RELEASE, 2=BETA; clamp invalid only
        if (autoUpdateChannel.Int() !in 0..2) {
            autoUpdateChannel.setConfigInt(1)
        }
        if (!getPreferences().contains(idDcType.key) && !getPreferences().getBoolean(
                "ShowIdAndDc", true
            )
        ) {
            idDcType.setConfigInt(0)
        }
        if (!getPreferences().contains(cameraInVideoMessages.key)) {
            val legacyRear = getPreferences().getBoolean("RearVideoMessages", false)
            cameraInVideoMessages.setConfigInt(if (legacyRear) 1 else 0)
        }
        if (!getPreferences().contains(mediaAutoRotateMode.key)) {
            val legacyForce = getPreferences().getBoolean("ForceMediaAutoRotate", false)
            mediaAutoRotateMode.setConfigInt(if (legacyForce) MEDIA_AUTO_ROTATE_GYRO else MEDIA_AUTO_ROTATE_OFF)
            getPreferences().edit { remove("ForceMediaAutoRotate") }
        }
        if (!getPreferences().contains(onlineStatusMode.key)) {
            val mode = if (showOnlineStatus.Bool()) ONLINE_STATUS_MODE_ONLINE_AND_RECENT else ONLINE_STATUS_MODE_OFF
            onlineStatusMode.setConfigInt(mode)
            showOnlineStatus.setConfigBool(mode != ONLINE_STATUS_MODE_OFF)
            showRecentOnlineStatus.setConfigBool(mode == ONLINE_STATUS_MODE_ONLINE_AND_RECENT)
        }
        if (!getPreferences().contains(actionButtonStyle.key)) {
            val legacyWhiteSend = getPreferences().getBoolean("WhiteSendButton", false)
            actionButtonStyle.setConfigInt(if (legacyWhiteSend) 2 else 0)
            getPreferences().edit { remove("WhiteSendButton") }
        }
        if (!getPreferences().contains(dateFormatInBubble.key)) {
            val legacyShowDateInBubble = getPreferences().getBoolean("ShowDateInBubble", false)
            dateFormatInBubble.setConfigInt(if (legacyShowDateInBubble) 1 else 0)
            getPreferences().edit { remove("ShowDateInBubble") }
        }
        if (dateFormatInBubble.Int() !in 0..8) {
            dateFormatInBubble.setConfigInt(0)
        }
        if (mediaAutoRotateMode.Int() !in MEDIA_AUTO_ROTATE_OFF..MEDIA_AUTO_ROTATE_GYRO) {
            mediaAutoRotateMode.setConfigInt(MEDIA_AUTO_ROTATE_OFF)
        }
        if (onlineStatusMode.Int() !in ONLINE_STATUS_MODE_OFF..ONLINE_STATUS_MODE_ONLINE_AND_RECENT) {
            onlineStatusMode.setConfigInt(ONLINE_STATUS_MODE_OFF)
        }
        if (callVideoFitMode.Int() !in CALL_VIDEO_FIT_FILL..CALL_VIDEO_FIT_FULL_FRAME) {
            callVideoFitMode.setConfigInt(CALL_VIDEO_FIT_FULL_FRAME)
        }
        if (forwardProtectedMode.Int() !in FORWARD_PROTECTED_ASK..FORWARD_PROTECTED_NEVER) {
            forwardProtectedMode.setConfigInt(FORWARD_PROTECTED_ASK)
        }
        if (!getPreferences().contains(backAnimationStyle.key) &&
            getPreferences().contains("SpringAnimation")
        ) {
            val legacySpring = getPreferences().getBoolean("SpringAnimation", false)
            if (legacySpring) {
                backAnimationStyle.setConfigInt(1) // SPRING
            }
            getPreferences().edit { remove("SpringAnimation") }
        }
        if (getPreferences().contains("enhancedFileLoader")) {
            val legacyDownloadBoost = getPreferences().getBoolean("enhancedFileLoader", false)
            if (legacyDownloadBoost) {
                downloadSpeedBoost.setConfigBool(true)
            }
            getPreferences().edit { remove("enhancedFileLoader") }
        }
        if (!getPreferences().contains(strokeOnViews.key)) {
            strokeOnViews.changed(SharedConfig.getDevicePerformanceClass() != SharedConfig.PERFORMANCE_CLASS_LOW)
        }

        val mainPreferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Context.MODE_PRIVATE)
        if (!mainPreferences.contains("photoHighQualityDefault") && getPreferences().contains("SendHighQualityPhoto")) {
            val highQuality = getPreferences().getBoolean("SendHighQualityPhoto", true)
            mainPreferences.edit {
                putBoolean("photoHighQualityDefault", highQuality)
            }
            SharedConfig.photoHighQualityDefault = highQuality
        }

        val currentLlmApiUrl = llmApiUrl.String()
        val normalizedLlmApiUrl = UrlNormalizer.normalizeBaseUrl(currentLlmApiUrl)
        if (normalizedLlmApiUrl != currentLlmApiUrl) {
            llmApiUrl.setConfigString(normalizedLlmApiUrl)
        }
    }

    private fun resetInvalidConfig(o: ConfigItem, e: RuntimeException) {
        val key = if (o is ConfigItemKeyLinked) o.keyLinked.key else o.key
        FileLog.e("Invalid config value for $key", e)
        o.value = o.defaultValue
        getPreferences().edit { remove(key) }
    }

    private fun addConfig(
        k: String, t: Int, d: Any?
    ): ConfigItem {
        val a = ConfigItem(
            k, t, d
        )
        configs.add(
            a
        )
        return a
    }

    @Suppress("SameParameterValue")
    private fun addConfig(
        k: String, t: ConfigItem, d: Int, e: Any?
    ): ConfigItem {
        val a = ConfigItemKeyLinked(
            k,
            t,
            d,
            e,
        )
        configs.add(
            a
        )
        return a
    }

    fun loadConfig(
        force: Boolean
    ) {
        synchronized(
            sync
        ) {
            if (configLoaded && !force) {
                return
            }
            if (ApplicationLoader.applicationContext == null) {
                return
            }
            for (i in configs.indices) {
                val o = configs[i]
                try {
                    if (o.type == ConfigItem.configTypeBool) {
                        o.value = getPreferences().getBoolean(
                            o.key, o.defaultValue as Boolean
                        )
                    }
                    if (o.type == ConfigItem.configTypeInt) {
                        o.value = getPreferences().getInt(
                            o.key, o.defaultValue as Int
                        )
                    }
                    if (o.type == ConfigItem.configTypeLong) {
                        o.value = getPreferences().getLong(
                            o.key, (o.defaultValue as Long)
                        )
                    }
                    if (o.type == ConfigItem.configTypeFloat) {
                        o.value = getPreferences().getFloat(
                            o.key, (o.defaultValue as Float)
                        )
                    }
                    if (o.type == ConfigItem.configTypeString) {
                        o.value = getPreferences().getString(
                            o.key, o.defaultValue as String
                        )
                    }
                    if (o.type == ConfigItem.configTypeSetInt) {
                        val ss = getPreferences().getStringSet(
                            o.key, HashSet()
                        )
                        val si = HashSet<Int>()
                        for (s in ss!!) {
                            si.add(
                                s.toInt()
                            )
                        }
                        o.value = si
                    }
                    if (o.type == ConfigItem.configTypeMapIntInt) {
                        val cv = getPreferences().getString(
                            o.key, ""
                        )
                        // Log.e("NC", String.format("Getting pref %s val %s", o.key, cv));
                        if (cv!!.isEmpty()) {
                            o.value = HashMap<Int, Int>()
                        } else {
                            try {
                                val data = Base64.decode(
                                    cv, Base64.DEFAULT
                                )
                                val ois = ObjectInputStream(
                                    ByteArrayInputStream(
                                        data
                                    )
                                )
                                o.value = ois.readObject() as HashMap<*, *>
                                if (o.value == null) {
                                    o.value = HashMap<Int, Int>()
                                }
                                ois.close()
                            } catch (_: Exception) {
                                o.value = HashMap<Int, Int>()
                            }
                        }
                    }
                    if (o.type == ConfigItem.configTypeBoolLinkInt) {
                        o as ConfigItemKeyLinked
                        o.changedFromKeyLinked(getPreferences().getInt(o.keyLinked.key, 0))
                    }
                } catch (e: ClassCastException) {
                    resetInvalidConfig(o, e)
                } catch (e: NumberFormatException) {
                    resetInvalidConfig(o, e)
                }
            }
            configLoaded = true
            if (!getPreferences().contains(disableComplexAnimations.getKey()) && SharedConfig.getDevicePerformanceClass() == SharedConfig.PERFORMANCE_CLASS_LOW) {
                disableComplexAnimations.setConfigBool(true)
            }
        }
    }

    fun getConfigTypes(): Map<String, Int> {
        synchronized(sync) {
            return configs.associate { it.key to it.type }
        }
    }

    init {
        init()
    }

}
