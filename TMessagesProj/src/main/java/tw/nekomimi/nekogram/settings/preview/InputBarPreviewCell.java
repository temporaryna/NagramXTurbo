package tw.nekomimi.nekogram.settings.preview;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ActionButtonStyle;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.chat.WallpaperBitmapProvider;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProviderThemed;
import org.telegram.utils.glass.source.GlassSource;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceWrapped;

import tw.nekomimi.nekogram.helpers.TypefaceHelper;
import xyz.nextalone.nagram.NaConfig;

public class InputBarPreviewCell extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {

    private static final int BUBBLE_RADIUS_DP = 22;
    private static final int BAR_HEIGHT_DP = 44;
    private static final int GAP_NORMAL_DP = 8;
    private static final int GAP_COMPACT_DP = 2;
    private static final int CELL_VERTICAL_PADDING_DP = 12;
    private static final int CELL_BOTTOM_PADDING_DP = 20;

    private final Theme.ResourcesProvider resourcesProvider;
    private final WallpaperBitmapProvider wallpaperBitmapProvider = new WallpaperBitmapProvider();

    private BlurredBackgroundDrawableViewFactory glassFactory;
    private BlurredBackgroundColorProviderThemed colorProvider;
    private BlurredBackgroundColorProviderThemed whiteColorProvider;
    private BlurredBackgroundColorProviderThemed accentColorProvider;
    private final Paint sendCirclePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint previewGreetingPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private BlurredBackgroundDrawable oneBlockDrawable;
    private BlurredBackgroundDrawable capsuleDrawable;
    private BlurredBackgroundDrawable leftBubbleDrawable;
    private BlurredBackgroundDrawable rightBubbleDrawable;

    private final ImageView attachIconView;
    private final ImageView emojiIconView;
    private final ImageView sendIconView;

    private boolean isPlacementEnabled;
    private boolean isAppearanceEnabled;
    private boolean isCompactEnabled;
    private int gapPx;

    private Drawable lastWallpaper;
    private boolean lastIsBlurEnabled;
    private boolean lastIsLiquidGlassEnabled;
    private Drawable lastDrawnWallpaper;

    public InputBarPreviewCell(Context context, Theme.ResourcesProvider provider) {
        super(context);
        resourcesProvider = provider;
        setWillNotDraw(false);
        setClipChildren(false);
        setPadding(0, AndroidUtilities.dp(CELL_VERTICAL_PADDING_DP), 0, AndroidUtilities.dp(CELL_BOTTOM_PADDING_DP));

        int iconColor = Theme.getColor(Theme.key_glass_defaultIcon, provider);
        int sendColor = Theme.getColor(Theme.key_chat_messagePanelSend, provider);

        attachIconView = createIconView(context, R.drawable.msg_input_attach2, iconColor);
        emojiIconView = createIconView(context, R.drawable.smiles_tab_smiles, iconColor);
        sendIconView = createIconView(context, R.drawable.send_plane_24, sendColor);

        buildGlassFactory();
        updateInputBarState();
    }

    private ImageView createIconView(Context context, int resId, int color) {
        ImageView view = new ImageView(context);
        view.setImageResource(resId);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        addView(view);
        return view;
    }

