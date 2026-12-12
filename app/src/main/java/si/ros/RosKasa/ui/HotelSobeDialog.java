package si.ros.RosKasa.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import si.ros.RosKasa.AppPreferences;
import si.ros.RosKasa.Globals;
import si.ros.RosKasa.MainActivity;
import si.ros.RosKasa.R;
import si.ros.RosKasa.models.KartprijTp;
import si.ros.RosKasa.nfc.NfcHelper;
import si.ros.RosKasa.soap.RosKasaSoapClient;

public class HotelSobeDialog {

    public interface OnHotelSobaSelectedListener {
        void onHotelSobaSelected(KartprijTp selectedRoom);
    }

    public static void show(Context context, BigDecimal zaplacilo, OnHotelSobaSelectedListener listener) {
        showInternal(context, zaplacilo, false, listener);
    }

    public static void showForAkcijaKuponi(Context context, OnHotelSobaSelectedListener listener) {
        showInternal(context, null, true, listener);
    }

    private static void showInternal(Context context, BigDecimal zaplacilo, boolean forAkcijaKuponi, OnHotelSobaSelectedListener listener) {
        Dialog dialog = new Dialog(context, R.style.DialogFullScreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_hotel_sobe);
        dialog.setCancelable(true);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        UiInsetHelper.applySafePadding(dialog);

        TextView tvZnesek = dialog.findViewById(R.id.tvHotelZnesekSubtitle);
        if (forAkcijaKuponi) {
            tvZnesek.setText("Izbira gosta hotela za pregled kuponov in akcij");
        } else if (zaplacilo != null) {
            tvZnesek.setText(String.format(Locale.getDefault(), "Znesek bremenitve: %.2f €", zaplacilo));
        }

        EditText etSearch = dialog.findViewById(R.id.etSearchSobe);
        Button btnSearch = dialog.findViewById(R.id.btnSearchSobe);
        Button btnSearchDest = dialog.findViewById(R.id.btnSearchDestinacija);
        Button btnSkupine = dialog.findViewById(R.id.btnHotelSkupine);
        Button btnObroki = dialog.findViewById(R.id.btnHotelObroki);
        ProgressBar pbLoading = dialog.findViewById(R.id.pbSobeLoading);
        TextView tvEmptyMessage = dialog.findViewById(R.id.tvEmptySobeMessage);
        RecyclerView rvSobe = dialog.findViewById(R.id.rvSobe);
        Button btnCancel = dialog.findViewById(R.id.btnSobeCancel);
        Button btnPotrdi = dialog.findViewById(R.id.btnSobePotrdi);

        Globals globals = Globals.getInstance();
        if (globals.getHisDestinacija() > 0) {
            btnSearchDest.setVisibility(View.VISIBLE);
        }

        if (forAkcijaKuponi) {
            if (btnSkupine != null) btnSkupine.setVisibility(View.GONE);
            if (btnObroki != null) btnObroki.setVisibility(View.GONE);
        }

        List<KartprijTp> sobeList = new ArrayList<>();
        final KartprijTp[] selectedItem = {null};

        SobeAdapter adapter = new SobeAdapter(sobeList, item -> {
            if (!forAkcijaKuponi && item.isBlokadaHK()) {
                Toast.makeText(context, "Soba / gost ima blokado hotel kredit (Blokada HK)!", Toast.LENGTH_SHORT).show();
                selectedItem[0] = null;
                btnPotrdi.setEnabled(false);
            } else {
                selectedItem[0] = item;
                btnPotrdi.setEnabled(true);
                if (item.getHisCenikAi() > 0) {
                    btnPotrdi.setText("Potrdi (Skupina: " + item.getImeGosta() + ")");
                } else {
                    String guest = (item.getImeGosta() != null && !item.getImeGosta().isEmpty()) ? (" - " + item.getImeGosta()) : "";
                    btnPotrdi.setText("Potrdi (Soba " + item.getProstorId() + guest + ")");
                }
            }
        });

        rvSobe.setLayoutManager(new LinearLayoutManager(context));
        rvSobe.setAdapter(adapter);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Handler mainHandler = new Handler(Looper.getMainLooper());
        AppPreferences prefs = new AppPreferences(context);

        Runnable performSearch = () -> {
            String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
            if (query.isEmpty()) {
                Toast.makeText(context, "Vnesite številko sobe ali priimek za iskanje!", Toast.LENGTH_SHORT).show();
                return;
            }

            pbLoading.setVisibility(View.VISIBLE);
            tvEmptyMessage.setVisibility(View.GONE);
            rvSobe.setVisibility(View.GONE);
            selectedItem[0] = null;
            btnPotrdi.setEnabled(false);

            executor.execute(() -> {
                try {
                    String serverUrl = prefs.getServerUrl();
                    String token = prefs.getToken();
                    int obratId = globals.getHisObrat();
                    int destinacijaId = globals.getHisDestinacija();
                    String hisObrati = globals.getHisObrati();
                    int racId = (globals.getCurrentRacun() != null) ? globals.getCurrentRacun().getRacunId() : 0;
                    globals.vpisiKronologijoDebugL1(serverUrl, token, prefs.getMobileId(),
                            "Hotel kredit iskanje: " + query + (racId > 0 ? " R:" + racId : ""),
                            globals.getTekocaOsebaId(), globals.getTocilnicaId());

                    List<KartprijTp> results = RosKasaSoapClient.getKartprij(
                            serverUrl, token, query, obratId, destinacijaId, hisObrati, false, forAkcijaKuponi
                    );

                    globals.vpisiKronologijoDebugL1(serverUrl, token, prefs.getMobileId(),
                            "Hotel kredit rezultat za iskanje: " + query + " zadetkov: " + (results != null ? results.size() : 0) + (racId > 0 ? " R:" + racId : ""),
                            globals.getTekocaOsebaId(), globals.getTocilnicaId());

                    mainHandler.post(() -> {
                        pbLoading.setVisibility(View.GONE);
                        sobeList.clear();
                        if (results != null && !results.isEmpty()) {
                            sobeList.addAll(results);
                            adapter.notifyDataSetChanged();
                            rvSobe.setVisibility(View.VISIBLE);
                            tvEmptyMessage.setVisibility(View.GONE);
                        } else {
                            rvSobe.setVisibility(View.GONE);
                            tvEmptyMessage.setVisibility(View.VISIBLE);
                            tvEmptyMessage.setText("Ni najdenih aktivnih sob za: \"" + query + "\"");
                        }
                    });
                } catch (Exception e) {
                    mainHandler.post(() -> {
                        pbLoading.setVisibility(View.GONE);
                        tvEmptyMessage.setVisibility(View.VISIBLE);
                        tvEmptyMessage.setText("Napaka pri iskanju sob: " + e.getMessage());
                        Toast.makeText(context, "Napaka SOAP getKartprij: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                }
            });
        };

        btnSearch.setOnClickListener(v -> performSearch.run());

        btnSearchDest.setOnClickListener(v -> {
            String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
            if (query.isEmpty()) {
                Toast.makeText(context, "Vnesite številko sobe ali priimek za iskanje!", Toast.LENGTH_SHORT).show();
                return;
            }

            pbLoading.setVisibility(View.VISIBLE);
            tvEmptyMessage.setVisibility(View.GONE);
            rvSobe.setVisibility(View.GONE);
            selectedItem[0] = null;
            btnPotrdi.setEnabled(false);

            int racId = (globals.getCurrentRacun() != null) ? globals.getCurrentRacun().getRacunId() : 0;
            globals.vpisiKronologijoDebugL1(prefs.getServerUrl(), prefs.getToken(), prefs.getMobileId(),
                    "Hotel kredit iskanje : " + globals.getHisDestinacija() + " Iskanje: " + query + (racId > 0 ? " R:" + racId : ""),
                    globals.getTekocaOsebaId(), globals.getTocilnicaId());

            executor.execute(() -> {
                try {
                    String serverUrl = prefs.getServerUrl();
                    String token = prefs.getToken();
                    int obratId = globals.getHisObrat();
                    Integer destinacijaId = globals.getHisDestinacija();
                    String hisObrati = globals.getHisObrati();

                    List<KartprijTp> results = RosKasaSoapClient.getKartprij(
                            serverUrl, token, query, obratId, destinacijaId, hisObrati, true, forAkcijaKuponi
                    );

                    globals.vpisiKronologijoDebugL1(serverUrl, token, prefs.getMobileId(),
                            "Hotel kredit rezultat za iskanje (destinacija): " + query + " zadetkov: " + (results != null ? results.size() : 0) + (racId > 0 ? " R:" + racId : ""),
                            globals.getTekocaOsebaId(), globals.getTocilnicaId());

                    mainHandler.post(() -> {
                        pbLoading.setVisibility(View.GONE);
                        sobeList.clear();
                        if (results != null && !results.isEmpty()) {
                            sobeList.addAll(results);
                            adapter.notifyDataSetChanged();
                            rvSobe.setVisibility(View.VISIBLE);
                            tvEmptyMessage.setVisibility(View.GONE);
                        } else {
                            rvSobe.setVisibility(View.GONE);
                            tvEmptyMessage.setVisibility(View.VISIBLE);
                            tvEmptyMessage.setText("Ni najdenih aktivnih sob na destinaciji za: \"" + query + "\"");
                        }
                    });
                } catch (Exception e) {
                    mainHandler.post(() -> {
                        pbLoading.setVisibility(View.GONE);
                        tvEmptyMessage.setVisibility(View.VISIBLE);
                        tvEmptyMessage.setText("Napaka pri iskanju sob: " + e.getMessage());
                    });
                }
            });
        });

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                performSearch.run();
                return true;
            }
            return false;
        });

        // Gumb SKUPINE (getListaSkupin -> HIS_CENIK_AI), viden samo pri SKUPINENASOBO=D (Delphi FormSobe.pas)
        if (btnSkupine != null) {
            btnSkupine.setVisibility(globals.isSkupineNaSobo() ? View.VISIBLE : View.GONE);
            btnSkupine.setOnClickListener(v -> {
                pbLoading.setVisibility(View.VISIBLE);
                tvEmptyMessage.setVisibility(View.GONE);
                rvSobe.setVisibility(View.GONE);
                selectedItem[0] = null;
                btnPotrdi.setEnabled(false);

                executor.execute(() -> {
                    try {
                        List<Integer> obratiList = new ArrayList<>();
                        String hisObrati = globals.getHisObrati();
                        if (hisObrati != null && !hisObrati.trim().isEmpty()) {
                            for (String part : hisObrati.split("[,;\\s]+")) {
                                try {
                                    int id = Integer.parseInt(part.trim());
                                    if (id > 0) obratiList.add(id);
                                } catch (Exception ignored) {}
                            }
                        }
                        if (obratiList.isEmpty() && globals.getHisObrat() > 0) {
                            obratiList.add(globals.getHisObrat());
                        }

                        List<RosKasaSoapClient.SkupinaItem> skupine = RosKasaSoapClient.getListaSkupin(
                                prefs.getServerUrl(), prefs.getToken(), obratiList);

                        List<KartprijTp> mapped = new ArrayList<>();
                        if (skupine != null) {
                            for (RosKasaSoapClient.SkupinaItem s : skupine) {
                                KartprijTp k = new KartprijTp();
                                k.setHisCenikAi(s.cenikAi);
                                k.setPrijavaId(0);
                                k.setProstorId(s.cenikAi);
                                k.setImeGosta(s.skupinaNaziv);
                                k.setNazivStoritve(s.storitevNaziv + (s.steviloGostov > 0 ? " (" + s.steviloGostov + " gostov)" : ""));
                                k.setNazivStrm("SKUPINA (Rez: " + s.rezervacijaId + ")");
                                k.setHisCenikNaziv(s.skupinaNaziv + (!s.storitevNaziv.isEmpty() ? " / " + s.storitevNaziv : ""));
                                mapped.add(k);
                            }
                        }

                        mainHandler.post(() -> {
                            pbLoading.setVisibility(View.GONE);
                            sobeList.clear();
                            if (!mapped.isEmpty()) {
                                sobeList.addAll(mapped);
                                adapter.notifyDataSetChanged();
                                rvSobe.setVisibility(View.VISIBLE);
                                tvEmptyMessage.setVisibility(View.GONE);
                            } else {
                                rvSobe.setVisibility(View.GONE);
                                tvEmptyMessage.setVisibility(View.VISIBLE);
                                tvEmptyMessage.setText("Ni najdenih aktivnih skupin.");
                            }
                        });
                    } catch (Exception e) {
                        mainHandler.post(() -> {
                            pbLoading.setVisibility(View.GONE);
                            tvEmptyMessage.setVisibility(View.VISIBLE);
                            tvEmptyMessage.setText("Napaka pri pridobivanju skupin: " + e.getMessage());
                        });
                    }
                });
            });
        }

        // Gumb OBROKI (getObroki -> Zajtrk / Kosilo / Večerja), viden samo pri OBROKI=D (Delphi FormSobe.pas)
        if (btnObroki != null) {
            btnObroki.setVisibility(globals.isObroki() ? View.VISIBLE : View.GONE);
            btnObroki.setOnClickListener(v -> {
                int prostorId = 0;
                int obratId = globals.getHisObrat();
                if (selectedItem[0] != null && selectedItem[0].getHisCenikAi() == 0 && selectedItem[0].getProstorId() > 0) {
                    prostorId = selectedItem[0].getProstorId();
                    if (selectedItem[0].getObratId() > 0) obratId = selectedItem[0].getObratId();
                } else {
                    String q = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
                    try { prostorId = Integer.parseInt(q); } catch (Exception ignored) {}
                }
                if (prostorId <= 0) {
                    Toast.makeText(context, "Izberite sobo ali vnesite številko sobe za pregled obrokov!", Toast.LENGTH_SHORT).show();
                    return;
                }
                final int finalProstorId = prostorId;
                final int finalObratId = obratId;
                pbLoading.setVisibility(View.VISIBLE);
                executor.execute(() -> {
                    try {
                        String todayIso = new java.text.SimpleDateFormat("yyyy-MM-dd'T'00:00:00", Locale.US).format(new java.util.Date());
                        List<RosKasaSoapClient.ObrokItem> obroki = RosKasaSoapClient.getObroki(
                                prefs.getServerUrl(), prefs.getToken(), finalObratId, finalProstorId, todayIso);
                        mainHandler.post(() -> {
                            pbLoading.setVisibility(View.GONE);
                            StringBuilder sb = new StringBuilder();
                            if (obroki == null || obroki.isEmpty()) {
                                sb.append("Za sobo ").append(finalProstorId).append(" danes ni zabeleženih obrokov.");
                            } else {
                                for (RosKasaSoapClient.ObrokItem o : obroki) {
                                    sb.append(o.imeGosta != null && !o.imeGosta.isEmpty() ? o.imeGosta : "Gost")
                                      .append("\n  Zajtrk: ").append(o.kolicinaZ)
                                      .append(" | Kosilo: ").append(o.kolicinaK)
                                      .append(" | Večerja: ").append(o.kolicinaV)
                                      .append("\n\n");
                                }
                            }
                            new androidx.appcompat.app.AlertDialog.Builder(context)
                                    .setTitle("Obroki - Soba " + finalProstorId)
                                    .setMessage(sb.toString().trim())
                                    .setPositiveButton("V redu", null)
                                    .show();
                        });
                    } catch (Exception e) {
                        mainHandler.post(() -> {
                            pbLoading.setVisibility(View.GONE);
                            Toast.makeText(context, "Napaka pri pridobivanju obrokov: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        });
                    }
                });
            });
        }

        // NFC Listener Registration on MainActivity
        if (context instanceof MainActivity) {
            MainActivity mainAct = (MainActivity) context;
            mainAct.setOnNfcTagReadListener(cardInfo -> {
                if (cardInfo != null && dialog.isShowing()) {
                    mainHandler.post(() -> {
                        // Za NFC gosta v hotel sobah preferiramo HEX UID (skladno z Delphi FormSobe vo=2)
                        String code = (cardInfo.hexId != null && !cardInfo.hexId.isEmpty())
                                ? cardInfo.hexId
                                : (cardInfo.decimalId != null ? cardInfo.decimalId : "");
                        etSearch.setText(code);
                        Toast.makeText(context, "NFC kartica zaznana: " + code, Toast.LENGTH_SHORT).show();
                        performSearch.run();
                    });
                }
            });

            dialog.setOnDismissListener(d -> {
                mainAct.setOnNfcTagReadListener(null);
            });
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnPotrdi.setOnClickListener(v -> {
            if (selectedItem[0] != null) {
                if (!forAkcijaKuponi && selectedItem[0].isBlokadaHK()) {
                    Toast.makeText(context, "Izbrana soba ima blokado hotel kredit!", Toast.LENGTH_SHORT).show();
                    return;
                }
                int racId = (globals.getCurrentRacun() != null) ? globals.getCurrentRacun().getRacunId() : 0;
                if (forAkcijaKuponi) {
                    globals.vpisiKronologijoDebugL0("Hotel kredit btnOk AkcijaKuponi=True R:" + racId
                            + " izbranaskupinaAI: " + selectedItem[0].getHisCenikAi()
                            + " izbranaprijava: " + selectedItem[0].getPrijavaId());
                } else {
                    globals.vpisiKronologijoDebugL1(prefs.getServerUrl(), prefs.getToken(), prefs.getMobileId(),
                            "Hotel kredit izbira sobe: Soba " + selectedItem[0].getProstorId() + " prijava: " + selectedItem[0].getPrijavaId() + " gost: " + selectedItem[0].getImeGosta() + (racId > 0 ? " R:" + racId : ""),
                            globals.getTekocaOsebaId(), globals.getTocilnicaId());
                }

                dialog.dismiss();
                if (listener != null) {
                    listener.onHotelSobaSelected(selectedItem[0]);
                }
            }
        });

        dialog.show();
    }

    private static class SobeAdapter extends RecyclerView.Adapter<SobeAdapter.ViewHolder> {
        private final List<KartprijTp> items;
        private final OnItemClickListener clickListener;
        private int selectedPos = -1;

        interface OnItemClickListener {
            void onItemClick(KartprijTp item);
        }

        SobeAdapter(List<KartprijTp> items, OnItemClickListener clickListener) {
            this.items = items;
            this.clickListener = clickListener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_hotel_soba, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            KartprijTp item = items.get(position);
            if (item.getHisCenikAi() > 0) {
                holder.tvRoom.setText("Skupina #" + item.getHisCenikAi());
            } else {
                holder.tvRoom.setText("Soba: " + item.getProstorId());
            }
            holder.tvObrat.setText(item.getNazivStrm());
            holder.tvGuest.setText(item.getImeGosta());
            holder.tvService.setText(item.getNazivStoritve());

            if (item.isBlokadaHK()) {
                holder.tvStatusTag.setText("(Blokada HK)");
                holder.tvStatusTag.setVisibility(View.VISIBLE);
                holder.tvStatusTag.setTextColor(0xFFFF5252);
            } else if (item.isVOdhodu()) {
                holder.tvStatusTag.setText("(v odhodu)");
                holder.tvStatusTag.setVisibility(View.VISIBLE);
                holder.tvStatusTag.setTextColor(0xFFFFD54F);
            } else {
                holder.tvStatusTag.setVisibility(View.GONE);
            }

            boolean isSel = (position == selectedPos);
            holder.itemView.setBackgroundResource(isSel ? R.drawable.bg_storno_item_selected : R.drawable.bg_storno_item_unselected);

            holder.itemView.setOnClickListener(v -> {
                int prev = selectedPos;
                selectedPos = holder.getAdapterPosition();
                if (prev >= 0) notifyItemChanged(prev);
                notifyItemChanged(selectedPos);
                clickListener.onItemClick(item);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvRoom, tvObrat, tvGuest, tvStatusTag, tvService;

            ViewHolder(View itemView) {
                super(itemView);
                tvRoom = itemView.findViewById(R.id.tvRoomNumber);
                tvObrat = itemView.findViewById(R.id.tvObratNaziv);
                tvGuest = itemView.findViewById(R.id.tvGuestName);
                tvStatusTag = itemView.findViewById(R.id.tvRoomStatusTag);
                tvService = itemView.findViewById(R.id.tvServiceName);
            }
        }
    }
}
