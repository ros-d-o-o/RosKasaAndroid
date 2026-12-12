package si.ros.RosKasa.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import si.ros.RosKasa.R;

public class QuickKeyAdapter extends RecyclerView.Adapter<QuickKeyAdapter.ViewHolder> {

    public interface OnKeyClickListener {
        void onKeyClick(QuickKey key);
    }

    public static class QuickKey {
        public String title;
        public boolean isCategory;
        public boolean isBack;
        public String categoryGroup;
        public Integer categoryTargetId;
        public double price;
        public int tipkaId;
        public int nivo4Id;
        public int nacinProdaje;
        public double polnjenje;
        public int paket;
        public double ep;
        public Integer barva;
        public Integer dodatekId;
        public int kolicina;

        public QuickKey(String title, boolean isCategory, boolean isBack, String categoryGroup, double price) {
            this.title = title;
            this.isCategory = isCategory;
            this.isBack = isBack;
            this.categoryGroup = categoryGroup;
            this.price = price;
            this.nivo4Id = 0;
            this.nacinProdaje = 0;
            this.polnjenje = 1.0;
            this.paket = 0;
            this.ep = 1.0;
            this.barva = null;
            this.dodatekId = null;
            this.kolicina = 1;
        }
    }

    private int minKeys = 25; // Portrait: 5 x 5 = 25, Landscape: 7 x 5 = 35 (minimalno število; več tipk se skrola)
    private int spanCount = 5;
    private List<QuickKey> keys = new ArrayList<>();
    private final OnKeyClickListener listener;

    public QuickKeyAdapter(OnKeyClickListener listener) {
        this.listener = listener;
    }

    public void setMaxKeys(int maxKeys) {
        this.minKeys = maxKeys;
    }

    public void setSpanCount(int spanCount) {
        this.spanCount = Math.max(1, spanCount);
    }

    public void setKeys(List<QuickKey> inputKeys) {
        List<QuickKey> list = new ArrayList<>(inputKeys != null ? inputKeys : new ArrayList<>());
        int targetCount = Math.max(minKeys, list.size());
        if (spanCount > 1 && targetCount % spanCount != 0) {
            targetCount = ((targetCount / spanCount) + 1) * spanCount;
        }
        while (list.size() < targetCount) {
            list.add(new QuickKey("", false, false, null, 0));
        }
        this.keys = list;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quick_key, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        QuickKey key = keys.get(position);
        if (key == null || key.title == null || key.title.trim().isEmpty()) {
            holder.btnKey.setText("");
            holder.btnKey.setVisibility(View.VISIBLE);
            holder.btnKey.setEnabled(false);
            holder.btnKey.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#262A2D")));
            holder.btnKey.setOnClickListener(null);
            return;
        }

        holder.btnKey.setEnabled(true);
        holder.btnKey.setVisibility(View.VISIBLE);
        String displayTitle = key.title;
        if (!key.isBack && !key.isCategory && key.ep > 0 && Math.abs(key.ep - 1.0) > 1e-6) {
            String epStr = String.valueOf(key.ep).replace('.', ',');
            if (epStr.endsWith(",0")) epStr = epStr.substring(0, epStr.length() - 2);
            displayTitle = key.title + " [" + epStr + "]";
        }
        holder.btnKey.setText(displayTitle);

        if (key.isBack) {
            holder.btnKey.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#B71C1C"))); // Dark Red for Back
            holder.btnKey.setTextColor(Color.WHITE);
        } else {
            int barvaId = key.barva != null ? key.barva : 0;
            int androidColor = convertDelphiColor(barvaId);
            holder.btnKey.setBackgroundTintList(ColorStateList.valueOf(androidColor));
            double lum = 0.299 * Color.red(androidColor) + 0.587 * Color.green(androidColor) + 0.114 * Color.blue(androidColor);
            holder.btnKey.setTextColor(lum > 100 ? Color.BLACK : Color.WHITE);
        }

        holder.btnKey.setOnClickListener(v -> {
            if (listener != null) listener.onKeyClick(key);
        });
    }

