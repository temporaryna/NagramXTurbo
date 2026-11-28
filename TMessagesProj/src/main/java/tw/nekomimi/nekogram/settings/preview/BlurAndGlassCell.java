package tw.nekomimi.nekogram.settings.preview;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;

import org.telegram.messenger.LiteMode;
import org.telegram.messenger.R;
import org.telegram.ui.Cells.TextCheckCell;

import tw.nekomimi.nekogram.config.CellGroup;
import tw.nekomimi.nekogram.config.cell.AbstractConfigCell;

public class BlurAndGlassCell extends TextCheckCell {

    private final CellGroup cellGroup;
    private final AbstractConfigCell row;

    public BlurAndGlassCell(Context context, CellGroup cellGroup, AbstractConfigCell row) {
        super(context);
        this.cellGroup = cellGroup;
        this.row = row;
        setOnClickListener(v -> {
            boolean enabled = LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR) || LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);
            LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, !enabled);
            LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, !enabled);
            setChecked(!enabled);
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        boolean enabled = LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR) || LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);
        setTextAndValueAndCheck(getString(R.string.BlurAndGlass), getString(R.string.BlurAndGlassAbout), enabled, false, cellGroup.needSetDivider(row));
    }
}
