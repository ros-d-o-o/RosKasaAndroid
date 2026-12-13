package si.ros.RosKasa.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import si.ros.RosKasa.AppPreferences;
import si.ros.RosKasa.Globals;
import si.ros.RosKasa.MainActivity;
import si.ros.RosKasa.R;
import si.ros.RosKasa.models.AkcijaArtikelTp;
import si.ros.RosKasa.models.AkcijaTp;
import si.ros.RosKasa.models.GetRacunRsTp;
import si.ros.RosKasa.models.NacPlacTp;
import si.ros.RosKasa.models.PartnerTp;
import si.ros.RosKasa.models.PlaciloTp;
import si.ros.RosKasa.models.PozicijaTp;
import si.ros.RosKasa.models.RacunTp;
import si.ros.RosKasa.print.BluetoothPrintHelper;
import si.ros.RosKasa.soap.RosKasaSoapClient;

/**
 * Dialog za unovčevanje kuponov in akcij (ekvivalent Delphi TfrmAkcijeKuponi).
 * Podpira:
 * - MODE_AKCIJA_14 (ShowAkcija14 iz MizeFragment): TIP_AKCIJE = 1 (fiksni artikli) in TIP_AKCIJE = 4 (izbor artikla),
 *   vključno s serijskim seznamom kuponov (NarediRacunSeznam).
 * - MODE_AKCIJA_23 (ShowAkcija3 / ShowAkcija2 iz PlacilaFragment): TIP_AKCIJE = 3 (popust 99 kupon) in TIP_AKCIJE = 2 (lojalnost kupon).
 * - Iskanje kuponov po ročnem vnosu / čitalcu, kameri (QR) ali hotelski prijavi ("Gost hotela").
 */
public class AkcijeKuponiDialog {

    public interface OnAkcija14CompletedListener {
        void onInvoicesCreated(int createdCount);
    }

    public interface OnAkcija23CompletedListener {
        void onRacunUpdated(RacunTp updatedRacun);
    }

    private static class MainRowItem {
        final boolean isKuponRow;
        final AkcijaTp kupon;
        final AkcijaArtikelTp artikel;
        final String title;
        final String subtitle;
        final boolean selectable;

        MainRowItem(AkcijaTp kupon) {
            this.isKuponRow = true;
            this.kupon = kupon;
            this.artikel = null;
            this.title = "Kupon: " + kupon.getKuponId() + "  |  " + kupon.getNaziv();
            String tip = !kupon.getTipNaziv().isEmpty() ? kupon.getTipNaziv() : ("Tip " + kupon.getTipAkcijeInt());
            this.subtitle = "Tip: " + tip + (kupon.getOpis().isEmpty() ? "" : (" • " + kupon.getOpis()));
            this.selectable = true;
        }

        MainRowItem(AkcijaArtikelTp artikel, String nazivArtikla) {
            this.isKuponRow = false;
            this.kupon = null;
            this.artikel = artikel;
            BigDecimal kol = (artikel.getKolicina() != null && artikel.getKolicina().compareTo(BigDecimal.ZERO) > 0)
                    ? artikel.getKolicina() : BigDecimal.ONE;
            this.title = artikel.getNivo4Id() + " - " + nazivArtikla;
            String modeTxt = (artikel.getIzbira() == 1) ? "IZBIRA (izberite 1)" : "FIKSNI ARTIKEL";
            String cenaTxt = (artikel.getCena() != null && artikel.getCena().compareTo(BigDecimal.ZERO) != 0)
                    ? String.format(Locale.GERMANY, " • Cena: %.2f €", artikel.getCena())
                    : "";
            this.subtitle = String.format(Locale.GERMANY, "Kol: %s%s • %s", kol.stripTrailingZeros().toPlainString(), cenaTxt, modeTxt);
            this.selectable = (artikel.getIzbira() == 1);
        }
    }

    public static void showAkcija14(Context context, OnAkcija14CompletedListener listener) {
        showInternal(context, true, null, listener, null);
    }

    public static void showAkcija23(Context context, RacunTp currentRacun, OnAkcija23CompletedListener listener) {
        showInternal(context, false, currentRacun, null, listener);
    }

