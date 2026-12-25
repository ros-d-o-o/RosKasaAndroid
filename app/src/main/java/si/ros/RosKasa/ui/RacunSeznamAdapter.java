package si.ros.RosKasa.ui;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import si.ros.RosKasa.Globals;
import si.ros.RosKasa.R;
import si.ros.RosKasa.models.OsebaTp;
import si.ros.RosKasa.models.RacunSeznamItem;

public class RacunSeznamAdapter extends RecyclerView.Adapter<RacunSeznamAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(RacunSeznamItem item, int position);
        void onItemDoubleClick(RacunSeznamItem item, int position);
    }

    private List<RacunSeznamItem> items = new ArrayList<>();
    private int selectedPosition = -1;
    private OnItemClickListener listener;
    private long lastClickTime = 0;

    public RacunSeznamAdapter(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<RacunSeznamItem> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        this.selectedPosition = -1;
        notifyDataSetChanged();
    }

    public RacunSeznamItem getSelectedItem() {
        if (selectedPosition >= 0 && selectedPosition < items.size()) {
            return items.get(selectedPosition);
        }
        return null;
    }

    public int getSelectedPosition() {
        return selectedPosition;
    }

    public int selectByRacunId(int racunId) {
        if (racunId <= 0) return -1;
        for (int i = 0; i < items.size(); i++) {
            RacunSeznamItem it = items.get(i);
            if (it != null && it.getRacunId() == racunId) {
                selectedPosition = i;
                notifyDataSetChanged();
                return i;
            }
        }
        return -1;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_racun_seznam, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RacunSeznamItem item = items.get(position);
        Globals g = Globals.getInstance();
        int kasiralId = item.getKasiral() != null ? item.getKasiral() : 0;
        boolean isMy = kasiralId > 0 && kasiralId == g.getTekocaOsebaId();
        boolean isOpenStatus1 = item.getStatus() != null && item.getStatus() == 1;
        BigDecimal effPlacano = g.resolveEffectivePlacano(item);
        boolean isPolnoPlacan = g.isEffectivelyPlacan(item);
        boolean isDelnoPlacan = g.isEffectivelyDelnoPlacan(item);
        String formattedPlacano = String.format(Locale.getDefault(), "%.2f €", effPlacano);

        String ownerLabel = resolveOwnerLabel(kasiralId);
        String naslovRacuna = ownerLabel.isEmpty()
                ? ("Račun #" + item.getRacunId())
                : ("Račun #" + item.getRacunId() + "  [" + ownerLabel + "]");
        holder.tvRacunId.setText(naslovRacuna);
        holder.tvMarker.setText("Miza: " + (item.getMarker() != null ? item.getMarker() : "-"));

        String statusDesc = item.getStatusDescription();
        int baseBg;

        if (isOpenStatus1) {
            if (isPolnoPlacan) {
                holder.tvZnesek.setText(item.getFormattedZnesek() + " ✓");
                holder.tvZnesek.setTextColor(Color.parseColor("#E8F5E9"));
                statusDesc = statusDesc + " • Plačano: " + formattedPlacano + " ✓";
                baseBg = Color.parseColor("#2E7D32"); // Zelena - v celoti plačano / pripravljeno za izpis
            } else if (isDelnoPlacan) {
                holder.tvZnesek.setText(item.getFormattedZnesek());
                holder.tvZnesek.setTextColor(Color.parseColor("#FFF8E1"));
                BigDecimal zn = item.getZnesek() != null ? item.getZnesek() : BigDecimal.ZERO;
                BigDecimal ostanek = zn.subtract(effPlacano);
                if (ostanek.compareTo(BigDecimal.ZERO) > 0) {
                    statusDesc = String.format(Locale.getDefault(), "%s • Plačano: %.2f € (še %.2f €)",
                            statusDesc, effPlacano, ostanek);
                } else {
                    statusDesc = statusDesc + " • Plačano: " + formattedPlacano;
                }
                baseBg = Color.parseColor("#EF6C00"); // Oranžna - delno plačano / zaklenjeno naročilo
            } else {
                holder.tvZnesek.setText(item.getFormattedZnesek());
                holder.tvZnesek.setTextColor(Color.WHITE);
                if (item.isPlacanoPresentInSoap()) {
                    statusDesc = statusDesc + " • Plačano: " + formattedPlacano;
                }
                if (isMy) {
                    baseBg = Color.parseColor("#1565C0"); // Modra - moj račun
                } else if (kasiralId > 0) {
                    baseBg = Color.parseColor("#B71C1C"); // Rdeča - račun drugega natakarja
                } else {
                    baseBg = Color.parseColor("#333333");
                }
            }
        } else {
            holder.tvZnesek.setText(item.getFormattedZnesek());
            holder.tvZnesek.setTextColor(Color.parseColor("#E8F5E9"));
            if (item.isPlacanoPresentInSoap()) {
                statusDesc = statusDesc + " • Plačano: " + formattedPlacano;
            }
            if (isMy) {
                baseBg = Color.parseColor("#1565C0");
            } else if (kasiralId > 0) {
                baseBg = Color.parseColor("#B71C1C");
            } else {
                baseBg = Color.parseColor("#333333");
            }
        }
        holder.tvStatus.setText(statusDesc);

        boolean isSelected = (position == selectedPosition);
        float density = holder.itemView.getResources().getDisplayMetrics().density;
        GradientDrawable bgDrawable = new GradientDrawable();
        bgDrawable.setColor(baseBg);
        bgDrawable.setCornerRadius(6f * density);
        if (isSelected) {
            // Izrazit rumeni okvir okoli označenega/aktivnega računa (ohrani osnovno statusno barvo vrstice)
            bgDrawable.setStroke(Math.round(4f * density), Color.parseColor("#FFEB3B"));
            holder.itemView.setAlpha(1.0f);
            holder.tvMarker.setTextColor(Color.parseColor("#FFF9C4"));
        } else {
            holder.itemView.setAlpha(0.90f);
            holder.tvMarker.setTextColor(Color.parseColor("#CCCCCC"));
        }
        int padL = holder.itemView.getPaddingLeft();
        int padT = holder.itemView.getPaddingTop();
        int padR = holder.itemView.getPaddingRight();
        int padB = holder.itemView.getPaddingBottom();
        holder.itemView.setBackground(bgDrawable);
        holder.itemView.setPadding(padL, padT, padR, padB);

        holder.itemView.setOnClickListener(v -> {
            long clickTime = System.currentTimeMillis();
            int currentPos = holder.getAdapterPosition();
            if (currentPos == RecyclerView.NO_POSITION) return;

            selectedPosition = currentPos;
            notifyDataSetChanged();

            if (clickTime - lastClickTime < 400) {
                // Double tap detected
                if (listener != null) {
                    listener.onItemDoubleClick(item, currentPos);
                }
            } else {
                // Single tap
                if (listener != null) {
                    listener.onItemClick(item, currentPos);
                }
            }
            lastClickTime = clickTime;
        });
    }

    private String resolveOwnerLabel(Integer kasiralId) {
        if (kasiralId == null || kasiralId <= 0) return "";
        for (OsebaTp o : Globals.getInstance().getCachedOsebje()) {
            if (o != null && o.getOsebaId() == kasiralId) {
                String naziv = o.getNaziv();
                String ini = o.getInicialke();
                if (naziv != null && !naziv.trim().isEmpty()) {
                    return naziv.trim();
                }
                if (ini != null && !ini.trim().isEmpty()) {
                    return ini.trim();
                }
                break;
            }
        }
        return String.valueOf(kasiralId);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvRacunId, tvMarker, tvZnesek, tvStatus;

        ViewHolder(View itemView) {
            super(itemView);
            tvRacunId = itemView.findViewById(R.id.tvRacunId);
            tvMarker = itemView.findViewById(R.id.tvMarker);
            tvZnesek = itemView.findViewById(R.id.tvZnesek);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}
