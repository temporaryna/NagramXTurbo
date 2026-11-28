package tw.nekomimi.nekogram.settings.preview;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.Easings;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.LauncherIconController;

import java.util.ArrayList;
import java.util.List;

import xyz.nextalone.nagram.NaConfig;

public class NotificationMarksCell extends FrameLayout {

    private final Theme.ResourcesProvider resourcesProvider;
    private final Runnable onSelectionChanged;
    private final LinearLayout marksLayout;
    private final List<Integer> markValues = new ArrayList<>();
    private final List<MarkPlate> markViews = new ArrayList<>();
    private boolean selectionInitialized;

    private class MarkPlate extends FrameLayout {
        private static final float STROKE_INSET = 2;
        private static final float PLATE_RADIUS = 12;
        private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextView captionView;
        private ValueAnimator animator;
        private float progress;

        public MarkPlate(Context context, TextView captionView) {
            super(context);
            this.captionView = captionView;
            outlinePaint.setStyle(Paint.Style.STROKE);
            outlinePaint.setStrokeWidth(Math.max(2, AndroidUtilities.dp(0.5f)));
            setProgress(0);
        }

        @Override
        public void draw(Canvas canvas) {
            super.draw(canvas);
            float inset = AndroidUtilities.dp(STROKE_INSET);
            float strokeRadius = AndroidUtilities.dp(PLATE_RADIUS - STROKE_INSET);
            AndroidUtilities.rectTmp.set(inset, inset, getWidth() - inset, getHeight() - inset);
            canvas.drawRoundRect(AndroidUtilities.rectTmp, strokeRadius, strokeRadius, outlinePaint);
        }

        private void setProgress(float value) {
            progress = value;
            outlinePaint.setColor(ColorUtils.blendARGB(ColorUtils.setAlphaComponent(Theme.getColor(Theme.key_switchTrack, resourcesProvider), 0x3F), Theme.getColor(Theme.key_windowBackgroundWhiteValueText, resourcesProvider), value));
            outlinePaint.setStrokeWidth(Math.max(2, AndroidUtilities.lerp(1.5f, 3f, value)));
            captionView.setTextColor(ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider), Theme.getColor(Theme.key_windowBackgroundWhiteValueText, resourcesProvider), value));
            invalidate();
        }

        public void setSelected(boolean selected, boolean animate) {
            float to = selected ? 1 : 0;
            if (to == progress && animate) {
                return;
            }
            if (animator != null) {
                animator.cancel();
            }
            if (animate) {
                animator = ValueAnimator.ofFloat(progress, to).setDuration(250);
                animator.setInterpolator(Easings.easeInOutQuad);
                animator.addUpdateListener(a -> setProgress((float) a.getAnimatedValue()));
                animator.start();
            } else {
                setProgress(to);
            }
        }
    }

    private ImageView likeAppIcon;

    public NotificationMarksCell(Context context, Theme.ResourcesProvider provider, Runnable selectionChangedAction) {
        super(context);
        resourcesProvider = provider;
        onSelectionChanged = selectionChangedAction;
        setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), AndroidUtilities.dp(12));

        HorizontalScrollView scrollView = new HorizontalScrollView(context);
        scrollView.setHorizontalScrollBarEnabled(false);
        addView(scrollView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        marksLayout = new LinearLayout(context);
        marksLayout.setOrientation(LinearLayout.HORIZONTAL);
        scrollView.addView(marksLayout, new FrameLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));

        likeAppIcon = addMark(context, 0, LocaleController.getString(R.string.NotificationIconLikeApp), 1);
        addMark(context, R.drawable.notification, LocaleController.getString(R.string.MapPreviewProviderTelegram), 0);
        addMark(context, R.drawable.neko_notification, LocaleController.getString(R.string.NekoX), 2);
        updateSelection();
    }

    private ImageView addMark(Context context, int iconRes, String name, int value) {
        LinearLayout chip = new LinearLayout(context);
        chip.setOrientation(LinearLayout.VERTICAL);
        chip.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT);
        chipParams.rightMargin = AndroidUtilities.dp(14);
        chip.setLayoutParams(chipParams);

        TextView nameView = new TextView(context);
        AndroidUtilities.applyCustomRegularFont(nameView);
        nameView.setText(name);
        nameView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10);
        nameView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));

        MarkPlate plate = new MarkPlate(context, nameView);
        GradientDrawable plateBg = new GradientDrawable();
        plateBg.setColor(0xFF101014);
        plateBg.setCornerRadius(AndroidUtilities.dp(12));
        plate.setBackground(plateBg);
        plate.setForeground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(12), Color.TRANSPARENT, Theme.getColor(Theme.key_listSelector, resourcesProvider), Color.BLACK));
        ImageView icon = new ImageView(context);
        if (iconRes != 0) {
            icon.setImageResource(iconRes);
        }
        plate.addView(icon, LayoutHelper.createFrame(22, 22, Gravity.CENTER));
        chip.addView(plate, new LinearLayout.LayoutParams(AndroidUtilities.dp(46), AndroidUtilities.dp(46)));

        chip.addView(nameView, new LinearLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));

        plate.setOnClickListener(v -> {
            NaConfig.INSTANCE.getNotificationIcon().setConfigInt(value);
            NaConfig.INSTANCE.getNotificationIconAsAppIcon().setConfigBool(value == 1);
            NotificationsController.rebuildAllAccounts();
            updateSelection();
            onSelectionChanged.run();
        });
        markValues.add(value);
        markViews.add(plate);
        marksLayout.addView(chip);
        return icon;
    }

    public void updateSelection() {
        int selected = NaConfig.INSTANCE.getNotificationIconAsAppIcon().Bool() ? 1 : NaConfig.INSTANCE.getNotificationIcon().Int();
        LauncherIconController.LauncherIcon previewIcon = LauncherIconController.getActiveIcon();
        likeAppIcon.setImageResource(previewIcon.notification);
        boolean animate = selectionInitialized;
        selectionInitialized = true;
        for (int i = 0; i < markViews.size(); i++) {
            markViews.get(i).setSelected(markValues.get(i) == selected, animate);
        }
    }
}
