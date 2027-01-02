package si.ros.RosKasa.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import si.ros.RosKasa.AppPreferences;
import si.ros.RosKasa.Globals;
import si.ros.RosKasa.MainActivity;
import si.ros.RosKasa.databinding.FragmentLoginBinding;
import si.ros.RosKasa.models.HitraTipkaTp;
import si.ros.RosKasa.models.LojalnostnaTp;
import si.ros.RosKasa.models.MobileSetupTp;
import si.ros.RosKasa.models.NacPlacTp;
import si.ros.RosKasa.models.OsebaTokenResult;
import si.ros.RosKasa.models.OsebaTp;
import si.ros.RosKasa.models.PraviceConsts;
import si.ros.RosKasa.nfc.NfcHelper;
import si.ros.RosKasa.soap.RosKasaSoapClient;

public class LoginFragment extends Fragment {

    private FragmentLoginBinding binding;
    private AppPreferences prefs;
    private int pinFailedAttempts = 0;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        prefs = new AppPreferences(requireContext());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).resetTapOnRecoverPrijava();
        }

        prefs.loadSavedMobIni(Globals.getInstance());
        if (Globals.getInstance().getCachedOsebje().isEmpty()) {
            prefs.loadSavedSifranti();
        }

        updateUiMode();

        if (prefs.isRegistered()) {
            runStartupSync();
        }

        final boolean[] isPasswordVisible = {false};
        binding.btnTogglePassword.setOnClickListener(v -> {
            isPasswordVisible[0] = !isPasswordVisible[0];
            if (isPasswordVisible[0]) {
                binding.etPassword.setTransformationMethod(android.text.method.HideReturnsTransformationMethod.getInstance());
                binding.btnTogglePassword.setColorFilter(android.graphics.Color.parseColor("#4CAF50"));
            } else {
                binding.etPassword.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
                binding.btnTogglePassword.setColorFilter(android.graphics.Color.parseColor("#CCCCCC"));
            }
            binding.etPassword.setSelection(binding.etPassword.getText().length());
        });

        binding.tvTitle.setOnLongClickListener(v -> {
            if (binding.btnResetConfig.getVisibility() != View.VISIBLE) {
                binding.btnResetConfig.setVisibility(View.VISIBLE);
                Toast.makeText(requireContext(), "Gumb za ponastavitev omogočen", Toast.LENGTH_SHORT).show();
            }
            return true;
        });

        binding.btnRegister.setOnClickListener(v -> handleRegistration());
        binding.btnLoginPin.setOnClickListener(v -> handlePinLogin());
        binding.etPinCode.setOnEditorActionListener((v, actionId, event) -> {
            handlePinLogin();
            return true;
        });

        binding.btnRetryStartup.setOnClickListener(v -> runStartupSync());
        binding.btnChangeServerUrl.setOnClickListener(v -> {
            if (!isAdded()) return;
            ChangeServerUrlDialog.show(requireContext(), prefs, (newUrl, verifiedSetup) -> {
                if (!isAdded() || binding == null) return;
                hideStartupError();
                Toast.makeText(requireContext(), si.ros.RosKasa.R.string.change_url_saved_ok, Toast.LENGTH_LONG).show();
                updateUiMode();
                final android.content.Context appCtx = requireContext().getApplicationContext();
                si.ros.RosKasa.cache.LocalCacheManager.invalidateLargeSifrantiCache(appCtx);
                int mId = 1;
                try { mId = Integer.parseInt(prefs.getMobileId()); } catch (Exception ignored) {}
                final int finalMId = mId;
                binding.progressBar.setVisibility(View.VISIBLE);
                executor.execute(() -> {
                    String sifrantiSource = ensureLargeSifrantiLoaded(appCtx, finalMId);
                    Globals.getInstance().logStartupCompletedIfPending(sifrantiSource);
                    Globals.getInstance().posljiOfflineKronologijo();
                    mainHandler.post(() -> {
                        if (isAdded() && binding != null) {
                            binding.progressBar.setVisibility(View.GONE);
                            updateUiMode();
                        }
                    });
                });
            });
        });
        binding.btnCloseApp.setOnClickListener(v -> {
            Globals.getInstance().vpisiKronologijo("Zapiranje aplikacije ob neuspešnem zagonu");
            if (getActivity() != null) {
                getActivity().finishAffinity();
            }
        });

        binding.btnResetConfig.setOnClickListener(v -> {
            prefs.clearAll();
            hideStartupError();
            binding.etServerUrl.setText("");
            binding.etMobileId.setText("");
            binding.etUsername.setText("");
            binding.etPassword.setText("");
            updateUiMode();
            Toast.makeText(requireContext(), "Nastavitve ponastavljene", Toast.LENGTH_SHORT).show();
        });
    }

    private void showStartupError(String reason) {
        if (!isAdded() || binding == null) return;
        String currentUrl = prefs.getServerUrl();
        String msg = "Neuspešen zagon (strežnik ni dosegljiv)\nURL: " + currentUrl;
        if (reason != null && !reason.trim().isEmpty()) {
            msg += "\n" + reason.trim();
        }
        binding.tvStartupError.setText(msg);
        binding.layoutStartupError.setVisibility(View.VISIBLE);
    }

    private void hideStartupError() {
        if (binding != null) {
            binding.layoutStartupError.setVisibility(View.GONE);
        }
    }

    private void runStartupSync() {
        if (!isAdded() || binding == null || !prefs.isRegistered()) return;
        // getAppConfig vedno svež ob zagonu (skladno z Delphi SetupIzWeba(True) + CheckPovezava)
        final android.content.Context appCtx = requireContext().getApplicationContext();
        if (!Globals.isNetworkAvailable(requireContext())) {
            Toast.makeText(requireContext(), "Opozorilo: Ni internetne povezave! Uporabljeni bodo lokalni podatki.", Toast.LENGTH_LONG).show();
            Globals.getInstance().vpisiOnNapakaKronologija("Zagon CheckPovezava", "[NI POVEZAVE NA INTERNET] Naprava ob zagonu nima internetne povezave");
            showStartupError("Ni internetne povezave.");
            // Tudi brez povezave poskusi prednaložiti lokalno shranjene šifrante
            executor.execute(() -> si.ros.RosKasa.cache.LocalCacheManager.loadLargeSifrantiIfValid(appCtx));
            return;
        }

        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnRetryStartup.setEnabled(false);
        executor.execute(() -> {
            try {
                int mId = 1;
                try { mId = Integer.parseInt(prefs.getMobileId()); } catch (Exception ignored) {}
                MobileSetupTp setup = RosKasaSoapClient.getAppConfig(prefs.getServerUrl(), prefs.getToken(), mId);
                prefs.saveMobileSetup(setup);
                String sifrantiSource = ensureLargeSifrantiLoaded(appCtx, mId);
                Globals.getInstance().logStartupCompletedIfPending(sifrantiSource);
                Globals.getInstance().posljiOfflineKronologijo();
                mainHandler.post(() -> {
                    if (isAdded() && binding != null) {
                        binding.progressBar.setVisibility(View.GONE);
                        binding.btnRetryStartup.setEnabled(true);
                        hideStartupError();
                        updateUiMode();
                    }
                });
            } catch (Exception e) {
                Log.w("LoginFragment", "Napaka pri zagonu getAppConfig/šifranti: " + e.getMessage());
                if (!RosKasaSoapClient.isServerExceptionLogged(e)) {
                    Globals.getInstance().vpisiOnNapakaKronologija("Zagon RosKasa v" + Globals.getInstance().getAppVersionInfo(), e);
                }
                final String errText = RosKasaSoapClient.formatServerException(e);
                mainHandler.post(() -> {
                    if (isAdded() && binding != null) {
                        binding.progressBar.setVisibility(View.GONE);
                        binding.btnRetryStartup.setEnabled(true);
                        showStartupError(errText);
                    }
                });
            }
        });
    }

    private void updateUiMode() {
        boolean hasSavedConfig = prefs.hasSavedUrl() && prefs.hasSavedToken();
        binding.btnResetConfig.setVisibility(hasSavedConfig ? View.GONE : View.VISIBLE);

        if (prefs.isRegistered()) {
            binding.containerFirstRun.setVisibility(View.GONE);
            binding.containerRegularLogin.setVisibility(View.VISIBLE);

            boolean hidePinLogin = Globals.getInstance().ispHidPrijava() || !Globals.getInstance().isPinLogin();
            if (hidePinLogin) {
                binding.layoutPinLogin.setVisibility(View.GONE);
                binding.tvNfcHint.setVisibility(Globals.getInstance().isAndroidNfcIzklop() ? View.GONE : View.VISIBLE);
                binding.etPinCode.clearFocus();
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(binding.etPinCode.getWindowToken(), 0);
                }
            } else {
                binding.layoutPinLogin.setVisibility(View.VISIBLE);
                binding.tvNfcHint.setVisibility(Globals.getInstance().isAndroidNfcIzklop() ? View.GONE : View.VISIBLE);
                binding.etPinCode.post(() -> {
                    if (binding != null) binding.etPinCode.requestFocus();
                });
            }
        } else {
            binding.containerFirstRun.setVisibility(View.VISIBLE);
            binding.containerRegularLogin.setVisibility(View.GONE);
            if (binding.etServerUrl.getText().toString().trim().isEmpty()) {
                if (prefs.hasSavedUrl()) {
                    binding.etServerUrl.setText(prefs.getServerUrl());
                } else {
                    binding.etServerUrl.setText("");
                }
            }
        }
    }

    private void handleRegistration() {
        String rawUrl = binding.etServerUrl.getText().toString().trim();
        String mobileId = binding.etMobileId.getText().toString().trim();
        String uIme = binding.etUsername.getText().toString().trim();
        String geslo = binding.etPassword.getText().toString().trim();

        // Google Play Demo bypass (skladno z Delphi FormPrijava / demo registracija)
        if (("DemoGooglePlay".equalsIgnoreCase(uIme) && "1DemoApprove6840".equals(geslo))
                || "demo".equalsIgnoreCase(rawUrl)) {
            rawUrl = "https://web.ros.si/ora/r16f/asmx/kasa.asmx";
            binding.etServerUrl.setText(rawUrl);
            mobileId = "6";
            binding.etMobileId.setText(mobileId);

            // Demo prijava: ne uporabljamo uIme/geslo in ne kličemo getOsebaToken,
            // temveč neposredno shranimo url, mobileId in demo token (ekvivalent veljavnemu tokenu na napravi)
            final String demoToken = "lpdZEc84S0ahF-jZz0RaLg";
            final String demoMobileId = mobileId;
            final String demoUrl = RosKasaSoapClient.formatEndpoint(rawUrl);
            if (!demoUrl.equals(rawUrl)) {
                binding.etServerUrl.setText(demoUrl);
            }

            final android.content.Context appCtx = requireContext().getApplicationContext();
            si.ros.RosKasa.cache.LocalCacheManager.invalidateLargeSifrantiCache(appCtx);
            prefs.saveDeviceInfo(demoUrl, demoMobileId, demoToken);

            if (!Globals.isNetworkAvailable(requireContext())) {
                Toast.makeText(requireContext(), "Opozorilo: Ni internetne povezave! Uporabljeni bodo lokalni podatki.", Toast.LENGTH_LONG).show();
                Globals.getInstance().vpisiOnNapakaKronologija("Zagon CheckPovezava", "[NI POVEZAVE NA INTERNET] Naprava ob zagonu nima internetne povezave");
                updateUiMode();
                return;
            }

            binding.progressBar.setVisibility(View.VISIBLE);
            binding.btnRegister.setEnabled(false);

            executor.execute(() -> {
                try {
                    int mId = 1;
                    try { mId = Integer.parseInt(demoMobileId); } catch (Exception ignored) {}
                    MobileSetupTp setup = RosKasaSoapClient.getAppConfig(demoUrl, demoToken, mId);
                    prefs.saveMobileSetup(setup);
                    String sifrantiSource = ensureLargeSifrantiLoaded(appCtx, mId);
                    Globals.getInstance().logStartupCompletedIfPending(sifrantiSource);
                    Globals.getInstance().posljiOfflineKronologijo();
                    mainHandler.post(() -> {
                        if (isAdded() && binding != null) {
                            binding.progressBar.setVisibility(View.GONE);
                            binding.btnRegister.setEnabled(true);
                            updateUiMode();
                        }
                    });
                } catch (Exception e) {
                    Log.w("LoginFragment", "Napaka pri demo zagonu getAppConfig/šifranti: " + e.getMessage());
                    if (!RosKasaSoapClient.isServerExceptionLogged(e)) {
                        Globals.getInstance().vpisiOnNapakaKronologija("Zagon RosKasa v" + Globals.getInstance().getAppVersionInfo(), e);
                    }
                    mainHandler.post(() -> {
                        if (isAdded() && binding != null) {
                            binding.progressBar.setVisibility(View.GONE);
                            binding.btnRegister.setEnabled(true);
                            Toast.makeText(requireContext(), "Povezava ni uspela: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            updateUiMode();
                        }
                    });
                }
            });
            return;
        }

        rawUrl = rawUrl.replaceAll("\\s+", "");
        if (rawUrl.isEmpty() || mobileId.isEmpty() || uIme.isEmpty() || geslo.isEmpty()) {
            Toast.makeText(requireContext(), "Prosim izpolnite vsa polja!", Toast.LENGTH_SHORT).show();
            return;
        }

        final String finalMobileId = mobileId;
        final String finalUIme = uIme;
        final String finalGeslo = geslo;
        final String url = RosKasaSoapClient.formatEndpoint(rawUrl);
        if (!url.equals(rawUrl)) {
            binding.etServerUrl.setText(url);
        }

        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnRegister.setEnabled(false);

        executor.execute(() -> {
            try {
                OsebaTokenResult result = RosKasaSoapClient.getOsebaToken(url, finalUIme, finalGeslo);
                if (result.isSuccess()) {
                    prefs.saveDeviceInfo(url, finalMobileId, result.getToken());

                    int mId = 1;
                    try { mId = Integer.parseInt(finalMobileId); } catch (Exception ignored) {}

                    // Delphi: Odgovor := R16K.Servis.aktivirajMobile(StrToInt(edMobileId.text), Token);
                    // Strežnik s tem postavi mobile.aktivnost na 'D'
                    try {
                        RosKasaSoapClient.aktivirajMobile(url, mId, result.getToken());
                    } catch (Exception aktEx) {
                        Log.w("LoginFragment", "aktivirajMobile opozorilo: " + aktEx.getMessage());
                    }

                    // Pridobi še zagonske nastavitve strežnika (MobileSetup)
                    try {
                        MobileSetupTp setup = RosKasaSoapClient.getAppConfig(url, result.getToken(), mId);
                        prefs.saveMobileSetup(setup);
                        android.content.Context appCtx = getContext() != null ? getContext().getApplicationContext() : Globals.getInstance().getAppContext();
                        String sifrantiSource = ensureLargeSifrantiLoaded(appCtx, mId);
                        Globals.getInstance().logStartupCompletedIfPending(sifrantiSource);
                    } catch (Exception setupEx) {
                        // Ignoriramo napako pri pridobivanju setupa (uporabi se fallback)
                    }

                    mainHandler.post(() -> {
                        binding.progressBar.setVisibility(View.GONE);
                        binding.btnRegister.setEnabled(true);
                        Toast.makeText(requireContext(), "Registracija uspešna! Dobrodošli, " + result.getNaziv(), Toast.LENGTH_LONG).show();
                        updateUiMode();
                    });
                } else {
                    mainHandler.post(() -> {
                        binding.progressBar.setVisibility(View.GONE);
                        binding.btnRegister.setEnabled(true);
                        Toast.makeText(requireContext(), "Napaka: " + result.getFault(), Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnRegister.setEnabled(true);
                    Toast.makeText(requireContext(), "Povezava ni uspela: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getActivity() instanceof MainActivity mainAct) {
            mainAct.setOnNfcTagReadListener(cardInfo -> mainHandler.post(() -> handleNfcLogin(cardInfo)));
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).setOnNfcTagReadListener(null);
        }
    }

    private void handleNfcLogin(NfcHelper.NfcCardInfo cardInfo) {
        if (cardInfo == null) return;
        Globals g = Globals.getInstance();
        if (g.isAndroidNfcIzklop()) {
            Log.d("LoginFragment", "NFC prijava je izklopljena (ANDROIDNFCIZKLOP=D).");
            return;
        }
        Log.d("LoginFragment", "NFC kartica zaznana: " + cardInfo);
        if (g.getCachedOsebje().isEmpty()) {
            prefs.loadSavedSifranti();
        }

        // Poskusi najti osebo po standardni decimalni in hex obliki
        OsebaTp oseba = g.najdiOseboZaKartico(cardInfo.decimalId);
        if (oseba == null) {
            oseba = g.najdiOseboZaKartico(cardInfo.hexId);
        }
        // Poskusi še z obrnjenim vrstnim redom bajtov (Little Endian)
        if (oseba == null && cardInfo.reversedDecimalId != null && !cardInfo.reversedDecimalId.isEmpty()) {
            oseba = g.najdiOseboZaKartico(cardInfo.reversedDecimalId);
        }
        if (oseba == null && cardInfo.reversedHexId != null && !cardInfo.reversedHexId.isEmpty()) {
            oseba = g.najdiOseboZaKartico(cardInfo.reversedHexId);
        }

        if (oseba == null) {
            Toast.makeText(requireContext(), "Neznana RFID / NFC kartica (HEX: " + cardInfo.hexId + " / DEC: " + cardInfo.decimalId + ")", Toast.LENGTH_LONG).show();
            return;
        }

        potrdiPrijavoOsebe(oseba);
    }

    private void handlePinLogin() {
        if (Globals.getInstance().ispHidPrijava() || !Globals.getInstance().isPinLogin()) {
            return;
        }
        String pin = binding.etPinCode.getText().toString().trim();
        if (pin.isEmpty() || "0".equals(pin)) {
            binding.etPinCode.setText("");
            Toast.makeText(requireContext(), "Vnesite veljavno PIN kodo!", Toast.LENGTH_SHORT).show();
            return;
        }

        Globals g = Globals.getInstance();
        if (g.getCachedOsebje().isEmpty()) {
            prefs.loadSavedSifranti();
        }

        OsebaTp oseba = g.najdiOseboZaPin(pin);
        if (oseba == null) {
            binding.etPinCode.setText("");
            pinFailedAttempts++;
            if (pinFailedAttempts >= 3) {
                Toast.makeText(requireContext(), "3 neuspešni poskusi prijave! Aplikacija se zapira.", Toast.LENGTH_LONG).show();
                if (getActivity() != null) {
                    getActivity().finishAffinity();
                }
                return;
            }
            Toast.makeText(requireContext(), "Napačna PIN koda! (Poskus " + pinFailedAttempts + "/3)", Toast.LENGTH_SHORT).show();
            return;
        }

        pinFailedAttempts = 0;
        binding.etPinCode.setText("");
        potrdiPrijavoOsebe(oseba);
    }

    private void potrdiPrijavoOsebe(OsebaTp oseba) {
        Globals g = Globals.getInstance();
        if (g.ispCheckPinPotekel() && oseba.isPinPotekel()) {
            Toast.makeText(requireContext(), "PIN kodi je potekel datum veljavnosti!", Toast.LENGTH_LONG).show();
            return;
        }

        if (!g.osebiDovoljeno(oseba.getOsebaId(), PraviceConsts.SLahkoDelaSKaso)) {
            Toast.makeText(requireContext(), "Oseba '" + oseba.getNaziv() + "' nima pravice za delo s kaso!", Toast.LENGTH_LONG).show();
            return;
        }

        g.setTekocaOseba(oseba);
        g.posljiOfflineKronologijo();
        // [DEBUG-TOAST] Toast.makeText(requireContext(), "Prijava uspešna: " + oseba.getNaziv(), Toast.LENGTH_SHORT).show();

        // Osveži nastavitve in naloži 6 velikih šifrantov (iz lokalnega disk cache če je veljaven, sicer SOAP)
        final android.content.Context appCtx = requireContext().getApplicationContext();
        if (prefs.isRegistered()) {
            executor.execute(() -> {
                try {
                    int mId = 1;
                    try { mId = Integer.parseInt(prefs.getMobileId()); } catch (Exception ignored) {}

                    boolean hasConfigAlready = g.getCasGetAppConfig() != null && !g.getCasGetAppConfig().isEmpty();
                    if (!hasConfigAlready && Globals.isNetworkAvailable(appCtx)) {
                        MobileSetupTp setup = RosKasaSoapClient.getAppConfig(prefs.getServerUrl(), prefs.getToken(), mId);
                        prefs.saveMobileSetup(setup);
                    }

                    // Enkratna SixTap recovery kontrola šele PO prijavi in osvežitvi getAppConfig
                    if (getActivity() instanceof MainActivity mainAct) {
                        mainAct.runOnUiThread(mainAct::tapOnRecoverExecute);
                    }

                    // Preverjanje CENA2 (vikend / prazniki) pri zagonu programa
                    if (g.isPrazniki() && !g.isCena2Aktivna() && Globals.isNetworkAvailable(appCtx)) {
                        try {
                            boolean jePraznik = RosKasaSoapClient.vrniPraznike(prefs.getServerUrl(), prefs.getToken(), new Date(), g.getPraznikiObrat());
                            if (jePraznik) {
                                g.setCena2Aktivna(true);
                                g.vpisiKronologijo("Preklop cenika na cena2! - prazniki");
                            }
                        } catch (Exception ignored) {}
                    }
                    if (g.isCena2Vikend() && !g.isCena2Aktivna()) {
                        LocalDate today = LocalDate.now();
                        int dayOfWeek = today.getDayOfWeek().getValue();
                        boolean isWeekend = g.isPetekWend() ? (dayOfWeek >= 5) : (dayOfWeek >= 6);
                        if (isWeekend) {
                            g.setCena2Aktivna(true);
                            g.vpisiKronologijo("Preklop cenika na cena2! - CENA2VIKEND");
                        }
                    }

                    // Poskusi naložiti 6 velikih šifrantov iz pomnilnika, disk JSON cache (CenikLokalno + CenikStDniObnova) ali SOAP
                    String sifrantiSource = ensureLargeSifrantiLoaded(appCtx, mId);
                    g.logStartupCompletedIfPending(sifrantiSource);
                } catch (Exception ignored) {}
            });
        }

        if (getActivity() instanceof MainActivity mainAct) {
            mainAct.navigateToFragment(new MizeFragment());
        }
    }

    /**
     * Naloži 6 velikih šifrantov (NacPlac, Cenik+CenikVrVr+CenikVrCene, HitreTipke, Dodatki, StornoRazlogi, Lojalnostna).
     * Upošteva parameter CENIKLOKALNO='D' in CENIKSTDNIOBNOVA za hiter zagon iz lokalnega JSON predpomnilnika.
     */
    private String ensureLargeSifrantiLoaded(android.content.Context appCtx, int mId) {
        Globals g = Globals.getInstance();
        if (g.hasCachedCenik() && g.hasCachedHitreTipke() && g.hasCachedPlacila()) {
            return "MEMORY";
        }

        if (si.ros.RosKasa.cache.LocalCacheManager.loadLargeSifrantiIfValid(appCtx)) {
            return "CACHE";
        }

        if (appCtx != null && !Globals.isNetworkAvailable(appCtx)) {
            return "OFFLINE";
        }

        // 1. Plačilne metode (getNacPlac2)
        try {
            List<NacPlacTp> placila = RosKasaSoapClient.getNacPlac2(prefs.getServerUrl(), prefs.getToken(), mId);
            g.filterAndSetCachedPlacila(placila);
        } catch (Exception ex) {
            Log.w("LoginFragment", "Napaka pri nalaganju plačil: " + ex.getMessage());
        }

        // 2. Cenik (+ CenikVrVr + CenikVrCene)
        int strmId = (g.getTocilnicaId() != null && g.getTocilnicaId() > 0)
                ? g.getTocilnicaId()
                : (prefs.getTocilnicaId() > 0 ? prefs.getTocilnicaId() : prefs.getHisObrat());
        try {
            List<CenikListAdapter.CenikItem> cenik = RosKasaSoapClient.getCenik(prefs.getServerUrl(), prefs.getToken(), strmId);
            if (!cenik.isEmpty()) {
                g.setCachedCenik(cenik);
            }
        } catch (Exception ex) {
            Log.w("LoginFragment", "Napaka pri prednalaganju cenika: " + ex.getMessage());
        }

        // 3. Hitre tipke
        int tipkePosId = prefs.getTipkePosId();
        if (tipkePosId > 0) {
            try {
                List<HitraTipkaTp> tipke = RosKasaSoapClient.getHitreTipke(prefs.getServerUrl(), prefs.getToken(), tipkePosId);
                if (!tipke.isEmpty()) {
                    g.setCachedHitreTipke(tipke);
                }
            } catch (Exception ex) {
                Log.w("LoginFragment", "Napaka pri prednalaganju hitrih tipk: " + ex.getMessage());
            }
        }

        // 4. Dodatki
        try {
            RosKasaSoapClient.getDodatki(prefs.getServerUrl(), prefs.getToken());
        } catch (Exception ignored) {}

        // 5. Storno razlogi
        try {
            List<si.ros.RosKasa.models.StornoRazlogTp> sr = RosKasaSoapClient.getStornoRazlogi(prefs.getServerUrl(), prefs.getToken());
            if (!sr.isEmpty()) g.setCachedStornoRazlogi(sr);
        } catch (Exception ignored) {}

        // 6. Lojalnostni popusti
        if (g.ispLojalnostPopust()) {
            try {
                List<LojalnostnaTp> loj = RosKasaSoapClient.getLojalnostna(prefs.getServerUrl(), prefs.getToken());
                if (!loj.isEmpty()) {
                    g.setCachedLojalnostna(loj);
                }
            } catch (Exception ex) {
                Log.w("LoginFragment", "Napaka pri prednalaganju lojalnostnih popustov: " + ex.getMessage());
            }
        }

        if (g.isCenikLokalno() && appCtx != null) {
            si.ros.RosKasa.cache.LocalCacheManager.saveLargeSifranti(appCtx);
        }
        return "WS";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
