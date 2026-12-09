package tw.nekomimi.nekogram.settings.preview;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CheckBoxSquare;
import org.telegram.ui.Components.LayoutHelper;

import tw.nekomimi.nekogram.config.CellGroup;
import tw.nekomimi.nekogram.config.ConfigItem;
import xyz.nextalone.nagram.NaConfig;

public class SaveDeletedCategoriesCell extends LinearLayout {

    private static final int CATEGORY_COUNT = 5;
    private static final int CHECKBOX_ZONE_DP = 44;
    private static final int CHECKBOX_RIPPLE_RADIUS_DP = 16;
    private static final int CHECKBOX_SIZE_DP = 18;
    private static final int CATEGORY_ROW_START_DP = 35;
    private static final int CATEGORY_NAME_INDENT_DP = 14;
    private static final int CATEGORY_ROW_HEIGHT_DP = 50;

    private final CellGroup cellGroup;
    private final Theme.ResourcesProvider resourcesProvider;

    private final int[] categoryNameKeys = {
            R.string.SaveDeletedCategoryPrivateChats,
            R.string.SaveDeletedCategoryPublicChannels,
            R.string.SaveDeletedCategoryPrivateChannels,
            R.string.SaveDeletedCategoryPublicGroups,
            R.string.SaveDeletedCategoryPrivateGroups
    };
    private final ConfigItem[] textConfigItems = {
            NaConfig.INSTANCE.getSaveDeletedInPrivateChats(),
            NaConfig.INSTANCE.getSaveDeletedInPublicChannels(),
            NaConfig.INSTANCE.getSaveDeletedInPrivateChannels(),
            NaConfig.INSTANCE.getSaveDeletedInPublicGroups(),
            NaConfig.INSTANCE.getSaveDeletedInPrivateGroups()
    };
    private final ConfigItem[] mediaConfigItems = {
            NaConfig.INSTANCE.getSaveMediaInPrivateChats(),
            NaConfig.INSTANCE.getSaveMediaInPublicChannels(),
            NaConfig.INSTANCE.getSaveMediaInPrivateChannels(),
            NaConfig.INSTANCE.getSaveMediaInPublicGroups(),
            NaConfig.INSTANCE.getSaveMediaInPrivateGroups()
    };
    private final View[] mediaZones = new View[CATEGORY_COUNT];
    private final CheckBoxSquare[] textCheckBoxes = new CheckBoxSquare[CATEGORY_COUNT];
    private final CheckBoxSquare[] mediaCheckBoxes = new CheckBoxSquare[CATEGORY_COUNT];

    public SaveDeletedCategoriesCell(Context context, CellGroup cellGroup, Theme.ResourcesProvider provider) {
        super(context);
        this.cellGroup = cellGroup;
        resourcesProvider = provider;
        setOrientation(VERTICAL);
        addView(buildCaptionsRow(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        for (int index = 0; index < CATEGORY_COUNT; index++) {
            addView(buildCategoryRow(context, index), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, CATEGORY_ROW_HEIGHT_DP));
        }
    }

    private LinearLayout buildCaptionsRow(Context context) {
        LinearLayout captionsRow = new LinearLayout(context);
        captionsRow.setClickable(true);
        captionsRow.setOrientation(HORIZONTAL);
        captionsRow.setPaddingRelative(AndroidUtilities.dp(21), AndroidUtilities.dp(6), AndroidUtilities.dp(21), 0);
        View spacer = new View(context);
        captionsRow.addView(spacer, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        captionsRow.addView(buildCaptionText(context, R.string.SaveDeletedColumnText), LayoutHelper.createLinear(CHECKBOX_ZONE_DP, LayoutHelper.WRAP_CONTENT));
        captionsRow.addView(buildCaptionText(context, R.string.SaveDeletedColumnMedia), LayoutHelper.createLinear(CHECKBOX_ZONE_DP, LayoutHelper.WRAP_CONTENT));
        return captionsRow;
    }

    private TextView buildCaptionText(Context context, int stringKey) {
        TextView caption = new TextView(context);
        AndroidUtilities.applyCustomRegularFont(caption);
        caption.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        caption.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText3));
        caption.setGravity(Gravity.CENTER);
        caption.setSingleLine(true);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        caption.setText(getString(stringKey));
        return caption;
    }

