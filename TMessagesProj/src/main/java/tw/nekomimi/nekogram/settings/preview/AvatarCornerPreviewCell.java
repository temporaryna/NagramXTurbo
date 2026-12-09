package tw.nekomimi.nekogram.settings.preview;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextPaint;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.SeekBarView;

import xyz.nextalone.nagram.NaConfig;
import xyz.nextalone.nagram.helper.AvatarCornerHelper;

public class AvatarCornerPreviewCell extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {

    private static final int PREVIEW_AVATAR_SIZE_DP = 58;
    private static final int PREVIEW_CARD_HEIGHT_DP = 74;
    private static final int PERCENT_MIN = 0;
    private static final int PERCENT_MAX = 100;
    private static final int PRESET_CIRCLE = 100;
    private static final int PRESET_ROUNDED = 66;
    private static final int PRESET_ALMOST_SQUARE = 33;
    private static final int PRESET_SQUARE = 0;
    private static final int[] PRESET_VALUES = {PRESET_SQUARE, PRESET_ALMOST_SQUARE, PRESET_ROUNDED, PRESET_CIRCLE};
    private static final String[] PRESET_KEYS = {"AvatarCornersSquare", "AvatarCornersAlmostSquare", "AvatarCornersRounded", "AvatarCornersRound"};

    private final Theme.ResourcesProvider resourcesProvider;
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardRect = new RectF();
    private final RectF avatarRect = new RectF();
    private final SeekBarView percentBar;
    private final TextPaint percentPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextView[] presetButtons = new TextView[PRESET_VALUES.length];
    private final AvatarDrawable userAvatar = new AvatarDrawable();
    private final AvatarDrawable groupAvatar = new AvatarDrawable();
    private final AvatarDrawable forumAvatar = new AvatarDrawable();
    private final AvatarDrawable communityAvatar = new AvatarDrawable();
    private boolean boundToNotifications;