    @Override
    public int getItemCount() {
        return keys.size();
    }

    /**
     * Pretvori vrednost stolpca HITRE_TIPKE.BARVA v Android ARGB barvo.
     * Skladno z Delphi RosKasaMobile (DataFormInterface.ReturnColor / Globals.ReturnColor)
     * je BARVA šifra barve 1..37 (0 ali ostale majhne vrednosti -> Silver #C0C0C0).
     */
    private static int convertDelphiColor(int colorVal) {
        if (colorVal >= 0 && colorVal <= 255) {
            return returnDelphiPaletteColor(colorVal);
        }
        // Če ima že nastavljen alpha kanal (npr. ARGB iz FMX), ga uporabimo neposredno
        if ((colorVal & 0xFF000000) != 0) {
            return colorVal;
        }
        // Sicer je VCL TColor v formatu 0x00BBGGRR
        int r = colorVal & 0xFF;
        int g = (colorVal >> 8) & 0xFF;
        int b = (colorVal >> 16) & 0xFF;
        return Color.rgb(r, g, b);
    }

    /**
     * 1-na-1 preslikava Delphi FMX funkcije ReturnColor(id: Integer): TAlphaColor
     * (DataFormInterface.pas / Globals.pas).
     */
    private static int returnDelphiPaletteColor(int id) {
        switch (id) {
            case 1:  return 0xFFCD853F; // Peru
            case 2:  return 0xFFD2691E; // Chocolate
            case 3:  return 0xFF8FBC8F; // DarkSeaGreen
            case 4:  return 0xFF2E8B57; // SeaGreen
            case 5:  return 0xFF3CB371; // MediumSeaGreen
            case 6:  return 0xFF808080; // DkGray
            case 7:  return 0xFFA0A0A4; // MedGray
            case 8:  return 0xFFC0C0C0; // LtGray
            case 9:  return 0xFF6A5ACD; // SlateBlue
            case 10: return 0xFF7B68EE; // MediumSlateBlue
            case 11: return 0xFF4169E1; // RoyalBlue
            case 12: return 0xFFFFA07A; // LightSalmon
            case 13: return 0xFFBDB76B; // DarkKhaki
            case 14: return 0xFF008B8B; // DarkCyan
            case 15: return 0xFFDC143C; // Crimson
            case 16: return 0xFF7B68EE; // MediumSlateBlue
            case 17: return 0xFF9370DB; // MediumPurple
            case 18: return 0xFFDC143C; // Crimson
            case 19: return 0xFF8A2BE2; // BlueViolet
            case 20: return 0xFFFF69B4; // HotPink
            case 21: return 0xFFFF0000; // Red
            case 22: return 0xFFFA8072; // Salmon
            case 23: return 0xFFF5F5F5; // WhiteSmoke
            case 24: return 0xFFB0C4DE; // LightSteelBlue
            case 25: return 0xFFFF4500; // OrangeRed
            case 26: return 0xFF7FFFD4; // Aquamarine
            case 27: return 0xFF008000; // Green
            case 28: return 0xFFFFFF00; // Yellow
            case 29: return 0xFF8B0000; // DarkRed
            case 30: return 0xFFFFFFFF; // White
            case 31: return 0xFFC0C0C0; // Silver
            case 32: return 0xFF66CDAA; // MediumAquamarine
            case 33: return 0xFFFFD700; // Gold
            case 34: return 0xFF6495ED; // CornflowerBlue
            case 35: return 0xFFD3D3D3; // LightGrey
            case 36: return 0xFF87CEFA; // LightSkyBlue
            case 37: return 0xFFD3D3D3; // LightGrey
            default: return 0xFFC0C0C0; // Silver
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        Button btnKey;

        ViewHolder(View itemView) {
            super(itemView);
            btnKey = itemView.findViewById(R.id.btnQuickKey);
        }
    }
}