    private LinearLayout buildCategoryRow(Context context, int index) {
        LinearLayout categoryRow = new LinearLayout(context) {
            @Override
            protected void onDraw(Canvas canvas) {
                canvas.drawLine(LocaleController.isRTL ? 0 : AndroidUtilities.dp(CATEGORY_ROW_START_DP), getMeasuredHeight() - 1, getMeasuredWidth() - (LocaleController.isRTL ? AndroidUtilities.dp(CATEGORY_ROW_START_DP) : 0), getMeasuredHeight() - 1, Theme.dividerPaint);
            }
        };
        categoryRow.setWillNotDraw(false);
        categoryRow.setClickable(true);
        categoryRow.setOrientation(HORIZONTAL);
        categoryRow.setGravity(Gravity.CENTER_VERTICAL);
        categoryRow.setPaddingRelative(AndroidUtilities.dp(21), 0, AndroidUtilities.dp(21), 0);
        TextView name = new TextView(context);
        AndroidUtilities.applyCustomRegularFont(name);
        name.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        name.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setText(getString(categoryNameKeys[index]));
        LinearLayout.LayoutParams nameParams = LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f);
        nameParams.setMarginStart(AndroidUtilities.dp(CATEGORY_NAME_INDENT_DP));
        categoryRow.addView(name, nameParams);
        View textZone = buildCheckBoxZone(context, index, true);
        mediaZones[index] = buildCheckBoxZone(context, index, false);
        categoryRow.addView(textZone, LayoutHelper.createLinear(CHECKBOX_ZONE_DP, LayoutHelper.MATCH_PARENT));
        categoryRow.addView(mediaZones[index], LayoutHelper.createLinear(CHECKBOX_ZONE_DP, LayoutHelper.MATCH_PARENT));
        return categoryRow;
    }

    private View buildCheckBoxZone(Context context, int index, boolean isTextColumn) {
        FrameLayout zone = new FrameLayout(context);
        zone.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_CIRCLE_20DP, AndroidUtilities.dp(CHECKBOX_RIPPLE_RADIUS_DP)));
        String columnLabel = getString(isTextColumn ? R.string.SaveDeletedColumnText : R.string.SaveDeletedColumnMedia);
        zone.setContentDescription(columnLabel + ": " + getString(categoryNameKeys[index]));
        zone.setFocusable(true);
        CheckBoxSquare checkBox = new CheckBoxSquare(context, false, resourcesProvider);
        checkBox.setDuplicateParentStateEnabled(false);
        checkBox.setFocusable(false);
        checkBox.setClickable(false);
        zone.addView(checkBox, LayoutHelper.createFrame(CHECKBOX_SIZE_DP, CHECKBOX_SIZE_DP, Gravity.CENTER));
        if (isTextColumn) {
            textCheckBoxes[index] = checkBox;
            zone.setOnClickListener(v -> {
                if (!v.isEnabled()) return;
                onTextZoneClicked(index);
            });
        } else {
            mediaCheckBoxes[index] = checkBox;
            zone.setOnClickListener(v -> {
                if (!v.isEnabled()) return;
                onMediaZoneClicked(index);
            });
        }
        return zone;
    }

    private void onTextZoneClicked(int index) {
        ConfigItem textConfigItem = textConfigItems[index];
        ConfigItem mediaConfigItem = mediaConfigItems[index];
        if (textConfigItem.Bool()) {
            mediaConfigItem.setConfigBool(false);
            textConfigItem.setConfigBool(false);
        } else {
            textConfigItem.setConfigBool(true);
        }
        bindStates();
        cellGroup.runCallback(textConfigItem.getKey(), textConfigItem.Bool());
    }

    private void onMediaZoneClicked(int index) {
        ConfigItem textConfigItem = textConfigItems[index];
        ConfigItem mediaConfigItem = mediaConfigItems[index];
        if (!textConfigItem.Bool()) {
            textConfigItem.setConfigBool(true);
            mediaConfigItem.setConfigBool(true);
        } else {
            mediaConfigItem.toggleConfigBool();
        }
        bindStates();
        cellGroup.runCallback(mediaConfigItem.getKey(), mediaConfigItem.Bool());
    }

    public void bindStates() {
        boolean isSaveEnabled = NaConfig.INSTANCE.getEnableSaveDeletedMessages().Bool();
        boolean isMediaColumnEnabled = NaConfig.INSTANCE.getMessageSavingSaveMedia().Bool();
        setAlpha(isSaveEnabled ? 1f : 0.5f);
        for (int index = 0; index < CATEGORY_COUNT; index++) {
            boolean isTextChecked = textConfigItems[index].Bool();
            textCheckBoxes[index].setChecked(isTextChecked, false);
            mediaCheckBoxes[index].setChecked(mediaConfigItems[index].Bool() && isTextChecked, false);
            mediaZones[index].setEnabled(isSaveEnabled && isMediaColumnEnabled);
            mediaZones[index].setAlpha(!isSaveEnabled || isMediaColumnEnabled ? 1f : 0.5f);
        }
    }
}