    public AvatarCornerPreviewCell(Context context, Theme.ResourcesProvider provider) {
        super(context);
        resourcesProvider = provider;
        setWillNotDraw(false);
        percentPaint.setTextSize(AndroidUtilities.dp(14));

        userAvatar.setInfo(UserConfig.selectedAccount, UserConfig.getInstance(UserConfig.selectedAccount).getCurrentUser());
        groupAvatar.setInfo(100L, "G", "");
        forumAvatar.setInfo(101L, "F", "");
        communityAvatar.setInfo(102L, "C", "");

        percentBar = new SeekBarView(context);
        percentBar.setReportChanges(true);
        percentBar.setSeparatorsCount(PERCENT_MAX - PERCENT_MIN + 1);
        percentBar.setDelegate(new SeekBarView.SeekBarViewDelegate() {
            @Override
            public void onSeekBarDrag(boolean stop, float progress) {
                setPercent(Math.round(PERCENT_MIN + (PERCENT_MAX - PERCENT_MIN) * progress), stop);
            }

            @Override
            public CharSequence getContentDescription() {
                return String.valueOf(Math.round(PERCENT_MIN + (PERCENT_MAX - PERCENT_MIN) * percentBar.getProgress()));
            }

            @Override
            public int getStepsCount() {
                return PERCENT_MAX - PERCENT_MIN;
            }
        });

        final LinearLayout presetsRow = new LinearLayout(context);
        presetsRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int a = 0; a < PRESET_VALUES.length; a++) {
            final int value = PRESET_VALUES[a];
            TextView chip = new TextView(context);
            chip.setText(LocaleController.getString(PRESET_KEYS[a]));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(AndroidUtilities.dp(2), 0, AndroidUtilities.dp(2), 0);
            chip.setTextSize(12);
            chip.setOnClickListener(v -> setPercent(value, true));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, AndroidUtilities.dp(40), 1f);
            lp.setMarginEnd(a < PRESET_VALUES.length - 1 ? AndroidUtilities.dp(6) : 0);
            presetsRow.addView(chip, lp);
            presetButtons[a] = chip;
        }

        addView(percentBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 38, Gravity.LEFT | Gravity.TOP, 9, PREVIEW_CARD_HEIGHT_DP + 12, 43, 0));
        addView(presetsRow, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, AndroidUtilities.dp(40), Gravity.LEFT | Gravity.TOP, 12, PREVIEW_CARD_HEIGHT_DP + 52, 12, 0));

        cardPaint.setColor(Theme.getColor(Theme.key_windowBackgroundGray, resourcesProvider));
        updatePresetsHighlight();
    }

    private void updatePresetsHighlight() {
        final int current = AvatarCornerHelper.getPercent();
        final int activeBg = Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider);
        final int normalBg = Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider), 0.10f);
        final int activeText = Color.WHITE;
        final int normalText = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        for (int a = 0; a < presetButtons.length; a++) {
            final boolean active = PRESET_VALUES[a] == current;
            final GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(AndroidUtilities.dp(10));
            bg.setColor(active ? activeBg : normalBg);
            presetButtons[a].setBackground(bg);
            presetButtons[a].setTextColor(active ? activeText : normalText);
            presetButtons[a].setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private void setPercent(int value, boolean notifyInterface) {
        if (NaConfig.INSTANCE.getAvatarCorners().Int() != value) {
            NaConfig.INSTANCE.getAvatarCorners().setConfigInt(value);
            if (notifyInterface) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.reloadInterface);
            }
        }
        updatePresetsHighlight();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        final int cardPadding = AndroidUtilities.dp(12);
        final int cardTop = AndroidUtilities.dp(8);
        final int cardBottom = AndroidUtilities.dp(PREVIEW_CARD_HEIGHT_DP + 4);
        cardRect.set(cardPadding, cardTop, getWidth() - cardPadding, cardBottom);
        final float cardRadius = AndroidUtilities.dp(12);
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardPaint);

        final int avatarSize = Math.min(AndroidUtilities.dp(PREVIEW_AVATAR_SIZE_DP), Math.round(cardRect.height()) - AndroidUtilities.dp(16));
        final int avatarY = Math.round(cardRect.top) + (Math.round(cardRect.height()) - avatarSize) / 2;
        final AvatarDrawable[] drawables = {userAvatar, groupAvatar, forumAvatar, communityAvatar};
        final int leftPad = Math.round(cardRect.left) + AndroidUtilities.dp(12);
        final int rightPad = Math.round(cardRect.right) - AndroidUtilities.dp(12);
        final int usableWidth = rightPad - leftPad;
        final int slotWidth = usableWidth / drawables.length;
        final float percentRadius = AvatarCornerHelper.getRadius(avatarSize);
        final boolean sameShape = NaConfig.INSTANCE.getSingleCornerRadius().Bool();

        for (int a = 0; a < drawables.length; a++) {
            final float slotCenterX = leftPad + slotWidth * a + slotWidth / 2f;
            avatarRect.set(slotCenterX - avatarSize / 2f, avatarY, slotCenterX + avatarSize / 2f, avatarY + avatarSize);
            final boolean forumLike = a >= 2;
            final float radius = (!sameShape && forumLike)
                ? avatarSize * (a == 2 ? 0.32f : 0.278f)
                : percentRadius;
            drawables[a].setBounds((int) avatarRect.left, (int) avatarRect.top, (int) avatarRect.right, (int) avatarRect.bottom);
            drawables[a].setRoundRadius((int) Math.max(1, radius));
            drawables[a].draw(canvas);
        }

        percentPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteValueText, resourcesProvider));
        final String value = AvatarCornerHelper.getPercent() + "%";
        final float textWidth = percentPaint.measureText(value);
        canvas.drawText(value, getWidth() - AndroidUtilities.dp(9) - textWidth, AndroidUtilities.dp(PREVIEW_CARD_HEIGHT_DP + 31), percentPaint);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int height = AndroidUtilities.dp(PREVIEW_CARD_HEIGHT_DP + 52 + 40);
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        percentBar.setProgress((AvatarCornerHelper.getPercent() - PERCENT_MIN) / (float) (PERCENT_MAX - PERCENT_MIN));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!boundToNotifications) {
            boundToNotifications = true;
            NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.reloadInterface);
        }
        cardPaint.setColor(Theme.getColor(Theme.key_windowBackgroundGray, resourcesProvider));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (boundToNotifications) {
            boundToNotifications = false;
            NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.reloadInterface);
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.reloadInterface) {
            updatePresetsHighlight();
            percentBar.invalidate();
            invalidate();
        }
    }
}
