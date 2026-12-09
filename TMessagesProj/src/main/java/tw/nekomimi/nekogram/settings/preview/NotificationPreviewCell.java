package tw.nekomimi.nekogram.settings.preview;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.LauncherIconController;

import xyz.nextalone.nagram.NaConfig;

public class NotificationPreviewCell extends FrameLayout {

    private final ImageView silhouetteView;
    private final TextView labelView;

    public NotificationPreviewCell(Context context, Runnable testNotificationAction) {
        super(context);
        setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(10), AndroidUtilities.dp(16), AndroidUtilities.dp(10));

        FrameLayout statusBar = new FrameLayout(context);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF101014);
        bg.setCornerRadius(AndroidUtilities.dp(9));
        statusBar.setBackground(bg);
        addView(statusBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 44, Gravity.CENTER_VERTICAL));

        silhouetteView = new ImageView(context);
        statusBar.addView(silhouetteView, LayoutHelper.createFrame(18, 18, Gravity.CENTER_VERTICAL | Gravity.LEFT, 10, 0, 0, 0));

        TextView time = new TextView(context);
        AndroidUtilities.applyCustomRegularFont(time);
        time.setText("12:47");
        time.setTextColor(0xFFFFFFFF);
        time.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        statusBar.addView(time, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL | Gravity.RIGHT, 0, 0, 10, 0));

        labelView = new TextView(context);
        AndroidUtilities.applyCustomRegularFont(labelView);
        labelView.setText(LocaleController.getString(R.string.NotificationBarIconCaption));
        labelView.setTextColor(0xB3FFFFFF);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        statusBar.addView(labelView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));

        setOnLongClickListener(v -> {
            testNotificationAction.run();
            return true;
        });
        updateSilhouette();
    }

    public void updateSilhouette() {
        silhouetteView.setImageResource(LauncherIconController.resolveNotificationIconResId(NaConfig.INSTANCE.getNotificationIcon().Int()));
    }
}
