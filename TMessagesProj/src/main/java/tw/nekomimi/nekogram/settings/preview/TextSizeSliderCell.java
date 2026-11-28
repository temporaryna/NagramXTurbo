package tw.nekomimi.nekogram.settings.preview;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.SeekBarView;

public abstract class TextSizeSliderCell extends FrameLayout {

    private final Theme.ResourcesProvider resourcesProvider;
    private final SeekBarView sizeBar;
    private final TextPaint digitPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final int minSizeDp = ChatActivityEnterView.INPUT_BAR_TEXT_SIZE_MIN_DP;
    private final int maxSizeDp = ChatActivityEnterView.INPUT_BAR_TEXT_SIZE_MAX_DP;

    protected abstract int getCurrentSizeDp();

    protected abstract void onSizeSelected(int sizeDp, boolean isStopped);

    public TextSizeSliderCell(Context context, Theme.ResourcesProvider provider) {
        super(context);
        resourcesProvider = provider;
        setWillNotDraw(false);
        digitPaint.setTextSize(AndroidUtilities.dp(16));
        sizeBar = new SeekBarView(context);
        sizeBar.setReportChanges(true);
        sizeBar.setSeparatorsCount(maxSizeDp - minSizeDp + 1);
        sizeBar.setDelegate(new SeekBarView.SeekBarViewDelegate() {
            @Override
            public void onSeekBarDrag(boolean stop, float progress) {
                int sizeDp = minSizeDp + Math.round((maxSizeDp - minSizeDp) * progress);
                onSizeSelected(sizeDp, stop);
                invalidate();
            }

            @Override
            public CharSequence getContentDescription() {
                return String.valueOf(minSizeDp + Math.round((maxSizeDp - minSizeDp) * sizeBar.getProgress()));
            }

            @Override
            public int getStepsCount() {
                return maxSizeDp - minSizeDp;
            }
        });
        addView(sizeBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 38, Gravity.LEFT | Gravity.TOP, 9, 5, 43, 11));
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        sizeBar.getSeekBarAccessibilityDelegate().onInitializeAccessibilityNodeInfoInternal(this, info);
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        return super.performAccessibilityAction(action, arguments) || sizeBar.getSeekBarAccessibilityDelegate().performAccessibilityActionInternal(this, action, arguments);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        digitPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteValueText, resourcesProvider));
        canvas.drawText(String.valueOf(getCurrentSizeDp()), getMeasuredWidth() - AndroidUtilities.dp(39), AndroidUtilities.dp(28), digitPaint);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(54), MeasureSpec.EXACTLY));
        sizeBar.setProgress((getCurrentSizeDp() - minSizeDp) / (float) (maxSizeDp - minSizeDp));
    }
}
