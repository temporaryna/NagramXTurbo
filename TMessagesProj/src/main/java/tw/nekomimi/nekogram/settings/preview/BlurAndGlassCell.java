package tw.nekomimi.nekogram.settings.preview;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Color;
import android.os.Build;

import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BatteryDrawable;
import org.telegram.ui.Components.BulletinFactory;

import tw.nekomimi.nekogram.config.CellGroup;
import tw.nekomimi.nekogram.config.cell.AbstractConfigCell;

/** The Turbo switch over the chat blur and the liquid glass: one row for both of the power saving's checkboxes. */
public class BlurAndGlassCell extends TextCheckCell {

    /**
     * The device shows the liquid glass checkbox: must match the condition of LiteModeSettingsActivity,
     * which adds FLAG_LIQUID_GLASS to its list. It is inline upstream and not exposed as a helper.
     */
    public static final boolean IS_GLASS_SUPPORTED = Build.VERSION.SDK_INT >= 33 && (SharedConfig.getDevicePerformanceClass() >= SharedConfig.PERFORMANCE_CLASS_AVERAGE || BuildVars.DEBUG_PRIVATE_VERSION);

    private final CellGroup cellGroup;
    private final AbstractConfigCell row;

    /**
     * The device runs neither: the power saving settings hide both checkboxes then, so the row has nothing to switch.
     */
    public static boolean isAvailable() {
        return SharedConfig.canBlurChat() || IS_GLASS_SUPPORTED;
    }

    public BlurAndGlassCell(Context context, CellGroup cellGroup, AbstractConfigCell row) {
        super(context);
        this.cellGroup = cellGroup;
        this.row = row;
        setOnClickListener(v -> {
            if (LiteMode.isPowerSaverApplied()) {
                // the power saving holds the flags: the same bulletin its own screen shows
                BulletinFactory.of(cellGroup.thisFragment)
                        .createSimpleBulletin(new BatteryDrawable(.1f, Color.WHITE, Theme.getColor(Theme.key_dialogSwipeRemove), 1.3f), getString(R.string.LiteBatteryRestricted))
                        .show();
                return;
            }
            final boolean enabled = isOn();
            // only the flags this device has: the other one is not shown anywhere and stays as it was
            if (SharedConfig.canBlurChat()) {
                LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, !enabled);
            }
            if (IS_GLASS_SUPPORTED) {
                LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, !enabled);
            }
            setChecked(isOn());
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setTextAndValueAndCheck(getString(R.string.BlurAndGlass), getString(R.string.BlurAndGlassAbout), isOn(), false, cellGroup.needSetDivider(row));
    }

    /** What the blur and the glass actually do: isEnabled() leaves FLAG_CHAT_BLUR out below the SDK that has RenderEffect. */
    private static boolean isOn() {
        return SharedConfig.canBlurChat() && LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)
                || IS_GLASS_SUPPORTED && LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);
    }
}