    private static void showInternal(Context context,
                                     boolean isMode14,
                                     RacunTp currentRacun,
                                     OnAkcija14CompletedListener listener14,
                                     OnAkcija23CompletedListener listener23) {
        Globals g = Globals.getInstance();
        AppPreferences prefs = new AppPreferences(context);
        int logRacId = currentRacun != null ? currentRacun.getRacunId() : 0;

        if (isMode14) {
            g.vpisiKronologijoDebugL0("AKCIJA vstop tip akcije 1 ali 4 R:" + logRacId);
        } else {
            g.vpisiKronologijoDebugL0("AKCIJA vstop tip akcije 3 popust kupon R:" + logRacId);
        }

        Dialog dialog = new Dialog(context, R.style.DialogFullScreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_akcije_kuponi);
        dialog.setCancelable(true);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        UiInsetHelper.applySafePadding(dialog);

        TextView tvTitle = dialog.findViewById(R.id.tvAkcijaTitle);
        TextView tvSubtitle = dialog.findViewById(R.id.tvAkcijaSubtitle);
        EditText etStKupona = dialog.findViewById(R.id.etStKupona);
        etStKupona.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.AllCaps()});
        Button btnQrScan = dialog.findViewById(R.id.btnQrScan);
        Button btnGetKupon = dialog.findViewById(R.id.btnGetKupon);
        Button btnGostHotela = dialog.findViewById(R.id.btnGostHotela);
        Button btnSeznamMode = dialog.findViewById(R.id.btnSeznamMode);
        TextView tvSelectedInfo = dialog.findViewById(R.id.tvSelectedKuponInfo);
        ProgressBar pbLoading = dialog.findViewById(R.id.pbAkcijaLoading);
        RecyclerView rvMain = dialog.findViewById(R.id.rvAkcijaMain);
        TextView tvBatchHeader = dialog.findViewById(R.id.tvBatchHeader);
        RecyclerView rvBatch = dialog.findViewById(R.id.rvAkcijaBatch);
        Button btnCancel = dialog.findViewById(R.id.btnAkcijaCancel);
        Button btnOk = dialog.findViewById(R.id.btnAkcijaOk);

        if (isMode14) {
            tvTitle.setText("KUPON AKCIJA - KREIRANJE RAČUNA");
            tvSubtitle.setText("Tip 1 (avtomatski račun) ali Tip 4 (izbira artikla)");
            btnSeznamMode.setVisibility(View.VISIBLE);
        } else {
            tvTitle.setText("KUPON ZA POPUST / LOJALNOST");
            tvSubtitle.setText("Račun #" + logRacId + " • Tip 3 (popust 99) ali Tip 2 (lojalnost)");
            btnSeznamMode.setVisibility(View.GONE);
        }

        // Stanje dialoga (ekvivalent poljem TfrmAkcijeKuponi)
        final AkcijaTp[] activeAkcija = {null};
        final List<AkcijaArtikelTp> currentArtikli = new ArrayList<>();
        final Set<Integer> checkedNivo4Ids = new HashSet<>();
        final int[] stkZaIzbor = {0};
        final int[] stIzbranih = {0};
        final boolean[] pogled2AbsCena = {false};
        final boolean[] operationInProgress = {false};
        final boolean[] batchModeEnabled = {false};

        final List<MainRowItem> mainRows = new ArrayList<>();
        final List<AkcijaTp> batchKuponi = new ArrayList<>();

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Handler mainHandler = new Handler(Looper.getMainLooper());

        final RecyclerView.Adapter<?>[] mainAdapterRef = new RecyclerView.Adapter<?>[1];
        final RecyclerView.Adapter<?>[] batchAdapterRef = new RecyclerView.Adapter<?>[1];

        // Pomožna metoda za nalaganje artiklov izbrane akcije (NapolniNivo4zaKupon)
        final Runnable[] loadArtikliForActiveRef = new Runnable[1];

        RecyclerView.Adapter<MainViewHolder> mainAdapter = new RecyclerView.Adapter<MainViewHolder>() {
            @NonNull
            @Override
            public MainViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                View v = LayoutInflater.from(parent.getContext()).inflate(android.R.layout.simple_list_item_multiple_choice, parent, false);
                return new MainViewHolder(v);
            }

            @Override
            public void onBindViewHolder(@NonNull MainViewHolder holder, int position) {
                MainRowItem row = mainRows.get(position);
                String fullText = row.title + "\n" + row.subtitle;
                holder.checkedTextView.setText(fullText);
                holder.checkedTextView.setTextSize(14f);
                holder.checkedTextView.setPadding(16, 14, 16, 14);

                if (row.isKuponRow) {
                    boolean isSel = activeAkcija[0] != null && row.kupon.getKuponId().equals(activeAkcija[0].getKuponId());
                    holder.checkedTextView.setChecked(isSel);
                    holder.checkedTextView.setTextColor(isSel ? Color.parseColor("#80CBC4") : Color.WHITE);
                } else {
                    boolean isChecked = checkedNivo4Ids.contains(row.artikel.getNivo4Id());
                    holder.checkedTextView.setChecked(isChecked);
                    if (!row.selectable) {
                        holder.checkedTextView.setTextColor(Color.parseColor("#B0BEC5"));
                    } else {
                        holder.checkedTextView.setTextColor(isChecked ? Color.parseColor("#69F0AE") : Color.WHITE);
                    }
                }

                holder.itemView.setOnClickListener(v -> {
                    if (operationInProgress[0]) return;
                    if (row.isKuponRow) {
                        // Klik na kupon gosta hotela (LVItemClick -> izbirakupona)
                        AkcijaTp chosen = row.kupon;
                        if (activeAkcija[0] != null && activeAkcija[0].getAkcijaId() != chosen.getAkcijaId()) {
                            g.vpisiKronologijoDebugL0("AKCIJA LVItemClick SET AKCIJA_ID=TekocaAkcija: "
                                    + activeAkcija[0].getAkcijaId() + " -> " + chosen.getAkcijaId()
                                    + " KUPON_ID:" + chosen.getKuponId());
                        }
                        activeAkcija[0] = chosen;
                        etStKupona.setText(chosen.getKuponId());
                        updateSelectedKuponBanner(tvSelectedInfo, chosen);
                        btnOk.setEnabled(true);
                        notifyDataSetChanged();
                        if (isMode14 || chosen.getTipAkcijeInt() == 2) {
                            if (loadArtikliForActiveRef[0] != null) {
                                loadArtikliForActiveRef[0].run();
                            }
                        }
                    } else if (isMode14 && row.selectable) {
                        // Izbira artikla pri TIP_AKCIJE = 4 (IZBIRA = 1)
                        int n4 = row.artikel.getNivo4Id();
                        if (checkedNivo4Ids.contains(n4)) {
                            checkedNivo4Ids.remove(n4);
                            stIzbranih[0] = Math.max(0, stIzbranih[0] - 1);
                            notifyItemChanged(position);
                        } else {
                            if (stkZaIzbor[0] > 0 && stIzbranih[0] >= 1) {
                                showMsg(context, "Nepravilno število izbranih artiklov! Izbrani: " + stIzbranih[0] + "\n(Najprej odznačite trenutno izbrani artikel.)");
                            } else {
                                checkedNivo4Ids.add(n4);
                                stIzbranih[0]++;
                                notifyItemChanged(position);
                            }
                        }
                    }
                });
            }

            @Override
            public int getItemCount() {
                return mainRows.size();
            }
        };
        mainAdapterRef[0] = mainAdapter;
        rvMain.setLayoutManager(new LinearLayoutManager(context));
        rvMain.setAdapter(mainAdapter);

        RecyclerView.Adapter<BatchViewHolder> batchAdapter = new RecyclerView.Adapter<BatchViewHolder>() {
            @NonNull
            @Override
            public BatchViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                View v = LayoutInflater.from(parent.getContext()).inflate(android.R.layout.simple_list_item_1, parent, false);
                return new BatchViewHolder(v);
            }

            @Override
            public void onBindViewHolder(@NonNull BatchViewHolder holder, int position) {
                AkcijaTp item = batchKuponi.get(position);
                holder.textView.setText((position + 1) + ". Kupon: " + item.getKuponId() + " (" + item.getNaziv() + ")  [Tap za izbris]");
                holder.textView.setTextColor(Color.parseColor("#FFE082"));
                holder.textView.setTextSize(13.5f);
                holder.itemView.setOnClickListener(v -> {
                    if (operationInProgress[0]) return;
                    batchKuponi.remove(position);
                    notifyDataSetChanged();
                });
            }

            @Override
            public int getItemCount() {
                return batchKuponi.size();
            }
        };
        batchAdapterRef[0] = batchAdapter;
        rvBatch.setLayoutManager(new LinearLayoutManager(context));
        rvBatch.setAdapter(batchAdapter);

        // Nalaganje artiklov akcije (NapolniNivo4zaKupon)
        loadArtikliForActiveRef[0] = () -> {
            AkcijaTp akc = activeAkcija[0];
            if (akc == null) return;
            pbLoading.setIndeterminate(true);
            pbLoading.setVisibility(View.VISIBLE);

            executor.execute(() -> {
                RosKasaSoapClient.AkcijaArtikliResult artRes = RosKasaSoapClient.akcijaArtikli(
                        prefs.getServerUrl(), prefs.getToken(), akc.getAkcijaId());
                mainHandler.post(() -> {
                    pbLoading.setVisibility(View.GONE);
                    if (!artRes.fault.isEmpty()) {
                        showMsg(context, "Napaka akcijaArtikli: " + artRes.fault);
                        return;
                    }
                    currentArtikli.clear();
                    currentArtikli.addAll(artRes.artikli);
                    pogled2AbsCena[0] = false;
                    if (akc.getTipAkcijeInt() == 2) {
                        for (AkcijaArtikelTp aa : currentArtikli) {
                            if (aa.getCena() != null && aa.getCena().compareTo(BigDecimal.ZERO) > 0) {
                                pogled2AbsCena[0] = true;
                                break;
                            }
                        }
                    }

                    if (isMode14) {
                        mainRows.clear();
                        checkedNivo4Ids.clear();
                        stkZaIzbor[0] = 0;
                        stIzbranih[0] = 0;

                        for (AkcijaArtikelTp aa : currentArtikli) {
                            String naziv = g.findNazivByNivo4Id(aa.getNivo4Id());
                            if (naziv != null && !naziv.trim().isEmpty()) {
                                mainRows.add(new MainRowItem(aa, naziv.trim()));
                                if (aa.getIzbira() == 1) {
                                    stkZaIzbor[0]++;
                                } else {
                                    checkedNivo4Ids.add(aa.getNivo4Id());
                                }
                            } else {
                                showMsg(context, "Napaka! Akcija kupon ne najde artikla NIVO4=" + aa.getNivo4Id() + " v ceniku!");
                            }
                        }
                        mainAdapter.notifyDataSetChanged();

                        // Če je vključen serijski seznam (LVseznam.Visible) in kupon še ni dodan, ga dodaj v čakalni seznam
                        if (batchModeEnabled[0] && !mainRows.isEmpty()) {
                            boolean exists = false;
                            for (AkcijaTp bk : batchKuponi) {
                                if (bk.getKuponId().equalsIgnoreCase(akc.getKuponId())) {
                                    exists = true;
                                    break;
                                }
                            }
                            if (!exists) {
                                batchKuponi.add(akc);
                                batchAdapter.notifyDataSetChanged();
                            }
                            etStKupona.requestFocus();
                        }
                    }
                });
            });
        };

        // Preverjanje kupona po KUPON_ID ali PRIJAVA_ID (btnGetKuponClick / AkcijaGetLista)
        interface KuponLookupCallback {
            void onVerified(AkcijaTp singleVerified);
        }

        final java.util.function.BiConsumer<Integer, KuponLookupCallback> performLookup = (prijavaId, afterVerify) -> {
            final String inputKupon = etStKupona.getText() != null ? etStKupona.getText().toString().trim() : "";
            if (prijavaId <= 0 && inputKupon.isEmpty()) {
                Toast.makeText(context, "Vnesite številko kupona!", Toast.LENGTH_SHORT).show();
                return;
            }
            int strmId = (g.getTocilnicaId() != null && g.getTocilnicaId() > 0)
                    ? g.getTocilnicaId()
                    : (prefs.getTocilnicaId() > 0 ? prefs.getTocilnicaId() : prefs.getHisObrat());

            pbLoading.setIndeterminate(true);
            pbLoading.setVisibility(View.VISIBLE);

            executor.execute(() -> {
                String qUpper = prijavaId > 0 ? "" : inputKupon.toUpperCase(Locale.ROOT);
                RosKasaSoapClient.AkcijaGetResult getRes = RosKasaSoapClient.akcijaGetByKuponOrPrijava(
                        prefs.getServerUrl(), prefs.getToken(),
                        qUpper,
                        prijavaId,
                        strmId
                );
                // Fallback za morebitne male črke v bazi (npr. testni kuponi z malimi črkami), če strežnik primerja case-sensitive
                if (prijavaId <= 0 && getRes.fault.isEmpty() && getRes.akcije.isEmpty()) {
                    String qLower = inputKupon.toLowerCase(Locale.ROOT);
                    if (!qLower.equals(qUpper)) {
                        RosKasaSoapClient.AkcijaGetResult lowerRes = RosKasaSoapClient.akcijaGetByKuponOrPrijava(
                                prefs.getServerUrl(), prefs.getToken(),
                                qLower,
                                0,
                                strmId
                        );
                        if (lowerRes.fault.isEmpty() && !lowerRes.akcije.isEmpty()) {
                            getRes = lowerRes;
                        }
                    }
                }
                final RosKasaSoapClient.AkcijaGetResult finalGetRes = getRes;

                mainHandler.post(() -> {
                    pbLoading.setVisibility(View.GONE);
                    if (!finalGetRes.fault.isEmpty()) {
                        showMsg(context, "Napaka akcijaGet: " + finalGetRes.fault);
                        return;
                    }

                    List<AkcijaTp> filtered = new ArrayList<>();
                    for (AkcijaTp a : finalGetRes.akcije) {
                        int tip = a.getTipAkcijeInt();
                        if (isMode14 && (tip == 1 || tip == 4)) {
                            filtered.add(a);
                        } else if (!isMode14 && (tip == 2 || tip == 3)) {
                            filtered.add(a);
                        }
                    }

                    if (filtered.isEmpty()) {
                        activeAkcija[0] = null;
                        mainRows.clear();
                        mainAdapter.notifyDataSetChanged();
                        tvSelectedInfo.setText("Ni veljavnega kupona za izbrano operacijo.");
                        if (prijavaId > 0) {
                            showMsg(context, "Gost nima veljavnih kuponov za to operacijo in prodajno mesto!");
                        } else {
                            showMsg(context, "Kupon '" + inputKupon + "' ne obstaja, je že izkoriščen ali ne ustreza tej operaciji!");
                        }
                        return;
                    }

                    if (filtered.size() == 1 && prijavaId <= 0) {
                        AkcijaTp found = filtered.get(0);
                        activeAkcija[0] = found;
                        updateSelectedKuponBanner(tvSelectedInfo, found);
                        btnOk.setEnabled(true);
                        if (isMode14) {
                            etStKupona.setText("");
                        }
                        if (isMode14 || found.getTipAkcijeInt() == 2) {
                            loadArtikliForActiveRef[0].run();
                        } else {
                            mainRows.clear();
                            mainRows.add(new MainRowItem(found));
                            mainAdapter.notifyDataSetChanged();
                        }
                        if (afterVerify != null) {
                            afterVerify.onVerified(found);
                        }
                    } else {
                        // Seznam kuponov (npr. za izbranega gosta hotela)
                        activeAkcija[0] = null;
                        mainRows.clear();
                        for (AkcijaTp a : filtered) {
                            mainRows.add(new MainRowItem(a));
                        }
                        mainAdapter.notifyDataSetChanged();
                        tvSelectedInfo.setText("Najdenih kuponov: " + filtered.size() + " — izberite kupon s seznama.");
                        btnOk.setEnabled(false);
                    }
                });
            });
        };

        btnGetKupon.setOnClickListener(v -> performLookup.accept(0, null));

        etStKupona.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                performLookup.accept(0, null);
                return true;
            }
            return false;
        });

        // QR skeniranje prek kamere
        btnQrScan.setOnClickListener(v -> {
            if (context instanceof MainActivity mainAct) {
                mainAct.launchQrScanner(scannedCode -> {
                    if (dialog.isShowing() && scannedCode != null && !scannedCode.isEmpty()) {
                        etStKupona.setText(scannedCode);
                        performLookup.accept(0, null);
                    }
                });
            } else {
                Toast.makeText(context, "Skeniranje QR ni na voljo v tem pogledu.", Toast.LENGTH_SHORT).show();
            }
        });

        // Gost hotela (btnSobeClick -> PRIJAVA_ID)
        btnGostHotela.setOnClickListener(v -> {
            g.vpisiKronologijoDebugL0("AKCIJA vstop sobe hotel kredit");
            etStKupona.setText("");
            HotelSobeDialog.showForAkcijaKuponi(context, selectedRoom -> {
                int prijavaId = selectedRoom != null ? selectedRoom.getPrijavaId() : 0;
                if (prijavaId > 0) {
                    g.vpisiKronologijoDebugL0("AKCIJA vstop sobe hotel kredit izbranaprijava=" + prijavaId);
                    performLookup.accept(prijavaId, null);
                } else {
                    g.vpisiKronologijoDebugL0("AKCIJA vstop sobe hotel kredit NI izbranaprijava");
                    showMsg(context, "Ni veljavne hotelske prijave!");
                }
            });
        });

        // Vklop serijskega seznama kuponov za tip 1/4 (btnDodajClick)
        btnSeznamMode.setOnClickListener(v -> {
            batchModeEnabled[0] = !batchModeEnabled[0];
            tvBatchHeader.setVisibility(batchModeEnabled[0] ? View.VISIBLE : View.GONE);
            rvBatch.setVisibility(batchModeEnabled[0] ? View.VISIBLE : View.GONE);
            btnSeznamMode.setText(batchModeEnabled[0] ? "Skrij seznam" : "Seznam kuponov");
            if (batchModeEnabled[0] && activeAkcija[0] != null) {
                boolean exists = false;
                for (AkcijaTp bk : batchKuponi) {
                    if (bk.getKuponId().equalsIgnoreCase(activeAkcija[0].getKuponId())) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) {
                    batchKuponi.add(activeAkcija[0]);
                    batchAdapter.notifyDataSetChanged();
                }
            }
        });

        // Potrditev (btnOKClick)
        final Runnable[] executeConfirmRef = new Runnable[1];
        executeConfirmRef[0] = () -> {
            if (operationInProgress[0]) return;

            // Če je uporabnik vpisal kodo in ni kliknil "Preveri", najprej preveri kupon in nato nadaljuj
            String typed = etStKupona.getText() != null ? etStKupona.getText().toString().trim() : "";
            if (activeAkcija[0] == null && !typed.isEmpty() && (!batchModeEnabled[0] || batchKuponi.isEmpty())) {
                performLookup.accept(0, verified -> {
                    // Za Tip 3 ali Tip 1 (brez izbire artikla) lahko takoj nadaljujemo, za Tip 4 počakamo na izbor artikla
                    if (!isMode14 || verified.getTipAkcijeInt() == 1) {
                        mainHandler.postDelayed(() -> executeConfirmRef[0].run(), 250);
                    }
                });
                return;
            }

            if (isMode14) {
                // Serijski seznam kuponov (NarediRacunSeznam)
                if (batchModeEnabled[0] && !batchKuponi.isEmpty()) {
                    if (stkZaIzbor[0] > 0 && stIzbranih[0] != 1) {
                        showMsg(context, "Nepravilno število izbranih artiklov! Izbrani: " + stIzbranih[0]);
                        return;
                    }
                    izvediNarediRacunSeznam(context, dialog, prefs, executor, mainHandler,
                            pbLoading, btnOk, operationInProgress, new ArrayList<>(batchKuponi),
                            new HashSet<>(checkedNivo4Ids), listener14);
                    return;
                }

                if (activeAkcija[0] == null) {
                    showMsg(context, "Napaka! Kupon - ni podatka!");
                    return;
                }
                if (mainRows.isEmpty() || currentArtikli.isEmpty()) {
                    showMsg(context, "Napaka - kupon nima določenih artiklov za kreiranje računa!");
                    return;
                }
                if (stkZaIzbor[0] > 0 && stIzbranih[0] != 1) {
                    showMsg(context, "Nepravilno število izbranih artiklov! Izbrani: " + stIzbranih[0]);
                    return;
                }

                izvediNarediRacunSingle(context, dialog, prefs, executor, mainHandler,
                        pbLoading, btnOk, operationInProgress, activeAkcija[0],
                        new ArrayList<>(currentArtikli), new HashSet<>(checkedNivo4Ids), listener14);
            } else {
                // MODE_AKCIJA_23 (Tip 2 Lojalnost ali Tip 3 Popust 99)
                if (activeAkcija[0] == null) {
                    showMsg(context, "Napaka! Kupon - ni podatka!");
                    return;
                }
                if (currentRacun == null) {
                    showMsg(context, "Ni odprtega računa!");
                    return;
                }

                AkcijaTp akc = activeAkcija[0];
                BigDecimal minZnesek = (akc.getMinVrednostRacuna() != null && akc.getMinVrednostRacuna().compareTo(new BigDecimal("0.1")) > 0)
                        ? akc.getMinVrednostRacuna() : BigDecimal.ZERO;
                BigDecimal znesekRac = currentRacun.getZnesek() != null ? currentRacun.getZnesek() : BigDecimal.ZERO;

                if (minZnesek.compareTo(BigDecimal.ZERO) > 0 && znesekRac.compareTo(minZnesek) < 0) {
                    String minStr = String.format(Locale.GERMANY, "%.2f", minZnesek);
                    g.vpisiKronologijoDebugL0("Napaka ! vrednost računa ne dosega minimuma: " + minStr + " R:" + currentRacun.getRacunId());
                    showMsg(context, "Napaka! Vrednost računa ne dosega minimuma: " + minStr + " €");
                    return;
                }

                int tip = akc.getTipAkcijeInt();
                if (tip == 2) {
                    izvediAkcijaLojalnostTip2(context, dialog, prefs, executor, mainHandler,
                            pbLoading, btnOk, operationInProgress, akc, currentRacun, listener23);
                } else if (tip == 3) {
                    izvediAkcijaPopust99Tip3(context, dialog, prefs, executor, mainHandler,
                            pbLoading, btnOk, operationInProgress, akc, currentRacun, listener23);
                } else {
                    showMsg(context, "Napaka - napačen kupon za izbrano operacijo!");
                }
            }
        };

        btnOk.setOnClickListener(v -> executeConfirmRef[0].run());
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        dialog.setOnDismissListener(d -> {
            int tip = activeAkcija[0] != null ? activeAkcija[0].getTipAkcijeInt() : (isMode14 ? 1 : 3);
            if (isMode14) {
                g.vpisiKronologijoDebugL0("AKCIJA izhod tip akcije 1 ali 4 R:" + logRacId);
            } else if (tip == 2) {
                g.vpisiKronologijoDebugL0("AKCIJA izhod tip akcije 2 lojalnost R:" + logRacId);
            } else {
                g.vpisiKronologijoDebugL0("AKCIJA izhod tip akcije 3 popust kupon R:" + logRacId);
            }
            executor.shutdown();
        });

        dialog.show();
        etStKupona.requestFocus();
    }

    private static void updateSelectedKuponBanner(TextView tv, AkcijaTp akc) {
        if (akc == null) {
            tv.setText("Ni izbranega kupona.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Kupon: ").append(akc.getKuponId())
          .append("  |  ").append(akc.getNaziv());
        if (!akc.getTipNaziv().isEmpty()) {
            sb.append("\nTip: ").append(akc.getTipNaziv());
        }
        if (akc.getPopustProc() != null && akc.getPopustProc().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(String.format(Locale.GERMANY, "  |  Popust: %.2f %%", akc.getPopustProc()));
        } else if (akc.getPopustZnesek() != null && akc.getPopustZnesek().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(String.format(Locale.GERMANY, "  |  Popust: %.2f €", akc.getPopustZnesek()));
        }
        if (akc.getMinVrednostRacuna() != null && akc.getMinVrednostRacuna().compareTo(new BigDecimal("0.1")) > 0) {
            sb.append(String.format(Locale.GERMANY, "  |  Min. račun: %.2f €", akc.getMinVrednostRacuna()));
        }
        tv.setText(sb.toString());
    }

    // =========================================================================
    // TIP 1 & TIP 4: Kreiranje in izpis računa iz kupona (NarediRacun / Seznam)
    // =========================================================================

    private static void izvediNarediRacunSingle(Context context,
                                                Dialog dialog,
                                                AppPreferences prefs,
                                                ExecutorService executor,
                                                Handler mainHandler,
                                                ProgressBar pbLoading,
                                                Button btnOk,
                                                boolean[] operationInProgress,
                                                AkcijaTp akc,
                                                List<AkcijaArtikelTp> artikli,
                                                Set<Integer> checkedNivo4Ids,
                                                OnAkcija14CompletedListener listener) {
        operationInProgress[0] = true;
        btnOk.setEnabled(false);
        pbLoading.setIndeterminate(true);
        pbLoading.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            String err = createAndBookSingleAkcija14Invoice(context, prefs, akc, artikli, checkedNivo4Ids);
            mainHandler.post(() -> {
                operationInProgress[0] = false;
                btnOk.setEnabled(true);
                pbLoading.setVisibility(View.GONE);
                if (err == null) {
                    Toast.makeText(context, "Akcijski račun za kupon " + akc.getKuponId() + " uspešno kreiran!", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                    if (listener != null) listener.onInvoicesCreated(1);
                } else {
                    showMsg(context, err);
                }
            });
        });
    }

    private static void izvediNarediRacunSeznam(Context context,
                                                Dialog dialog,
                                                AppPreferences prefs,
                                                ExecutorService executor,
                                                Handler mainHandler,
                                                ProgressBar pbLoading,
                                                Button btnOk,
                                                boolean[] operationInProgress,
                                                List<AkcijaTp> batchKuponi,
                                                Set<Integer> selectedNivo4Fallback,
                                                OnAkcija14CompletedListener listener) {
        operationInProgress[0] = true;
        btnOk.setEnabled(false);
        pbLoading.setIndeterminate(false);
        pbLoading.setMax(batchKuponi.size());
        pbLoading.setProgress(0);
        pbLoading.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            int created = 0;
            StringBuilder errors = new StringBuilder();
            for (int i = 0; i < batchKuponi.size(); i++) {
                final int progress = i + 1;
                mainHandler.post(() -> pbLoading.setProgress(progress));
                AkcijaTp item = batchKuponi.get(i);
                RosKasaSoapClient.AkcijaArtikliResult artRes = RosKasaSoapClient.akcijaArtikli(
                        prefs.getServerUrl(), prefs.getToken(), item.getAkcijaId());
                if (!artRes.fault.isEmpty() || artRes.artikli.isEmpty()) {
                    errors.append("Kupon ").append(item.getKuponId()).append(": manjkajo artikli akcije.\n");
                    continue;
                }
                Set<Integer> itemChecked = new HashSet<>();
                for (AkcijaArtikelTp aa : artRes.artikli) {
                    if (aa.getIzbira() != 1 || selectedNivo4Fallback.contains(aa.getNivo4Id())) {
                        itemChecked.add(aa.getNivo4Id());
                    }
                }
                String err = createAndBookSingleAkcija14Invoice(context, prefs, item, artRes.artikli, itemChecked);
                if (err == null) {
                    created++;
                } else {
                    errors.append(err).append("\n");
                }
            }

            final int finalCreated = created;
            final String errText = errors.toString().trim();
            mainHandler.post(() -> {
                operationInProgress[0] = false;
                btnOk.setEnabled(true);
                pbLoading.setVisibility(View.GONE);
                if (!errText.isEmpty()) {
                    showMsg(context, errText);
                }
                if (finalCreated > 0) {
                    Toast.makeText(context, "Ustvarjenih akcijskih računov: " + finalCreated, Toast.LENGTH_LONG).show();
                    dialog.dismiss();
                    if (listener != null) listener.onInvoicesCreated(finalCreated);
                }
            });
        });
    }

    /**
     * Izvede celoten Delphi postopek NarediRacun za en kupon tipa 1 ali 4:
     * PreveriKupon -> sestavi RacunTp + PozicijaTp + PlaciloTp -> KoristiKupon -> setRacun -> tisk.
     * Vrne null ob uspehu ali besedilo napake.
     */
    private static String createAndBookSingleAkcija14Invoice(Context context,
                                                             AppPreferences prefs,
                                                             AkcijaTp akc,
                                                             List<AkcijaArtikelTp> artikli,
                                                             Set<Integer> checkedNivo4Ids) {
        Globals g = Globals.getInstance();
        String serverUrl = prefs.getServerUrl();
        String token = prefs.getToken();
        int mobileId = 1;
        try { mobileId = Integer.parseInt(prefs.getMobileId()); } catch (Exception ignored) {}
        int strmId = (g.getTocilnicaId() != null && g.getTocilnicaId() > 0)
                ? g.getTocilnicaId()
                : (prefs.getTocilnicaId() > 0 ? prefs.getTocilnicaId() : prefs.getHisObrat());

        String kuponId = akc.getKuponId();
        int akcijaId = akc.getAkcijaId();

        // 1. PreveriKupon (sveže preverjanje na strežniku, da kupon vmes ni bil že porabljen)
        RosKasaSoapClient.AkcijaGetResult check = RosKasaSoapClient.akcijaGetByKuponOrPrijava(
                serverUrl, token, kuponId, 0, strmId);
        AkcijaTp verified = null;
        for (AkcijaTp cand : check.akcije) {
            if (kuponId.equalsIgnoreCase(cand.getKuponId())) {
                verified = cand;
                break;
            }
        }
        if (verified == null) {
            g.vpisiKronologijoDebugL0("Napaka AKCIJA narediracun za akcijo: " + akcijaId + ", že koriščen KUPON_ID: " + kuponId);
            return "Napaka AKCIJA narediracun za akcijo: " + akcijaId + ", že koriščen ali neveljaven KUPON_ID: " + kuponId;
        }

        int tipAkcije = verified.getTipAkcijeInt() > 0 ? verified.getTipAkcijeInt() : akc.getTipAkcijeInt();
        int placiloId = verified.getPlaciloIdInt() > 0 ? verified.getPlaciloIdInt() : akc.getPlaciloIdInt();
        int partnerId = verified.getPartnerIdZaPlaciloInt() > 0 ? verified.getPartnerIdZaPlaciloInt() : akc.getPartnerIdZaPlaciloInt();

        if (placiloId <= 0) {
            g.vpisiKronologijoDebugL0("AKCIJA Napaka NarediRacun NapolniRacPlaci14 (PLACILO_ID=0) " + akcijaId + " KUPON_ID:" + kuponId);
            return "Napaka akcije: na akciji #" + akcijaId + " ni določen način plačila (PLACILO_ID)!";
        }
        NacPlacTp np = g.getPlaciloById(placiloId);
        if (np != null && np.getMetoda() == 16) {
            // Delphi (31.12.2022): Hotel kredit ni dovoljen kot avtomatsko plačilo za tip 1 ali 4
            return "Napaka akcije: Hotel kredit ni dovoljen kot avtomatsko plačilo za kupon tipa 1 ali 4!";
        }

        // 2. Kreiraj glavo računa
        RacunTp novRacun = new RacunTp(-1, kuponId);
        novRacun.setAkcijaId(akcijaId);
        novRacun.setTipAkcije(tipAkcije);
        novRacun.setKuponId(kuponId);
        novRacun.setTocilnicaId(strmId);
        novRacun.setKasiral(g.getTekocaOsebaId() > 0 ? g.getTekocaOsebaId() : 1);
        int fPosId = prefs.getfPosId() > 0 ? prefs.getfPosId() : (g.getfPosId() != null ? g.getfPosId() : 0);
        novRacun.setfPosId(fPosId);
        novRacun.setfPoslovniProstorId(g.getfPoslovniProstorId() != null ? g.getfPoslovniProstorId() : 0);
        novRacun.setTipRacuna(1);
        novRacun.setStPogrinjkov(1);
        novRacun.setStKopij(0);

        g.vpisiKronologijoDebugL0("AKCIJA NarediRacun SET AKCIJA_ID=TekocaAkcija " + akcijaId + " R:-1 KUPON_ID:" + kuponId);

        // 3. NapolniRacpozicIzListe
        List<CenikListAdapter.CenikItem> cenik = g.getCachedCenik();
        int nextPozId = -1;
        for (AkcijaArtikelTp aa : artikli) {
            if (!checkedNivo4Ids.contains(aa.getNivo4Id())) continue;

            CenikListAdapter.CenikItem foundCenik = null;
            for (CenikListAdapter.CenikItem ci : cenik) {
                if (ci != null && ci.nivo4Id == aa.getNivo4Id()) {
                    foundCenik = ci;
                    break;
                }
            }
            if (foundCenik == null) {
                g.vpisiKronologijoDebugL0("Napaka " + aa.getNivo4Id() + " ni v ceniku AKCIJA narediracun(NapolniRacpozicIzListe) za akcijo: " + akcijaId + ", KUPON_ID: " + kuponId);
                return "Napaka: artikel " + aa.getNivo4Id() + " ni v ceniku!";
            }

            foundCenik.updateCenaForCurrentState();
            BigDecimal pomCena = foundCenik.cena != null ? foundCenik.cena : BigDecimal.ZERO;
            if (aa.getCena() != null
                    && aa.getCena().abs().compareTo(new BigDecimal("0.001")) > 0
                    && aa.getCena().abs().compareTo(new BigDecimal("100000")) < 0) {
                pomCena = aa.getCena();
            }
            double pomEp = (aa.getEnotaProdaje() != null && aa.getEnotaProdaje().doubleValue() > 0)
                    ? aa.getEnotaProdaje().doubleValue() : 1.0;
            double pomKol = (aa.getKolicina() != null && aa.getKolicina().doubleValue() > 0)
                    ? aa.getKolicina().doubleValue() : 1.0;

            pomCena = g.izracunajCenoPolnjenje(pomCena, pomEp, foundCenik.polnjenje, foundCenik.em);

            PozicijaTp poz = new PozicijaTp();
            poz.setPozicijaId(nextPozId--);
            poz.setRacunId(-1);
            poz.setVerzijaZapisa(0);
            poz.setCenikId(foundCenik.cenikId > 0 ? foundCenik.cenikId : 11246);
            poz.setNivo4Id(foundCenik.nivo4Id);
            poz.setNaziv(foundCenik.naziv);
            poz.setKolicina(pomKol);
            poz.setEnotaProdajeId(BigDecimal.valueOf(pomEp));
            poz.setCena(pomCena);
            poz.setTarifaId(foundCenik.tarifaId > 0 ? foundCenik.tarifaId : 1);
            poz.setStopnjaDavka(foundCenik.davekProc);
            poz.setTocilnicaId(foundCenik.izvorStrmId > 0 ? foundCenik.izvorStrmId : strmId);
            poz.setNeNarocaj(g.izracunajNeNarocaj(foundCenik.izpisNarocila));
            poz.recalculateZnesek();
            double dp = foundCenik.davekProc;
            if (dp > 0 && poz.getZnesek().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal zd = poz.getZnesek().multiply(BigDecimal.valueOf(dp))
                        .divide(BigDecimal.valueOf(100.0 + dp), 4, RoundingMode.HALF_UP);
                poz.setZnesekDavka(zd);
            }
            novRacun.getRacPozic().add(poz);
        }

        if (novRacun.getRacPozic().isEmpty()) {
            g.vpisiKronologijoDebugL0("AKCIJA NarediRacun Napaka! NapolniRacpozicIzListe recordcount=0 " + akcijaId + " KUPON_ID:" + kuponId);
            return "Napaka: noben artikel kupona ni bil dodan na račun!";
        }

        novRacun.posodobiZnesekIzNarocila();
        novRacun.preracunajVsote();

        // 4. NapolniRacPlaci14
        g.vpisiKronologijoDebugL0("AKCIJA NarediRacun NapolniRacPlaci14 " + akcijaId + " KUPON_ID:" + kuponId);
        String nazivPartnerja = "";
        if (partnerId > 0) {
            try {
                List<PartnerTp> partList = RosKasaSoapClient.getPartner(serverUrl, token, "", partnerId, 0, strmId, true);
                if (partList != null && !partList.isEmpty() && partList.get(0).getNaziv() != null) {
                    nazivPartnerja = partList.get(0).getNaziv().trim();
                }
            } catch (Exception ignored) {}
            novRacun.setPartnerId(partnerId);
        }

        PlaciloTp pl = new PlaciloTp(-1, placiloId, novRacun.getZnesek());
        pl.setPozicijaId(-1);
        pl.setVerzijaZapisa(0);
        pl.setTocilnicaId(strmId);
        if (partnerId > 0) {
            pl.setPartnerId(partnerId);
            pl.setNazivPartner(nazivPartnerja);
        }
        novRacun.getRacPlaci().add(pl);
        novRacun.setPlacano(novRacun.getZnesek());
        novRacun.setStatus(2);
        boolean jeFiskalno = (np != null)
                ? (np.getFiskalno() != null && np.getFiskalno() == 1)
                : (placiloId != 99);
        novRacun.setFiskalizacija(jeFiskalno ? 1 : null);

        // 5. KoristiKupon -> setRacun -> tisk
        if (!RosKasaSoapClient.akcijaKoristiKupon(serverUrl, token, kuponId)) {
            g.vpisiKronologijoDebugL0("Napaka AKCIJA BrisanjeRacunaNapaka za akcijo: " + akcijaId + ", KUPON_ID: " + kuponId);
            return "Napaka pri koriščenju kupona " + kuponId + " na strežniku!";
        }

        try {
            GetRacunRsTp saved = RosKasaSoapClient.setRacun(serverUrl, token, mobileId, novRacun);
            if (saved == null || !saved.isSuccess() || saved.getRacGlava() == null) {
                String fault = (saved != null && !saved.getFault().isEmpty()) ? saved.getFault() : "Neznana napaka setRacun";
                return "Napaka pri shranjevanju akcijskega računa: " + fault;
            }
            RacunTp zaTisk = saved.getRacGlava();
            if ((zaTisk.getRacPozic() == null || zaTisk.getRacPozic().isEmpty())) {
                zaTisk.setRacPozic(novRacun.getRacPozic());
            } else {
                for (PozicijaTp p : zaTisk.getRacPozic()) {
                    if (p != null && (p.getNaziv() == null || p.getNaziv().trim().isEmpty()) && p.getNivo4Id() != null) {
                        String lk = g.findNazivByNivo4Id(p.getNivo4Id());
                        if (lk != null) p.setNaziv(lk);
                    }
                }
            }
            if (zaTisk.getRacPlaci() == null || zaTisk.getRacPlaci().isEmpty()) {
                zaTisk.setRacPlaci(novRacun.getRacPlaci());
            }
            final RacunTp finalZaTisk = zaTisk;
            new Handler(Looper.getMainLooper()).post(() ->
                    BluetoothPrintHelper.printReceiptComplete(context, finalZaTisk, null));
            return null;
        } catch (Exception e) {
            return "Napaka pri shranjevanju računa za kupon " + kuponId + ": " + e.getMessage();
        }
    }

    // =========================================================================
    // TIP 3: Popust kupon (Popust 99 z AKCIJA_ID in KUPON_ID na RACPLACI)
    // =========================================================================

    private static void izvediAkcijaPopust99Tip3(Context context,
                                                 Dialog dialog,
                                                 AppPreferences prefs,
                                                 ExecutorService executor,
                                                 Handler mainHandler,
                                                 ProgressBar pbLoading,
                                                 Button btnOk,
                                                 boolean[] operationInProgress,
                                                 AkcijaTp akc,
                                                 RacunTp currentRacun,
                                                 OnAkcija23CompletedListener listener) {
        Globals g = Globals.getInstance();
        int racunId = currentRacun.getRacunId();

        // 1. PreveriHotelKreditNaRacunu(racunId, vo=1): nobeno plačilo razen 99 (popust) še ne sme biti na računu
        if (preveriHotelKreditAliPlaciloNaRacunu(currentRacun)) {
            g.vpisiKronologijoDebugL0("Napaka ! Račun je že plačan Hotel Kredit in Kupon za popust ni možen ! R:" + racunId);
            showMsg(context, "Napaka! Račun je že plačan in kupon za popust ni možen!");
            return;
        }

        // Preveri, da isti kupon ni že na tem računu
        if (currentRacun.getRacPlaci() != null) {
            for (PlaciloTp obst : currentRacun.getRacPlaci()) {
                if (obst != null && !obst.isRowDeleted() && akc.getKuponId().equalsIgnoreCase(obst.getKuponId())) {
                    showMsg(context, "Ta kupon (" + akc.getKuponId() + ") je že dodan na račun!");
                    return;
                }
            }
        }

        operationInProgress[0] = true;
        btnOk.setEnabled(false);
        pbLoading.setIndeterminate(true);
        pbLoading.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            String serverUrl = prefs.getServerUrl();
            String token = prefs.getToken();
            int mobileId = 1;
            try { mobileId = Integer.parseInt(prefs.getMobileId()); } catch (Exception ignored) {}

            // 2. KontrolaArtikliTipAkcije3
            String kontrolaErr = kontrolaArtikliTipAkcije3(serverUrl, token, akc.getAkcijaId(), currentRacun);
            if (kontrolaErr != null) {
                mainHandler.post(() -> {
                    operationInProgress[0] = false;
                    btnOk.setEnabled(true);
                    pbLoading.setVisibility(View.GONE);
                    showMsg(context, kontrolaErr);
                });
                return;
            }

            // 3. Izračun odstotka popusta (NarediPlacilaPopust99)
            BigDecimal tempPopust = BigDecimal.ZERO;
            BigDecimal znesekRac = currentRacun.getZnesek() != null ? currentRacun.getZnesek() : BigDecimal.ZERO;
            BigDecimal placanoRac = currentRacun.getPlacano() != null ? currentRacun.getPlacano() : BigDecimal.ZERO;

            if (akc.getPopustProc() != null && akc.getPopustProc().compareTo(new BigDecimal("0.1")) > 0) {
                tempPopust = akc.getPopustProc();
            } else if (akc.getPopustZnesek() != null && akc.getPopustZnesek().compareTo(new BigDecimal("0.1")) > 0) {
                BigDecimal tempZnesek = akc.getPopustZnesek();
                if (znesekRac.subtract(placanoRac).compareTo(BigDecimal.ZERO) != 0) {
                    BigDecimal temp99Znesek = popust99NaRacunuZnesek(currentRacun);
                    if (znesekRac.subtract(tempZnesek).compareTo(BigDecimal.ZERO) < 0) {
                        tempZnesek = znesekRac;
                    }
                    BigDecimal osnova = g.isPopust99Proporcialno()
                            ? znesekRac.subtract(placanoRac)
                            : znesekRac.add(temp99Znesek).subtract(placanoRac);
                    if (osnova.compareTo(BigDecimal.ZERO) > 0) {
                        tempPopust = tempZnesek.multiply(BigDecimal.valueOf(100))
                                .divide(osnova, 4, RoundingMode.HALF_UP);
                        if (tempPopust.compareTo(BigDecimal.valueOf(100)) > 0) {
                            tempPopust = BigDecimal.valueOf(100);
                        }
                    }
                }
            }

            if (tempPopust.compareTo(BigDecimal.ZERO) <= 0) {
                mainHandler.post(() -> {
                    operationInProgress[0] = false;
                    btnOk.setEnabled(true);
                    pbLoading.setVisibility(View.GONE);
                    showMsg(context, "Napaka pri izračunu popusta kupona (popust = 0)!");
                });
                return;
            }

            // Delaj na kopiji za varen rollback v primeru napake SOAP
            RacunTp working = currentRacun.deepCopy();
            if (working.getOriginalObject() == null) {
                working.setOriginalObject(currentRacun.deepCopy());
            }

            g.vpisiKronologijoDebugL0("AKCIJA PLACILO " + akc.getAkcijaId() + " KUPON_ID: " + akc.getKuponId()
                    + " Racplaci popust :" + tempPopust.toPlainString() + " : " + racunId);

            BigDecimal znesekPopusta = g.popustNaRacun(working, tempPopust, BigDecimal.ZERO);
            if (znesekPopusta == null || znesekPopusta.compareTo(BigDecimal.ZERO) <= 0) {
                mainHandler.post(() -> {
                    operationInProgress[0] = false;
                    btnOk.setEnabled(true);
                    pbLoading.setVisibility(View.GONE);
                    showMsg(context, "Popust na postavkah znaša 0,00 € — kupon ni bil uveljavljen.");
                });
                return;
            }

            int minPozId = 0;
            if (working.getRacPlaci() != null) {
                for (PlaciloTp p : working.getRacPlaci()) {
                    if (p != null && p.getPozicijaId() < minPozId) {
                        minPozId = p.getPozicijaId();
                    }
                }
            } else {
                working.setRacPlaci(new ArrayList<>());
            }

            PlaciloTp pl99 = new PlaciloTp(racunId, 99, znesekPopusta);
            pl99.setPozicijaId(minPozId - 1);
            pl99.setVerzijaZapisa(0);
            pl99.setDelniZnesek(BigDecimal.ZERO);
            pl99.setZnesek(znesekPopusta);
            pl99.setStatus(tempPopust);
            pl99.setAkcijaId(akc.getAkcijaId());
            pl99.setKuponId(akc.getKuponId());
            int strmId = (working.getTocilnicaId() != null && working.getTocilnicaId() > 0)
                    ? working.getTocilnicaId()
                    : (g.getTocilnicaId() != null ? g.getTocilnicaId() : 0);
            pl99.setTocilnicaId(strmId);
            working.getRacPlaci().add(pl99);
            working.preracunajVsote();

            if (working.getRacPozic() != null) {
                for (PozicijaTp p : working.getRacPozic()) {
                    if (p != null) p.setNeNarocaj(true);
                }
            }

            try {
                GetRacunRsTp saved = RosKasaSoapClient.setRacun(serverUrl, token, mobileId, working);
                if (saved != null && saved.isSuccess() && saved.getRacGlava() != null) {
                    RosKasaSoapClient.akcijaKoristiKupon(serverUrl, token, akc.getKuponId());
                    RacunTp updated = enrichNamesOnRacun(saved.getRacGlava(), working);
                    mainHandler.post(() -> {
                        operationInProgress[0] = false;
                        btnOk.setEnabled(true);
                        pbLoading.setVisibility(View.GONE);
                        Toast.makeText(context, "Kupon za popust " + akc.getKuponId() + " uveljavljen!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                        if (listener != null) listener.onRacunUpdated(updated);
                    });
                } else {
                    String f = (saved != null && !saved.getFault().isEmpty()) ? saved.getFault() : "Napaka setRacun";
                    g.vpisiKronologijoDebugL0("Napaka AKCIJA KUPON_ID:" + akc.getKuponId() + " POPUST " + akc.getAkcijaId() + " RACUN_ID: " + racunId);
                    mainHandler.post(() -> {
                        operationInProgress[0] = false;
                        btnOk.setEnabled(true);
                        pbLoading.setVisibility(View.GONE);
                        showMsg(context, "Napaka pri knjiženju akcijskega popusta: " + f);
                    });
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    operationInProgress[0] = false;
                    btnOk.setEnabled(true);
                    pbLoading.setVisibility(View.GONE);
                    showMsg(context, "Napaka pri knjiženju akcijskega popusta: " + e.getMessage());
                });
            }
        });
    }

    /**
     * Delphi KontrolaArtikliTipAkcije3:
     * Če ima akcija definirane artikle v AKCIJA_ARTIKLI:
     * 1. Preveri, da na računu še ni odstotnega akcijskega kupona (AliJeAkcijaProcent).
     * 2. Preveri, da so zahtevani NIVO4_ID prisotni na računu in v zadostni količini za število kuponov.
     */
    private static String kontrolaArtikliTipAkcije3(String serverUrl, String token, int akcijaId, RacunTp racun) {
        Globals g = Globals.getInstance();
        RosKasaSoapClient.AkcijaArtikliResult artRes = RosKasaSoapClient.akcijaArtikli(serverUrl, token, akcijaId);
        if (!artRes.fault.isEmpty()) {
            return "Napaka akcijaArtikli: " + artRes.fault;
        }
        if (artRes.artikli.isEmpty()) {
            return null; // Ni omejitve na specifične artikle
        }

        // 1. AliJeAkcijaProcent
        if (racun.getRacPlaci() != null && racun.getRacunId() > 0) {
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl != null && !pl.isRowDeleted()
                        && pl.getPlaciloId() == 99
                        && !pl.getKuponId().isEmpty()
                        && pl.getAkcijaId() != null && pl.getAkcijaId() != 0) {
                    AkcijaTp info = RosKasaSoapClient.akcijaNaziv(serverUrl, token, pl.getAkcijaId());
                    if (info != null && info.getPopustProc() != null && info.getPopustProc().compareTo(BigDecimal.ZERO) > 0) {
                        g.vpisiKronologijoDebugL0("Napaka na računu je že procent popusta ! R:" + racun.getRacunId());
                        return "Napaka: na računu je že procent popusta!";
                    }
                }
            }
        }

        // 2. Preveri prisotnost in količine NIVO4_ID na računu
        int stKoriscenih = 0;
        if (racun.getRacPlaci() != null) {
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl != null && !pl.isRowDeleted()
                        && pl.getPlaciloId() == 99
                        && !pl.getKuponId().isEmpty()
                        && pl.getAkcijaId() != null && pl.getAkcijaId() == akcijaId) {
                    stKoriscenih++;
                }
            }
        }

        // Varianta A (aktivna - usklajeno z Delphi FormAkcijeKuponi):
        // Zadošča prisotnost kateregakoli izmed dovoljenih artiklov v skupni količini >= (stKoriscenih + 1).
        int potrebnoKuponov = stKoriscenih + 1;
        double maxKol = 0.0;
        for (AkcijaArtikelTp aa : artRes.artikli) {
            if (racun.getRacPozic() != null) {
                for (PozicijaTp poz : racun.getRacPozic()) {
                    if (poz != null && !poz.isRowDeleted() && poz.getNivo4Id() != null && poz.getNivo4Id() == aa.getNivo4Id()) {
                        maxKol += poz.getKolicina();
                    }
                }
            }
        }
        /* Varianta B (stari algoritem - zahteva prisotnost vseh artiklov iz AKCIJA_ARTIKLI hkrati):
        for (AkcijaArtikelTp aa : artRes.artikli) {
            double tempKol = 0.0;
            if (racun.getRacPozic() != null) {
                for (PozicijaTp poz : racun.getRacPozic()) {
                    if (poz != null && !poz.isRowDeleted() && poz.getNivo4Id() != null && poz.getNivo4Id() == aa.getNivo4Id()) {
                        tempKol += poz.getKolicina();
                    }
                }
            }
            if (tempKol <= 0.0) {
                return "Napaka - pogoji (artikel ali količina) niso izpolnjeni!";
            } else {
                maxKol += tempKol;
                stKoriscenih++;
            }
        }
        */

        if (maxKol + 1e-6 >= potrebnoKuponov) {
            return null;
        }
        g.vpisiKronologijoDebugL0("AKCIJA TIP 3 Napaka - pogoji(nivo4 ali količina) niso izpolnjeni !" + akcijaId + " R:" + racun.getRacunId());
        return "Napaka - pogoji (artikel ali količina) niso izpolnjeni!";
    }

    // =========================================================================
    // TIP 2: Lojalnost popust kupon (AkcijaLojalnost + akcijaSetLojalnost)
    // =========================================================================

    private static void izvediAkcijaLojalnostTip2(Context context,
                                                  Dialog dialog,
                                                  AppPreferences prefs,
                                                  ExecutorService executor,
                                                  Handler mainHandler,
                                                  ProgressBar pbLoading,
                                                  Button btnOk,
                                                  boolean[] operationInProgress,
                                                  AkcijaTp akc,
                                                  RacunTp currentRacun,
                                                  OnAkcija23CompletedListener listener) {
        Globals g = Globals.getInstance();
        int racunId = currentRacun.getRacunId();

        if (currentRacun.getAkcijaId() != null && currentRacun.getAkcijaId() > 0) {
            showMsg(context, "Napaka! Na računu je že AKCIJA!");
            return;
        }
        if (preveriPopustAliPlaciloNaRacunu(currentRacun)) {
            g.vpisiKronologijoDebugL0("Napaka ! Račun že ima plačila ali popust Lojalnost Kupon - ni možen ! R:" + racunId);
            showMsg(context, "Napaka! Račun že ima plačila ali popust — lojalnostni kupon ni možen!");
            return;
        }

        operationInProgress[0] = true;
        btnOk.setEnabled(false);
        pbLoading.setIndeterminate(true);
        pbLoading.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            String serverUrl = prefs.getServerUrl();
            String token = prefs.getToken();
            int mobileId = 1;
            try { mobileId = Integer.parseInt(prefs.getMobileId()); } catch (Exception ignored) {}

            RosKasaSoapClient.AkcijaArtikliResult artRes = RosKasaSoapClient.akcijaArtikli(serverUrl, token, akc.getAkcijaId());
            if (!artRes.fault.isEmpty()) {
                mainHandler.post(() -> {
                    operationInProgress[0] = false;
                    btnOk.setEnabled(true);
                    pbLoading.setVisibility(View.GONE);
                    showMsg(context, "Napaka akcijaArtikli: " + artRes.fault);
                });
                return;
            }

            RacunTp working = currentRacun.deepCopy();
            if (working.getOriginalObject() == null) {
                working.setOriginalObject(currentRacun.deepCopy());
            }

            // Preveri morebitne absolutne akcijske cene (Pogled2AbsolutnaCena)
            boolean smoKoristili = false;
            for (AkcijaArtikelTp aa : artRes.artikli) {
                if (aa.getCena() != null
                        && aa.getCena().abs().compareTo(new BigDecimal("0.001")) > 0
                        && aa.getCena().abs().compareTo(new BigDecimal("100000")) < 0) {
                    if (working.getRacPozic() != null) {
                        for (PozicijaTp poz : working.getRacPozic()) {
                            if (poz != null && !poz.isRowDeleted() && poz.getNivo4Id() != null && poz.getNivo4Id() == aa.getNivo4Id()) {
                                poz.setCena(aa.getCena());
                                poz.setCenaNabavna(BigDecimal.ZERO);
                                poz.setLojalnostPopust(BigDecimal.ZERO);
                                poz.setZnesekPopust(BigDecimal.ZERO);
                                poz.recalculateZnesek();
                                double dp = poz.getStopnjaDavka();
                                if (dp > 0 && poz.getZnesek().compareTo(BigDecimal.ZERO) > 0) {
                                    BigDecimal zd = poz.getZnesek().multiply(BigDecimal.valueOf(dp))
                                            .divide(BigDecimal.valueOf(100.0 + dp), 4, RoundingMode.HALF_UP);
                                    poz.setZnesekDavka(zd);
                                }
                                smoKoristili = true;
                            }
                        }
                    }
                }
            }

            working.setAkcijaId(akc.getAkcijaId());
            working.setTipAkcije(2);
            working.setKuponId(akc.getKuponId());
            if (smoKoristili) {
                working.posodobiZnesekIzNarocila();
                working.preracunajVsote();
            }
            if (working.getRacPozic() != null) {
                for (PozicijaTp p : working.getRacPozic()) {
                    if (p != null) p.setNeNarocaj(true);
                }
            }

            g.vpisiKronologijoDebugL0("AKCIJA AkcijaLojalnost SET AKCIJA_ID=TekocaAkcija" + akc.getAkcijaId()
                    + " R:" + racunId + " KUPON_ID:" + akc.getKuponId());

            try {
                GetRacunRsTp saved1 = RosKasaSoapClient.setRacun(serverUrl, token, mobileId, working);
                if (saved1 == null || !saved1.isSuccess() || saved1.getRacGlava() == null) {
                    String f = (saved1 != null && !saved1.getFault().isEmpty()) ? saved1.getFault() : "Napaka setRacun";
                    mainHandler.post(() -> {
                        operationInProgress[0] = false;
                        btnOk.setEnabled(true);
                        pbLoading.setVisibility(View.GONE);
                        showMsg(context, "Napaka pri zapisu glave akcije: " + f);
                    });
                    return;
                }

                if (smoKoristili) {
                    RosKasaSoapClient.akcijaKoristiKupon(serverUrl, token, akc.getKuponId());
                }

                RacunTp afterFirstSave = saved1.getRacGlava();
                g.vpisiKronologijoDebugL0("AKCIJA akcijaSetLojalnost R:" + afterFirstSave.getRacunId());
                GetRacunRsTp lojRes = RosKasaSoapClient.akcijaSetLojalnost(
                        serverUrl, token, akc.getAkcijaId(), afterFirstSave.getRacunId(), afterFirstSave.getVerzijaZapisa(), true);

                if (lojRes != null && lojRes.getFault().isEmpty() && lojRes.getRacGlava() != null) {
                    RacunTp updated = enrichNamesOnRacun(lojRes.getRacGlava(), working);
                    boolean imaLojPopust = preveriPopustLojalnostNaRacunu(updated);
                    if (imaLojPopust) {
                        RosKasaSoapClient.akcijaKoristiKupon(serverUrl, token, akc.getKuponId());
                        final RacunTp finalUpdated = updated;
                        mainHandler.post(() -> {
                            operationInProgress[0] = false;
                            btnOk.setEnabled(true);
                            pbLoading.setVisibility(View.GONE);
                            Toast.makeText(context, "Lojalnostni kupon " + akc.getKuponId() + " uveljavljen!", Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                            if (listener != null) listener.onRacunUpdated(finalUpdated);
                        });
                    } else if (smoKoristili) {
                        final RacunTp finalUpdated = updated;
                        mainHandler.post(() -> {
                            operationInProgress[0] = false;
                            btnOk.setEnabled(true);
                            pbLoading.setVisibility(View.GONE);
                            Toast.makeText(context, "Akcijska cena za kupon " + akc.getKuponId() + " uveljavljena!", Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                            if (listener != null) listener.onRacunUpdated(finalUpdated);
                        });
                    } else {
                        // Rollback AKCIJA_ID/TIP_AKCIJE/KUPON_ID, ker noben artikel na računu ne ustreza akciji (Delphi 635-647)
                        g.vpisiKronologijoDebugL0("AKCIJA AkcijaLojalnost Not SmoKoristili TIP_AKCIJE IN AKCIJA_ID na 0(nič) ! R:" + updated.getRacunId());
                        RacunTp rb = updated.deepCopy();
                        rb.setOriginalObject(updated.deepCopy());
                        rb.setAkcijaId(0);
                        rb.setTipAkcije(0);
                        rb.setKuponId("");
                        if (rb.getRacPozic() != null) {
                            for (PozicijaTp p : rb.getRacPozic()) {
                                if (p != null) p.setNeNarocaj(true);
                            }
                        }
                        GetRacunRsTp rbSaved = RosKasaSoapClient.setRacun(serverUrl, token, mobileId, rb);
                        RacunTp finalRb = (rbSaved != null && rbSaved.getRacGlava() != null)
                                ? enrichNamesOnRacun(rbSaved.getRacGlava(), working) : rb;
                        mainHandler.post(() -> {
                            operationInProgress[0] = false;
                            btnOk.setEnabled(true);
                            pbLoading.setVisibility(View.GONE);
                            if (listener != null) listener.onRacunUpdated(finalRb);
                            showMsg(context, "Na računu ni artiklov, ki bi ustrezali temu lojalnostnemu kuponu! Kupon ni bil porabljen.");
                        });
                    }
                } else {
                    String f = (lojRes != null && !lojRes.getFault().isEmpty()) ? lojRes.getFault() : "Napaka akcijaSetLojalnost";
                    g.vpisiKronologijoDebugL0("Lojalnost napaka setRacun R:" + racunId + " " + f);
                    mainHandler.post(() -> {
                        operationInProgress[0] = false;
                        btnOk.setEnabled(true);
                        pbLoading.setVisibility(View.GONE);
                        showMsg(context, "Napaka pri obračunu lojalnostne akcije: " + f);
                    });
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    operationInProgress[0] = false;
                    btnOk.setEnabled(true);
                    pbLoading.setVisibility(View.GONE);
                    showMsg(context, "Napaka pri uveljavljanju lojalnostnega kupona: " + e.getMessage());
                });
            }
        });
    }

    // =========================================================================
    // Skupne pomožne kontrole (100% po Delphi DataGisOrder)
    // =========================================================================

    /**
     * Delphi Popust99NaRacunu(racunId, vo=2):
     * Vrne true, če je na računu že ROČNI popust 99 (PLACILO_ID=99, AKCIJA_ID=0 in KUPON_ID='').
     */
    public static boolean imaRocniPopust99NaRacunu(RacunTp racun) {
        if (racun == null || racun.getRacPlaci() == null) return false;
        for (PlaciloTp pl : racun.getRacPlaci()) {
            if (pl != null && !pl.isRowDeleted() && pl.getPlaciloId() == 99) {
                boolean brezAkcije = (pl.getAkcijaId() == null || pl.getAkcijaId() == 0);
                boolean brezKupona = (pl.getKuponId() == null || pl.getKuponId().trim().isEmpty());
                if (brezAkcije && brezKupona) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Delphi Popust99NaRacunuZnesek: vsota ZNESEK_POPUST na aktivnih pozicijah računa.
     */
    public static BigDecimal popust99NaRacunuZnesek(RacunTp racun) {
        BigDecimal sum = BigDecimal.ZERO;
        if (racun == null || racun.getRacPozic() == null) return sum;
        for (PozicijaTp p : racun.getRacPozic()) {
            if (p != null && !p.isRowDeleted() && p.getZnesekPopust() != null) {
                sum = sum.add(p.getZnesekPopust());
            }
        }
        return sum;
    }

    /**
     * Delphi PreveriHotelKreditNaRacunu(racunId, vo=1):
     * Vrne true, če je na računu GOST_PRIJAVA_ID != 0 ali katerokoli plačilo PLACILO_ID != 99.
     */
    public static boolean preveriHotelKreditAliPlaciloNaRacunu(RacunTp racun) {
        if (racun == null || racun.getRacPlaci() == null) return false;
        for (PlaciloTp pl : racun.getRacPlaci()) {
            if (pl != null && !pl.isRowDeleted()) {
                if (pl.getGostPrijavaId() != null && pl.getGostPrijavaId() != 0) return true;
                if (pl.getPlaciloId() != 99) return true;
            }
        }
        return false;
    }

    /**
     * Delphi PreveriPopustNaRacunu(racunId):
     * Vrne true, če ima račun kakršnokoli plačilo ali kakršenkoli popust / lojalnost na postavkah.
     */
    public static boolean preveriPopustAliPlaciloNaRacunu(RacunTp racun) {
        if (racun == null) return false;
        if (racun.getRacPlaci() != null) {
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl != null && !pl.isRowDeleted()) return true;
            }
        }
        if (racun.getRacPozic() != null) {
            for (PozicijaTp p : racun.getRacPozic()) {
                if (p != null && !p.isRowDeleted()) {
                    if (p.getZnesekPopust() != null && p.getZnesekPopust().compareTo(BigDecimal.ZERO) > 0) return true;
                    if (p.getLojalnostPopust() != null && p.getLojalnostPopust().compareTo(BigDecimal.ZERO) > 0) return true;
                    if (p.getZnesekLojalnost() != null && p.getZnesekLojalnost().abs().compareTo(BigDecimal.ZERO) > 0) return true;
                }
            }
        }
        return false;
    }

    /**
     * Delphi PreveriPopustLojalnostNaRacunu(racunId):
     * Vrne true, če ima vsaj ena postavka LOJALNOST_POPUST > 0 ali ZNESEK_LOJALNOST > 0.
     */
    public static boolean preveriPopustLojalnostNaRacunu(RacunTp racun) {
        if (racun == null || racun.getRacPozic() == null) return false;
        for (PozicijaTp p : racun.getRacPozic()) {
            if (p != null && !p.isRowDeleted()) {
                if (p.getLojalnostPopust() != null && p.getLojalnostPopust().compareTo(BigDecimal.ZERO) > 0) return true;
                if (p.getZnesekLojalnost() != null && p.getZnesekLojalnost().abs().compareTo(BigDecimal.ZERO) > 0) return true;
            }
        }
        return false;
    }

    /**
     * Delphi BrisiAkcijaPopustLojalnostNaRacunu(racunId):
     * Ponastavi lojalnostne popuste in morebitne akcijske cene na cenik, pokliče akcijaStornoKupon,
     * počisti AKCIJA_ID / TIP_AKCIJE / KUPON_ID na glavi in shrani račun na strežnik.
     */
    public static RacunTp brisiAkcijaPopustLojalnostNaRacunu(String serverUrl, String token, int mobileId, RacunTp currentRacun) throws Exception {
        Globals g = Globals.getInstance();
        RacunTp working = currentRacun.deepCopy();
        if (working.getOriginalObject() == null) {
            working.setOriginalObject(currentRacun.deepCopy());
        }

        List<CenikListAdapter.CenikItem> cenik = g.getCachedCenik();
        if (working.getRacPozic() != null) {
            for (PozicijaTp poz : working.getRacPozic()) {
                if (poz == null || poz.isRowDeleted()) continue;
                poz.setNeNarocaj(true);

                BigDecimal cenikCena = null;
                if (poz.getNivo4Id() != null && (poz.getPaketNivo4Id() == null || poz.getPaketNivo4Id() == 0)) {
                    for (CenikListAdapter.CenikItem ci : cenik) {
                        if (ci != null && ci.nivo4Id == poz.getNivo4Id()) {
                            ci.updateCenaForCurrentState();
                            double ep = (poz.getEnotaProdajeId() != null && poz.getEnotaProdajeId().doubleValue() > 0)
                                    ? poz.getEnotaProdajeId().doubleValue() : 1.0;
                            cenikCena = g.izracunajCenoPolnjenje(ci.cena, ep, ci.polnjenje, ci.em);
                            break;
                        }
                    }
                }

                boolean popraviCeno = cenikCena != null && poz.getCena() != null
                        && cenikCena.subtract(poz.getCena()).abs().compareTo(new BigDecimal("0.01")) > 0;
                boolean imaLoj = (poz.getLojalnostPopust() != null && poz.getLojalnostPopust().compareTo(BigDecimal.ZERO) != 0)
                        || (poz.getZnesekLojalnost() != null && poz.getZnesekLojalnost().compareTo(BigDecimal.ZERO) != 0);

                if (imaLoj || popraviCeno) {
                    poz.setLojalnostPopust(BigDecimal.ZERO);
                    poz.setZnesekLojalnost(BigDecimal.ZERO);
                    if (popraviCeno) {
                        poz.setCena(cenikCena);
                    }
                    poz.recalculateZnesek();
                    double dp = poz.getStopnjaDavka();
                    if (dp > 0 && poz.getZnesek().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal zd = poz.getZnesek().multiply(BigDecimal.valueOf(dp))
                                .divide(BigDecimal.valueOf(100.0 + dp), 4, RoundingMode.HALF_UP);
                        poz.setZnesekDavka(zd);
                    }
                }
            }
        }

        RosKasaSoapClient.akcijaStornoKupon(serverUrl, token, working.getRacunId());

        working.setAkcijaId(0);
        working.setTipAkcije(0);
        working.setKuponId("");
        working.posodobiZnesekIzNarocila();
        working.preracunajVsote();

        GetRacunRsTp saved = RosKasaSoapClient.setRacun(serverUrl, token, mobileId, working);
        if (saved != null && saved.isSuccess() && saved.getRacGlava() != null) {
            return enrichNamesOnRacun(saved.getRacGlava(), working);
        }
        String f = (saved != null && !saved.getFault().isEmpty()) ? saved.getFault() : "Napaka setRacun";
        throw new Exception(f);
    }

    private static RacunTp enrichNamesOnRacun(RacunTp returned, RacunTp fallback) {
        if (returned == null) return fallback;
        Globals g = Globals.getInstance();
        if ((returned.getRacPozic() == null || returned.getRacPozic().isEmpty()) && fallback != null && fallback.getRacPozic() != null) {
            returned.setRacPozic(fallback.getRacPozic());
        }
        if ((returned.getRacPlaci() == null || returned.getRacPlaci().isEmpty()) && fallback != null && fallback.getRacPlaci() != null) {
            returned.setRacPlaci(fallback.getRacPlaci());
        }
        if (returned.getRacPozic() != null && !returned.getRacPozic().isEmpty()) {
            for (PozicijaTp p : returned.getRacPozic()) {
                if (p != null && (p.getNaziv() == null || p.getNaziv().trim().isEmpty()) && p.getNivo4Id() != null) {
                    String naz = g.findNazivByNivo4Id(p.getNivo4Id());
                    if (naz != null && !naz.trim().isEmpty()) {
                        p.setNaziv(naz.trim());
                    }
                }
            }
            returned.posodobiZnesekIzNarocila();
        }
        returned.preracunajVsote();
        return returned;
    }

    private static void showMsg(Context context, String msg) {
        new AlertDialog.Builder(context)
                .setTitle("Kuponi in akcije")
                .setMessage(msg)
                .setPositiveButton("V redu", null)
                .show();
    }

    private static class MainViewHolder extends RecyclerView.ViewHolder {
        final android.widget.CheckedTextView checkedTextView;

        MainViewHolder(@NonNull View itemView) {
            super(itemView);
            checkedTextView = itemView.findViewById(android.R.id.text1);
        }
    }

    private static class BatchViewHolder extends RecyclerView.ViewHolder {
        final TextView textView;

        BatchViewHolder(@NonNull View itemView) {
            super(itemView);
            textView = itemView.findViewById(android.R.id.text1);
        }
    }
}