    private void buildGlassFactory() {
        Drawable wallpaper = Theme.getCachedWallpaperNonBlocking();
        boolean isBlurEnabled = SharedConfig.chatBlurEnabled() && LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR);
        boolean isLiquidGlassEnabled = LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);
        if (glassFactory != null && wallpaper == lastWallpaper && isBlurEnabled == lastIsBlurEnabled && isLiquidGlassEnabled == lastIsLiquidGlassEnabled) {
            return;
        }
        lastWallpaper = wallpaper;
        lastIsBlurEnabled = isBlurEnabled;
        lastIsLiquidGlassEnabled = isLiquidGlassEnabled;

        GlassSource source;
        if (isBlurEnabled && wallpaper != null) {
            source = wallpaperBitmapProvider.updateSourceFromBackgroundViewDrawable(wallpaper);
        } else {
            source = new GlassSourceColor();
        }
        GlassSourceWrapped wrappedSource = new GlassSourceWrapped();
        wrappedSource.setSource(source);
        glassFactory = new BlurredBackgroundDrawableViewFactory(wrappedSource);
        colorProvider = new BlurredBackgroundColorProviderThemed(resourcesProvider, Theme.key_chat_messagePanelBackground);
        final boolean previewBlurEnabled = isBlurEnabled;
        final boolean previewLiquidGlass = isLiquidGlassEnabled;
        whiteColorProvider = new BlurredBackgroundColorProviderThemed(resourcesProvider, Theme.key_windowBackgroundWhite) {
            @Override
            public int getBackgroundColor() {
                if (!previewBlurEnabled) return 0xFFFFFFFF;
                return previewLiquidGlass ? 0xD9FFFFFF : 0xC2FFFFFF;
            }
        };
        accentColorProvider = new BlurredBackgroundColorProviderThemed(resourcesProvider, Theme.key_chat_messagePanelSend);
        if (!isBlurEnabled) {
            colorProvider.setAlpha(1.0f);
        }
        glassFactory.setLiquidGlassEffectAllowed(isLiquidGlassEnabled);
        oneBlockDrawable = createBubble();
        capsuleDrawable = createBubble();
        leftBubbleDrawable = createBubble();
        rightBubbleDrawable = createBubble();
    }

    private BlurredBackgroundDrawable createBubble() {
        BlurredBackgroundDrawable drawable = glassFactory.create(this, colorProvider);
        drawable.setRadius(AndroidUtilities.dp(BUBBLE_RADIUS_DP));
        return drawable;
    }

    public void updateInputBarState() {
        isPlacementEnabled = NaConfig.INSTANCE.getIosButtonPlacement().Bool();
        isAppearanceEnabled = NaConfig.INSTANCE.getIosInputAppearance().Bool();
        isCompactEnabled = NaConfig.INSTANCE.getCompactInputSize().Bool() && isAppearanceEnabled;
        int gapDp = isCompactEnabled ? GAP_COMPACT_DP : GAP_NORMAL_DP;
        gapPx = AndroidUtilities.dp(gapDp);

        ImageView leftIcon = isPlacementEnabled ? attachIconView : emojiIconView;
        ImageView rightIcon = isPlacementEnabled ? emojiIconView : attachIconView;
        int edgeInsetDp = isAppearanceEnabled ? gapDp : CELL_VERTICAL_PADDING_DP;
        leftIcon.setLayoutParams(LayoutHelper.createFrame(BAR_HEIGHT_DP, BAR_HEIGHT_DP, Gravity.BOTTOM | Gravity.LEFT, edgeInsetDp, 0, 0, 0));
        rightIcon.setLayoutParams(LayoutHelper.createFrame(BAR_HEIGHT_DP, BAR_HEIGHT_DP, Gravity.BOTTOM | Gravity.RIGHT, 0, 0, BAR_HEIGHT_DP + edgeInsetDp + gapDp, 0));
        sendIconView.setLayoutParams(LayoutHelper.createFrame(BAR_HEIGHT_DP, BAR_HEIGHT_DP, Gravity.BOTTOM | Gravity.RIGHT, 0, 0, edgeInsetDp, 0));

        if (rightBubbleDrawable != null) {
            rightBubbleDrawable.setColorProvider(ActionButtonStyle.resolveBubbleColorProvider(whiteColorProvider, colorProvider, accentColorProvider));
        }
        sendIconView.setColorFilter(new PorterDuffColorFilter(
                ActionButtonStyle.resolveIconColor(resourcesProvider),
                PorterDuff.Mode.SRC_IN));

        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int height = AndroidUtilities.dp(BAR_HEIGHT_DP + CELL_VERTICAL_PADDING_DP + CELL_BOTTOM_PADDING_DP);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        Drawable wallpaper = Theme.getCachedWallpaperNonBlocking();
        if (wallpaper != null) {
            if (wallpaper != lastDrawnWallpaper) {
                lastDrawnWallpaper = wallpaper;
                invalidate();
            }
            wallpaper.setBounds(0, 0, getWidth(), getHeight());
            wallpaper.draw(canvas);
        }
        int padding = AndroidUtilities.dp(CELL_VERTICAL_PADDING_DP);
        int fieldTop = attachIconView.getTop();
        int fieldBottom = attachIconView.getBottom();
        if (isAppearanceEnabled) {
            ImageView leftIcon = isPlacementEnabled ? attachIconView : emojiIconView;
            int pillLeft = leftIcon.getRight() + gapPx;
            int pillRight = sendIconView.getLeft() - gapPx;
            capsuleDrawable.setBounds(pillLeft, fieldTop, pillRight, fieldBottom);
            capsuleDrawable.draw(canvas);
            leftBubbleDrawable.setBounds(leftIcon.getLeft(), leftIcon.getTop(), leftIcon.getRight(), leftIcon.getBottom());
            leftBubbleDrawable.draw(canvas);
            rightBubbleDrawable.setBounds(sendIconView.getLeft(), sendIconView.getTop(), sendIconView.getRight(), sendIconView.getBottom());
            rightBubbleDrawable.draw(canvas);
            int rightBubbleStrokeColor = ActionButtonStyle.resolveStrokeColor(resourcesProvider);
            if (Color.alpha(rightBubbleStrokeColor) > 0) {
                sendCirclePaint.setStyle(Paint.Style.STROKE);
                sendCirclePaint.setStrokeWidth(AndroidUtilities.dp(1));
                sendCirclePaint.setColor(rightBubbleStrokeColor);
                AndroidUtilities.rectTmp.set(
                        sendIconView.getLeft() + AndroidUtilities.dpf2(0.5f),
                        sendIconView.getTop() + AndroidUtilities.dpf2(0.5f),
                        sendIconView.getRight() - AndroidUtilities.dpf2(0.5f),
                        sendIconView.getBottom() - AndroidUtilities.dpf2(0.5f)
                );
                canvas.drawRoundRect(AndroidUtilities.rectTmp, AndroidUtilities.dp(BUBBLE_RADIUS_DP) - AndroidUtilities.dpf2(0.5f), AndroidUtilities.dp(BUBBLE_RADIUS_DP) - AndroidUtilities.dpf2(0.5f), sendCirclePaint);
                sendCirclePaint.setStyle(Paint.Style.FILL);
            }
        } else {
            oneBlockDrawable.setBounds(padding, fieldTop, getWidth() - padding, fieldBottom);
            oneBlockDrawable.draw(canvas);
            sendCirclePaint.setColor(ActionButtonStyle.resolveBackgroundColor(resourcesProvider));
            float sendCx = (sendIconView.getLeft() + sendIconView.getRight()) / 2f;
            float sendCy = (sendIconView.getTop() + sendIconView.getBottom()) / 2f;
            float sendCircleRadius = (sendIconView.getRight() - sendIconView.getLeft()) / 2f - AndroidUtilities.dp(3);
            canvas.drawCircle(sendCx, sendCy, sendCircleRadius, sendCirclePaint);
            if (ActionButtonStyle.getCurrentStyle() != ActionButtonStyle.ACCENT) {
                int sendCircleFillColor = sendCirclePaint.getColor();
                sendCirclePaint.setStyle(Paint.Style.STROKE);
                sendCirclePaint.setStrokeWidth(AndroidUtilities.dp(1));
                sendCirclePaint.setColor(ActionButtonStyle.resolveStrokeColor(resourcesProvider));
                canvas.drawCircle(sendCx, sendCy, sendCircleRadius - AndroidUtilities.dp(0.5f), sendCirclePaint);
                sendCirclePaint.setStyle(Paint.Style.FILL);
                sendCirclePaint.setColor(sendCircleFillColor);
            }
        }
        ImageView greetingLeftIcon = isPlacementEnabled ? attachIconView : emojiIconView;
        int greetingLeft = greetingLeftIcon.getRight() + (isAppearanceEnabled ? gapPx : 0) + AndroidUtilities.dp(12);
        int greetingRight = sendIconView.getLeft() - AndroidUtilities.dp(12);
        previewGreetingPaint.setColor(Theme.getColor(Theme.key_chat_messagePanelText, resourcesProvider));
        previewGreetingPaint.setTextSize(AndroidUtilities.dp(ChatActivityEnterView.resolveInputBarTextSize()));
        Typeface inputTypeface = TypefaceHelper.getCustomFontForCategory(TypefaceHelper.FONT_CATEGORY_REGULAR);
        previewGreetingPaint.setTypeface(inputTypeface != null ? inputTypeface : Typeface.DEFAULT);
        Paint.FontMetrics greetingFontMetrics = previewGreetingPaint.getFontMetrics();
        float greetingBaseline = (fieldTop + fieldBottom) / 2f - (greetingFontMetrics.ascent + greetingFontMetrics.descent) / 2f;
        canvas.save();
        canvas.clipRect(greetingLeft, fieldTop, greetingRight, fieldBottom);
        canvas.drawText(getString(R.string.InputBarTextSizePreviewText), greetingLeft, greetingBaseline, previewGreetingPaint);
        canvas.restore();
        super.dispatchDraw(canvas);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.didSetNewWallpapper);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.inputBarTextSizeChanged);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.didSetNewWallpapper);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.inputBarTextSizeChanged);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.didSetNewWallpapper) {
            buildGlassFactory();
            invalidate();
        } else if (id == NotificationCenter.inputBarTextSizeChanged) {
            invalidate();
        }
    }
}
