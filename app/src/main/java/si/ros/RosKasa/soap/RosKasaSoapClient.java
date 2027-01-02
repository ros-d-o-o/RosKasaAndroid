package si.ros.RosKasa.soap;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.ksoap2.SoapEnvelope;
import org.ksoap2.SoapFault;
import org.ksoap2.serialization.PropertyInfo;
import org.ksoap2.serialization.SoapObject;
import org.ksoap2.serialization.SoapSerializationEnvelope;
import org.ksoap2.transport.HttpTransportSE;

import java.io.EOFException;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.SSLException;
import org.ksoap2.transport.HttpResponseException;
import org.xmlpull.v1.XmlPullParserException;

import si.ros.RosKasa.Globals;

import si.ros.RosKasa.models.AkcijaArtikelTp;
import si.ros.RosKasa.models.AkcijaTp;
import si.ros.RosKasa.models.CenikVrVrTp;
import si.ros.RosKasa.models.DodatekTp;
import si.ros.RosKasa.models.GetRacunRsTp;
import si.ros.RosKasa.models.HitraTipkaTp;
import si.ros.RosKasa.models.KronologijaTp;
import si.ros.RosKasa.models.MizaTp;
import si.ros.RosKasa.models.MobileSetupTp;
import si.ros.RosKasa.models.NacPlacTp;
import si.ros.RosKasa.models.OsebaTokenResult;
import si.ros.RosKasa.models.OsebaTp;
import si.ros.RosKasa.models.PlaciloTp;
import si.ros.RosKasa.models.PozicijaTp;
import si.ros.RosKasa.models.PrioritetaProjektaTp;
import si.ros.RosKasa.models.RacunSeznamItem;
import si.ros.RosKasa.models.RacunTp;
import si.ros.RosKasa.models.StornoRazlogTp;
import si.ros.RosKasa.models.StornoResult;
import si.ros.RosKasa.models.TarifaTp;
import si.ros.RosKasa.models.KartprijTp;
import si.ros.RosKasa.models.PartnerTp;
import si.ros.RosKasa.models.IzpisanTp;
import si.ros.RosKasa.models.LojalnostnaTp;
import si.ros.RosKasa.models.DelovniNalogTp;
import si.ros.RosKasa.models.SoapReportResult;
import si.ros.RosKasa.models.AkcijaTp;
import si.ros.RosKasa.models.SlipEmaTp;
import si.ros.RosKasa.ui.CenikListAdapter;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.util.Locale;

public class RosKasaSoapClient {
    public static final String NAMESPACE = "http://ros.si/R16";
    private static final int TIMEOUT_MS = 15000;
    private static final String TAG = "RosKasaSoapClient";
    private static final ExecutorService asyncExecutor = Executors.newCachedThreadPool();
    private static volatile Handler mainHandler;

    private static void postToMain(Runnable r) {
        if (r == null) return;
        try {
            if (mainHandler == null) {
                Looper mainLooper = Looper.getMainLooper();
                if (mainLooper != null) {
                    mainHandler = new Handler(mainLooper);
                }
            }
            if (mainHandler != null) {
                mainHandler.post(r);
            } else {
                r.run();
            }
        } catch (Throwable ignored) {
            // V JVM unit testih Looper ni inicializiran
            r.run();
        }
    }

    public interface OnSoapErrorListener {
        void onError(String method, String errorMessage);
    }

    private static OnSoapErrorListener errorListener;
    private static final Set<Throwable> loggedServerExceptions =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    public static void setErrorListener(OnSoapErrorListener listener) {
        errorListener = listener;
    }

    public static boolean isServerExceptionLogged(Throwable t) {
        if (t == null) return false;
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth < 6) {
            if (loggedServerExceptions.contains(cur)) return true;
            cur = cur.getCause();
            depth++;
        }
        return false;
    }

    public static boolean markExceptionAsLogged(Throwable t) {
        if (t == null) return false;
        if (isServerExceptionLogged(t)) return false;
        loggedServerExceptions.add(t);
        return true;
    }

    private static boolean isKronologijaMethod(String methodName) {
        return methodName != null && methodName.toLowerCase(Locale.US).contains("kronolog");
    }

    public static boolean isConnectivityFailure(Throwable t) {
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth < 6) {
            if (cur instanceof SocketTimeoutException
                    || cur instanceof UnknownHostException
                    || cur instanceof ConnectException
                    || cur instanceof NoRouteToHostException
                    || cur instanceof SSLException
                    || cur instanceof SocketException
                    || cur instanceof EOFException) {
                return true;
            }
            String m = cur.getMessage();
            if (m != null) {
                String low = m.toLowerCase(Locale.US);
                if (low.contains("timeout") || low.contains("timed out")
                        || low.contains("failed to connect") || low.contains("unable to resolve host")
                        || low.contains("network is unreachable") || low.contains("connection reset")
                        || low.contains("connection refused")) {
                    return true;
                }
            }
            cur = cur.getCause();
            depth++;
        }
        android.content.Context ctx = Globals.getInstance().getAppContext();
        return ctx != null && !Globals.isNetworkAvailable(ctx);
    }

    public static boolean isNetworkOrServerException(Throwable t) {
        if (isConnectivityFailure(t)) return true;
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth < 6) {
            if (cur instanceof HttpResponseException
                    || cur instanceof IOException
                    || cur instanceof XmlPullParserException) {
                return true;
            }
            cur = cur.getCause();
            depth++;
        }
        return false;
    }

    /**
     * Oblikuje jasen opis sistemske / omrežne napake za kronologijo ("OnNapaka ...").
     * Posebej obravnava tudi primer, ko ima SocketTimeoutException getMessage() == null.
     */
    public static String formatServerException(Throwable t) {
        if (t == null) return "Neznana napaka";

        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }

        android.content.Context appCtx = Globals.getInstance().getAppContext();
        boolean offline = (appCtx != null && !Globals.isNetworkAvailable(appCtx));

        String category = "";
        if (offline) {
            category = "[NI POVEZAVE NA INTERNET] ";
        } else if (t instanceof SocketTimeoutException || root instanceof SocketTimeoutException
                || containsIgnoreCase(t.getMessage(), "timeout") || containsIgnoreCase(t.getMessage(), "timed out")) {
            category = "[TIMEOUT] ";
        } else if (t instanceof UnknownHostException || root instanceof UnknownHostException
                || containsIgnoreCase(t.getMessage(), "unable to resolve host")) {
            category = "[DNS / NI POVEZAVE] ";
        } else if (t instanceof ConnectException || root instanceof ConnectException
                || t instanceof NoRouteToHostException || root instanceof NoRouteToHostException
                || containsIgnoreCase(t.getMessage(), "failed to connect")
                || containsIgnoreCase(t.getMessage(), "connection refused")
                || containsIgnoreCase(t.getMessage(), "network is unreachable")) {
            category = "[STREZNIK NI DOSEGLJIV] ";
        } else if (t instanceof SSLException || root instanceof SSLException) {
            category = "[SSL NAPAKA] ";
        } else if (t instanceof SocketException || root instanceof SocketException
                || t instanceof EOFException || root instanceof EOFException) {
            category = "[PREKINJENA POVEZAVA] ";
        } else if (t instanceof HttpResponseException) {
            category = "[HTTP " + ((HttpResponseException) t).getStatusCode() + "] ";
        } else if (t instanceof XmlPullParserException || root instanceof XmlPullParserException) {
            category = "[NEVELJAVEN ODGOVOR STREZNIKA] ";
        }

        String className = t.getClass().getSimpleName();
        String msg = t.getMessage();
        if ((msg == null || msg.trim().isEmpty()) && root != t && root.getMessage() != null && !root.getMessage().trim().isEmpty()) {
            msg = root.getClass().getSimpleName() + ": " + root.getMessage().trim();
        }
        if (msg == null || msg.trim().isEmpty()) {
            if (t instanceof SocketTimeoutException || root instanceof SocketTimeoutException) {
                return category + className + " (timeout)";
            }
            return category + className;
        }
        return category + className + ": " + msg.trim();
    }

    private static boolean containsIgnoreCase(String text, String sub) {
        return text != null && sub != null && text.toLowerCase(Locale.US).contains(sub.toLowerCase(Locale.US));
    }

    private static void logAndNotifyTransportException(String methodName, String extraInfo, Exception e) {
        if (isKronologijaMethod(methodName)) return;
        if (!markExceptionAsLogged(e)) return;
        String formatted = formatServerException(e);
        String ctx = (extraInfo != null && !extraInfo.trim().isEmpty())
                ? ("SOAP " + methodName + " " + extraInfo.trim())
                : ("SOAP " + methodName);
        Globals.getInstance().vpisiOnNapakaKronologija(ctx, formatted);
        if (errorListener != null) {
            postToMain(() -> errorListener.onError(methodName, formatted));
        }
    }

    private static void callSoapTransport(HttpTransportSE transport, String soapAction,
                                          SoapSerializationEnvelope envelope, String methodName) throws Exception {
        callSoapTransport(transport, soapAction, envelope, methodName, null);
    }

    private static void callSoapTransport(HttpTransportSE transport, String soapAction,
                                          SoapSerializationEnvelope envelope, String methodName, String extraInfo) throws Exception {
        try {
            transport.call(soapAction, envelope);
        } catch (Exception e) {
            logAndNotifyTransportException(methodName, extraInfo, e);
            throw e;
        }
    }

    public static void vpisKronologijeAsync(String serverUrl, String token, String mobileId, String opisOperacije, Integer osebaId, Integer obratId) {
        Globals.getInstance().vpisiKronologijo(serverUrl, token, mobileId, opisOperacije, osebaId, obratId);
    }

    public static void vpisKronologijeDebugL2Async(String serverUrl, String token, String mobileId, String opisOperacije, Integer osebaId, Integer obratId) {
        Globals.getInstance().vpisiKronologijoDebugL2(serverUrl, token, mobileId, opisOperacije, osebaId, obratId);
    }

    public static void vpisKronologijeAsyncDirect(String serverUrl, String token, String mobileId, String opisOperacije, Integer osebaId, Integer obratId) {
        vpisKronologijeAsyncDirect(serverUrl, token, mobileId, opisOperacije, osebaId, obratId, null);
    }

    public static void vpisKronologijeAsyncDirect(String serverUrl, String token, String mobileId, String opisOperacije, Integer osebaId, Integer obratId, String customDatumUra) {
        Globals g = Globals.getInstance();
        int finalOsebaId = (osebaId != null && osebaId > 0) ? osebaId : g.getTekocaOsebaId();
        int finalObratId = (obratId != null && obratId > 0) ? obratId : (g.getTocilnicaId() != null && g.getTocilnicaId() > 0 ? g.getTocilnicaId() : g.getHisObrat());

        if (opisOperacije != null && opisOperacije.length() > 950) {
            opisOperacije = opisOperacije.substring(0, 950);
        }

        // Če imamo Context, gre zapis vedno preko trajne lokalne vrste (izbriše se šele po uspešnem prenosu)
        if (g.getAppContext() != null) {
            si.ros.RosKasa.cache.KronologijaQueueManager.enqueue(
                    g.getAppContext(),
                    customDatumUra,
                    opisOperacije,
                    finalOsebaId,
                    finalObratId,
                    mobileId
            );
            si.ros.RosKasa.cache.KronologijaQueueManager.flushAsync(g.getAppContext(), serverUrl, token);
            return;
        }

        // Fallback, če Context izjemoma še ni inicializiran
        if (serverUrl == null || serverUrl.trim().isEmpty() || token == null || token.trim().isEmpty()) {
            return;
        }

        KronologijaTp kronologija = new KronologijaTp(opisOperacije, finalOsebaId, finalObratId);
        if (customDatumUra != null && !customDatumUra.trim().isEmpty()) {
            kronologija.setDatumUra(customDatumUra.trim());
        }

        asyncExecutor.execute(() -> {
            try {
                vpisKronologije(serverUrl, token, mobileId, kronologija);
                Log.d(TAG, "vpisKronologije USPEŠEN: " + kronologija.getOpisOperacije());
            } catch (Exception e) {
                String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
                Log.w(TAG, "vpisKronologije napaka: " + msg, e);
            }
        });
    }

    public static void vpisKronologije(String serverUrl, String token, String mobileId, KronologijaTp kronologija) throws Exception {
        if (kronologija == null) return;
        java.util.List<KronologijaTp> single = new java.util.ArrayList<>(1);
        single.add(kronologija);
        vpisKronologijeBatch(serverUrl, token, single);
    }

    public static void vpisKronologijeBatch(String serverUrl, String token, java.util.List<KronologijaTp> items) throws Exception {
        if (items == null || items.isEmpty()) return;
        if (serverUrl == null || serverUrl.trim().isEmpty()) {
            throw new IllegalStateException("Strežnik URL ni nastavljen.");
        }
        if (token == null || token.trim().isEmpty()) {
            throw new IllegalStateException("Avtentikacijski token ni nastavljen.");
        }

        String methodName = "insertKronologija";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "ArrayOfKronologijaTp");

        for (KronologijaTp kronologija : items) {
            if (kronologija == null) continue;
            String opis = kronologija.getOpisOperacije();
            if (opis != null && opis.length() > 950) {
                opis = opis.substring(0, 950);
            }
            SoapObject item = new SoapObject(NAMESPACE, "KronologijaTp");
            item.addProperty("DATUM_URA", kronologija.getDatumUra());
            item.addProperty("OBRAT_ID", kronologija.getObratId());
            item.addProperty("OPIS_OPERACIJE", opis != null ? opis : "");
            item.addProperty("OSEBA_ID", kronologija.getOsebaId());
            rq.addProperty("KronologijaTp", item);
        }

        request.addProperty("rq", rq);
        request.addProperty("token", token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        try {
            transport.call(soapAction, envelope);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response: " + transport.responseDump);
            checkResponseFault(envelope, methodName);
        } catch (Exception e) {
            if (transport.requestDump != null) Log.e(TAG, "insertKronologija Request: " + transport.requestDump);
            if (transport.responseDump != null) Log.e(TAG, "insertKronologija Response: " + transport.responseDump);
            throw e;
        }
    }

    public static OsebaTokenResult getOsebaToken(String serverUrl, String uIme, String geslo) throws Exception {
        String methodName = "getOsebaToken";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("uIme", uIme);
        request.addProperty("geslo", geslo);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        OsebaTokenResult result = new OsebaTokenResult();

        boolean transportFailed = false;
        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "uIme=" + uIme);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                result.setFault(fault.faultstring);
                result.setSuccess(false);
                notifyError(methodName, "SoapFault: " + fault.faultstring);
            } else if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getOsebaTokenResult")) {
                    Object resObj = response.getProperty("getOsebaTokenResult");
                    if (resObj instanceof SoapObject) {
                        response = (SoapObject) resObj;
                    }
                }

                String tokenVal = getPropertyStringSafe(response, "token");
                String nazivVal = getPropertyStringSafe(response, "naziv");
                String faultVal = getPropertyStringSafe(response, "fault");

                result.setToken(tokenVal);
                result.setNaziv(nazivVal);
                result.setFault(faultVal);

                if (faultVal != null && !faultVal.isEmpty()) {
                    notifyError(methodName, "SERVER FAULT: " + faultVal);
                }
                result.setSuccess(result.getFault() == null || result.getFault().isEmpty());
            }
        } catch (Exception e) {
            transportFailed = isServerExceptionLogged(e);
            String msg = formatServerException(e);
            String errorMsg = "getOsebaToken napaka: " + msg;
            Log.e(TAG, errorMsg, e);
            notifyError(methodName, errorMsg, e);
            result.setFault(msg);
            result.setSuccess(false);
        }

        if (!transportFailed) {
            String opis = "Klic getOsebaToken za uIme=" + uIme + " -> " + (result.isSuccess() ? "Uspeh" : "Napaka: " + result.getFault());
            vpisKronologijeAsync(serverUrl, result.getToken() != null ? result.getToken() : "", "", opis, 0, 0);
        }

        return result;
    }

    public static boolean aktivirajMobile(String serverUrl, int mobileId, String token) throws Exception {
        String methodName = "aktivirajMobile";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("mobileId", mobileId > 0 ? mobileId : 1);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "mobileId=" + mobileId);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            checkResponseFault(envelope, methodName);

            Log.d(TAG, "aktivirajMobile USPEŠNO za mobileId=" + mobileId);
            String opis = "Klic aktivirajMobile za mobileId=" + mobileId + " -> uspeh";
            vpisKronologijeAsync(serverUrl, token != null ? token : "", String.valueOf(mobileId), opis, 0, 0);
            return true;
        } catch (Exception e) {
            String msg = formatServerException(e);
            String errorMsg = "aktivirajMobile napaka: " + msg;
            Log.e(TAG, errorMsg, e);
            notifyError(methodName, errorMsg, e);
            throw e;
        }
    }

    public static MobileSetupTp getAppConfig(String serverUrl, String token) throws Exception {
        return getAppConfig(serverUrl, token, 1);
    }

    public static MobileSetupTp getAppConfig(String serverUrl, String token, int mobileId) throws Exception {
        String methodName = "getAppConfig";
        int finalMobId = mobileId > 0 ? mobileId : 1;

        try {
            MobileSetupTp setup = fetchMobileSetupRaw(serverUrl, token, finalMobId, true);

            // 1. nivo MOBINI: MOBILE_SETUP za MOBILE_SETUP_ID = 0.
            // Če ga strežnik že vrne v polju MOBINI0, ga uporabimo; sicer (kot v Delphi getAppConfig(0, token))
            // posebej preberemo getAppConfig(0, token) -> MobileSetup.MOBINI.
            if (setup.getMobIni0() == null || setup.getMobIni0().trim().isEmpty()) {
                try {
                    MobileSetupTp setup0 = fetchMobileSetupRaw(serverUrl, token, 0, false);
                    if (setup0 != null) {
                        if (setup0.getMobIni() != null && !setup0.getMobIni().trim().isEmpty()) {
                            setup.setMobIni0(setup0.getMobIni());
                        } else if (setup0.getMobIni0() != null && !setup0.getMobIni0().trim().isEmpty()) {
                            setup.setMobIni0(setup0.getMobIni0());
                        }
                    }
                } catch (Exception e0) {
                    Log.w(TAG, "getAppConfig(0) MOBINI0 branje ni uspelo (nadaljujem z aktivnim setupom): " + e0.getMessage());
                }
            }

            Globals.getInstance().loadFromMobileSetup(setup, finalMobId);
            Globals.getInstance().setServerUrl(serverUrl);
            Globals.getInstance().setToken(token);

            Log.d(TAG, "MOBILE_SETUP PARSED SUCCESS: mobileId=" + setup.getMobileId() +
                    ", tipkePosId=" + setup.getTipkePosId() +
                    ", hisObrat=" + setup.getHisObrat() +
                    ", printerRacuni='" + Globals.getInstance().getPrinterRacuni() + "'" +
                    ", obracunDovoljen=" + Globals.getInstance().isObracunDovoljen() +
                    ", obracunAndroid=" + Globals.getInstance().isObracunAndroid());

            String opis = "Klic getAppConfig (PRINTER_RACUNI='" + Globals.getInstance().getPrinterRacuni() + "', TIPKE_POS_ID=" + setup.getTipkePosId() + ", HIS_OBRAT=" + setup.getHisObrat() + ") -> uspeh.";
            int obratId = (setup.getTocilnicaId() != null && setup.getTocilnicaId() > 0) ? setup.getTocilnicaId() : setup.getHisObrat();
            vpisKronologijeDebugL2Async(serverUrl, token, String.valueOf(finalMobId), opis, 0, obratId);
            return setup;
        } catch (Exception e) {
            String msg = formatServerException(e);
            String errorMsg = "getAppConfig napaka: " + msg;
            Log.e(TAG, errorMsg, e);
            notifyError(methodName, errorMsg, e);

            throw e;
        }
    }

    /**
     * Preveri, ali se nov URL strežnika odziva in ali na njem veljata obstoječa MOBILE_ID in TOKEN.
     * Ne spreminja Globals ali shranjenih nastavitev — kliče se pred shranjevanjem novega URL-ja.
     */
    public static MobileSetupTp verifyServerUrl(String candidateUrl, String token, int mobileId) throws Exception {
        if (candidateUrl == null || candidateUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Vnesite URL strežnika.");
        }
        String cleanUrl = formatEndpoint(candidateUrl);
        if (cleanUrl.isEmpty() || (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://"))) {
            throw new IllegalArgumentException("Neveljaven format URL-ja.");
        }
        try {
            java.net.URI uri = java.net.URI.create(cleanUrl);
            if (uri.getHost() == null || uri.getHost().trim().isEmpty()) {
                throw new IllegalArgumentException("Neveljaven naslov strežnika (manjka gostitelj).");
            }
        } catch (IllegalArgumentException iae) {
            throw new IllegalArgumentException("Neveljaven URL naslov: " + iae.getMessage(), iae);
        }

        int finalMobId = mobileId > 0 ? mobileId : 1;
        MobileSetupTp setup = fetchMobileSetupRaw(cleanUrl, token, finalMobId, false, 10000, true);
        if (setup == null) {
            throw new Exception("Strežnik ni vrnil nastavitev naprave (MobileSetup).");
        }

        if (setup.getMobIni0() == null || setup.getMobIni0().trim().isEmpty()) {
            try {
                MobileSetupTp setup0 = fetchMobileSetupRaw(cleanUrl, token, 0, false, 10000, false);
                if (setup0 != null) {
                    if (setup0.getMobIni() != null && !setup0.getMobIni().trim().isEmpty()) {
                        setup.setMobIni0(setup0.getMobIni());
                    } else if (setup0.getMobIni0() != null && !setup0.getMobIni0().trim().isEmpty()) {
                        setup.setMobIni0(setup0.getMobIni0());
                    }
                }
            } catch (Exception e0) {
                Log.w(TAG, "verifyServerUrl MOBINI0 opozorilo: " + e0.getMessage());
            }
        }
        return setup;
    }

    private static MobileSetupTp fetchMobileSetupRaw(String serverUrl, String token, int rawMobileId, boolean notifyOnFault) throws Exception {
        return fetchMobileSetupRaw(serverUrl, token, rawMobileId, notifyOnFault, TIMEOUT_MS, false);
    }

    private static MobileSetupTp fetchMobileSetupRaw(String serverUrl, String token, int rawMobileId,
                                                     boolean notifyOnFault, int timeoutMs,
                                                     boolean requireMobileSetupNode) throws Exception {
        String methodName = "getAppConfig";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("mobileId", rawMobileId);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, timeoutMs);
        transport.debug = true;

        MobileSetupTp setup = new MobileSetupTp();

        if (notifyOnFault) {
            callSoapTransport(transport, soapAction, envelope, methodName, "mobileId=" + rawMobileId);
        } else {
            transport.call(soapAction, envelope);
        }
        if (transport.requestDump != null) Log.d(TAG, methodName + "(" + rawMobileId + ") Request XML: " + transport.requestDump);
        if (transport.responseDump != null) Log.d(TAG, methodName + "(" + rawMobileId + ") Response XML: " + transport.responseDump);

        if (envelope.bodyIn instanceof SoapFault) {
            SoapFault fault = (SoapFault) envelope.bodyIn;
            String faultMsg = "SoapFault: " + fault.faultstring;
            Exception faultEx = new Exception(faultMsg);
            if (notifyOnFault) {
                notifyError(methodName, faultMsg, faultEx);
            }
            throw faultEx;
        }

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("getAppConfigResult")) {
                Object resObj = response.getProperty("getAppConfigResult");
                if (resObj instanceof SoapObject) {
                    response = (SoapObject) resObj;
                }
            }

            checkResponseFault(envelope, methodName);

            SoapObject msSoap = null;

            // 1. Preveri nesenzitivno po vseh pod-lastnostih
            for (int i = 0; i < response.getPropertyCount(); i++) {
                PropertyInfo info = new PropertyInfo();
                response.getPropertyInfo(i, info);
                if (info.name != null && (info.name.equalsIgnoreCase("MobileSetup") ||
                        info.name.equalsIgnoreCase("MobileSetupTp") ||
                        info.name.equalsIgnoreCase("MOBILESETUP") ||
                        info.name.equalsIgnoreCase("mobilesetup"))) {
                    Object obj = response.getProperty(i);
                    if (obj instanceof SoapObject) {
                        msSoap = (SoapObject) obj;
                        break;
                    }
                }
            }

            // 2. Če pod-lastnost ni bila najdena
            if (msSoap == null) {
                if (requireMobileSetupNode) {
                    throw new Exception("Strežnik ni vrnil veljavnega objekta MobileSetup.");
                }
                msSoap = response;
            }

            setup = parseMobileSetupTp(msSoap);
        } else if (requireMobileSetupNode) {
            throw new Exception("Strežnik ni vrnil veljavnega SOAP odgovora.");
        }
        return setup;
    }

    private static MobileSetupTp parseMobileSetupTp(SoapObject soap) {
        if (soap == null) return new MobileSetupTp();
        MobileSetupTp setup = new MobileSetupTp();

        String mobileIdStr = getPropertyStringSafe(soap, "MOBILE_ID");
        if (mobileIdStr != null) {
            try { setup.setMobileId(Integer.parseInt(mobileIdStr)); } catch (Exception ignored) {}
        }

        String tipkePosIdStr = getPropertyStringSafe(soap, "TIPKE_POS_ID");
        if (tipkePosIdStr != null) {
            try { setup.setTipkePosId(Integer.parseInt(tipkePosIdStr)); } catch (Exception ignored) {}
        }

        String hisObratStr = getPropertyStringSafe(soap, "HIS_OBRAT");
        if (hisObratStr != null) {
            try { setup.setHisObrat(Integer.parseInt(hisObratStr)); } catch (Exception ignored) {}
        }

        String hisDestStr = getPropertyStringSafe(soap, "HIS_DESTINACIJA");
        if (hisDestStr != null) {
            try { setup.setHisDestinacija(Integer.parseInt(hisDestStr)); } catch (Exception ignored) {}
        }

        String fPosIdStr = getPropertyStringSafe(soap, "F_POS_ID");
        if (fPosIdStr != null) {
            try { setup.setfPosId(Integer.parseInt(fPosIdStr)); } catch (Exception ignored) {}
        }

        String fPosProstorStr = getPropertyStringSafe(soap, "F_POSLOVNI_PROSTOR_ID");
        if (fPosProstorStr != null) {
            try { setup.setfPoslovniProstorId(Integer.parseInt(fPosProstorStr)); } catch (Exception ignored) {}
        }

        String kuhinjaStr = getPropertyStringSafe(soap, "KUHINJA_ID");
        if (kuhinjaStr != null) {
            try { setup.setKuhinjaId(Integer.parseInt(kuhinjaStr)); } catch (Exception ignored) {}
        }

        String tocilnicaStr = getPropertyStringSafe(soap, "TOCILNICA_ID");
        if (tocilnicaStr != null) {
            try { setup.setTocilnicaId(Integer.parseInt(tocilnicaStr)); } catch (Exception ignored) {}
        }

        String fiskStr = getPropertyStringSafe(soap, "FISKALIZACIJA");
        if (fiskStr != null) {
            try { setup.setFiskalizacija(Integer.parseInt(fiskStr)); } catch (Exception ignored) {}
        }

        setup.setFirma(getPropertyStringSafe(soap, "FIRMA"));
        setup.setNaziv(getPropertyStringSafe(soap, "NAZIV"));
        setup.setNazivPodjetja(getPropertyStringSafe(soap, "NAZIVPODJETJA"));
        setup.setNaslovPodjetja(getPropertyStringSafe(soap, "NASLOVPODJETJA"));
        setup.setNazivProdajnegaMesta(getPropertyStringSafe(soap, "NAZIVPRODAJNEGAMESTA"));
        setup.setNaslovProdajnega(getPropertyStringSafe(soap, "NASLOVPRODAJNEGA"));
        setup.setObratProdajnegaMesta(getPropertyStringSafe(soap, "OBRATPRODAJNEGAMESTA"));

        String printer = getPropertyStringSafe(soap, "PRINTER_RACUNI");
        if (printer == null || printer.trim().isEmpty()) printer = getPropertyStringSafe(soap, "PRINTER_RACUN");
        if (printer == null || printer.trim().isEmpty()) printer = getPropertyStringSafe(soap, "PRINTERRACUNI");
        if (printer == null || printer.trim().isEmpty()) printer = getPropertyStringSafe(soap, "PRINTERRACUN");
        if (printer == null || printer.trim().isEmpty()) printer = getPropertyStringSafe(soap, "printer_racuni");
        if (printer == null || printer.trim().isEmpty()) printer = getPropertyStringSafe(soap, "printer_racun");
        setup.setPrinterRacuni(printer);

        setup.setDavcnaZaFurs(getPropertyStringSafe(soap, "DAVCNA_ZAFURS"));
        setup.setDdvPodjetja(getPropertyStringSafe(soap, "DDVPODJETJA"));
        setup.setNfcPrijava(getPropertyStringSafe(soap, "NFCPRIJAVA"));
        setup.setVnosPogrinjkov(getPropertyStringSafe(soap, "VNOSPOGRINJKOV"));
        setup.setHtColor(getPropertyStringSafe(soap, "HTCOLOR"));
        setup.setHtStyleName(getPropertyStringSafe(soap, "HTSTYLENAME"));
        setup.setPopustIzpis(getPropertyStringSafe(soap, "POPUSTIZPIS"));
        setup.setPopustLojalnost(getPropertyStringSafe(soap, "POPUSTLOJALNOST"));
        setup.setPopust99(getPropertyStringSafe(soap, "POPUST99"));
        setup.setkKarticeVPlacilih(getPropertyStringSafe(soap, "KKARTICEVPLACILIH"));
        setup.setNazivStregelVasJe(getPropertyStringSafe(soap, "NAZIVSTREGELVASJE"));
        setup.setNazivZahvala1(getPropertyStringSafe(soap, "NAZIVZAHVALA1"));
        setup.setNazivZahvala2(getPropertyStringSafe(soap, "NAZIVZAHVALA2"));
        setup.setNazivZahvala3(getPropertyStringSafe(soap, "NAZIVZAHVALA3"));
        setup.setNazivZahvala4(getPropertyStringSafe(soap, "NAZIVZAHVALA4"));
        setup.setMobIni0(getPropertyStringSafe(soap, "MOBINI0"));
        setup.setMobIni(getPropertyStringSafe(soap, "MOBINI"));
        setup.setMobIni2(getPropertyStringSafe(soap, "MOBINI2"));

        setup.setSteviloZnakov(getPropertyStringSafe(soap, "STEVILOZNAKOV"));
        setup.setEscAlignCenter(getPropertyStringSafe(soap, "ESCALIGNCENTER"));
        setup.setEscAlignLeft(getPropertyStringSafe(soap, "ESCALIGNLEFT"));
        setup.setEscAlignRight(getPropertyStringSafe(soap, "ESCALIGNRIGHT"));
        setup.setEscBoldOff(getPropertyStringSafe(soap, "ESCBOLDOFF"));
        setup.setEscBoldOn(getPropertyStringSafe(soap, "ESCBOLDON"));
        setup.setEscCpi16(getPropertyStringSafe(soap, "ESCCPI16"));
        setup.setEscCpi20(getPropertyStringSafe(soap, "ESCCPI20"));
        setup.setEscCut(getPropertyStringSafe(soap, "escCut"));
        if (setup.getEscCut() == null) setup.setEscCut(getPropertyStringSafe(soap, "ESCCUT"));
        setup.setEscEol(getPropertyStringSafe(soap, "ESCEOL"));
        setup.setEscInitPrint(getPropertyStringSafe(soap, "ESCINITPRINT"));
        setup.setEscInverseOff(getPropertyStringSafe(soap, "ESCINVERSEOFF"));
        setup.setEscInverseOn(getPropertyStringSafe(soap, "ESCINVERSEON"));
        setup.setEscNewLine(getPropertyStringSafe(soap, "ESCNEWLINE"));
        setup.setEscReset(getPropertyStringSafe(soap, "ESCRESET"));
        setup.setEscUnderlineOff(getPropertyStringSafe(soap, "ESCUNDERLINEOFF"));
        setup.setEscUnderlineOn(getPropertyStringSafe(soap, "ESCUNDERLINEON"));
        setup.setEscWidth2xOff(getPropertyStringSafe(soap, "ESCWIDTH2XOFF"));
        setup.setEscWidth2xOn(getPropertyStringSafe(soap, "ESCWIDTH2XON"));

        if (soap.hasProperty("MOBILE_SETUP_PLACILA")) {
            Object placilaObj = soap.getProperty("MOBILE_SETUP_PLACILA");
            if (placilaObj instanceof SoapObject) {
                SoapObject placilaSoap = (SoapObject) placilaObj;
                int pCount = placilaSoap.getPropertyCount();
                for (int i = 0; i < pCount; i++) {
                    try {
                        String val = placilaSoap.getPropertyAsString(i);
                        if (val != null && !val.trim().isEmpty()) {
                            setup.getMobileSetupPlacila().add(Integer.parseInt(val.trim()));
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        // OSEBE
        Object osebeObj = getPropertyObjSafe(soap, "OSEBE");
        if (osebeObj instanceof SoapObject) {
            SoapObject osebeSoap = (SoapObject) osebeObj;
            int count = osebeSoap.getPropertyCount();
            for (int i = 0; i < count; i++) {
                Object itemObj = osebeSoap.getProperty(i);
                if (itemObj instanceof SoapObject) {
                    OsebaTp o = parseOsebaTp((SoapObject) itemObj);
                    if (o != null) {
                        setup.getOsebe().add(o);
                    }
                }
            }
        }

        // PRIORITETE_PROJEKTOV
        Object priorObj = getPropertyObjSafe(soap, "PRIORITETE_PROJEKTOV");
        if (priorObj instanceof SoapObject) {
            SoapObject priorSoap = (SoapObject) priorObj;
            int count = priorSoap.getPropertyCount();
            for (int i = 0; i < count; i++) {
                Object itemObj = priorSoap.getProperty(i);
                if (itemObj instanceof SoapObject) {
                    PrioritetaProjektaTp p = parsePrioritetaProjektaTp((SoapObject) itemObj);
                    if (p != null) {
                        setup.getPrioriteteProjektov().add(p);
                    }
                }
            }
        }

        // TARIFE
        Object tarifeObj = getPropertyObjSafe(soap, "TARIFE");
        if (tarifeObj instanceof SoapObject) {
            SoapObject tarifeSoap = (SoapObject) tarifeObj;
            int count = tarifeSoap.getPropertyCount();
            for (int i = 0; i < count; i++) {
                Object itemObj = tarifeSoap.getProperty(i);
                if (itemObj instanceof SoapObject) {
                    TarifaTp t = parseTarifaTp((SoapObject) itemObj);
                    if (t != null) {
                        setup.getTarife().add(t);
                    }
                }
            }
        }

        // MOBILE_SETUP_MIZE
        Object mizeObj = getPropertyObjSafe(soap, "MOBILE_SETUP_MIZE");
        if (mizeObj instanceof SoapObject) {
            SoapObject mizeSoap = (SoapObject) mizeObj;
            int count = mizeSoap.getPropertyCount();
            for (int i = 0; i < count; i++) {
                Object itemObj = mizeSoap.getProperty(i);
                if (itemObj instanceof SoapObject) {
                    MizaTp m = parseMizaTp((SoapObject) itemObj);
                    if (m != null) {
                        setup.getMobileSetupMize().add(m);
                    }
                }
            }
            setup.posodobiRajone();
        }

        return setup;
    }

    public static List<CenikListAdapter.CenikItem> getCenik(String serverUrl, String token, int stroskovnoId) throws Exception {
        String methodName = "getCenik";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("stroskovnoId", stroskovnoId);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<CenikListAdapter.CenikItem> list = new ArrayList<>();

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "strm=" + stroskovnoId);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            checkResponseFault(envelope, methodName);

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getCenikResult")) {
                    Object resObj = response.getProperty("getCenikResult");
                    if (resObj instanceof SoapObject) {
                        response = (SoapObject) resObj;
                    }
                }

                if (response.hasProperty("CENIKGL")) {
                    Object cglObj = response.getProperty("CENIKGL");
                    if (cglObj instanceof SoapObject) {
                        SoapObject cglSoap = (SoapObject) cglObj;
                        int headerCenikId = 0;
                        String headerCenikIdStr = getPropertyStringSafe(cglSoap, "CENIK_ID");
                        if (headerCenikIdStr == null || headerCenikIdStr.trim().isEmpty()) {
                            headerCenikIdStr = getPropertyStringSafe(cglSoap, "ID");
                        }
                        if (headerCenikIdStr == null || headerCenikIdStr.trim().isEmpty()) {
                            headerCenikIdStr = getPropertyStringSafe(response, "CENIK_ID");
                        }
                        if (headerCenikIdStr != null && !headerCenikIdStr.trim().isEmpty()) {
                            try { headerCenikId = Integer.parseInt(headerCenikIdStr.trim()); } catch (Exception ignored) {}
                        }

                        if (cglSoap.hasProperty("CENIKVR")) {
                            Object cvrObj = cglSoap.getProperty("CENIKVR");
                            if (cvrObj instanceof SoapObject) {
                                SoapObject cvrSoap = (SoapObject) cvrObj;
                                int count = cvrSoap.getPropertyCount();
                                for (int i = 0; i < count; i++) {
                                    Object itemObj = cvrSoap.getProperty(i);
                                    if (itemObj instanceof SoapObject) {
                                        SoapObject itemSoap = (SoapObject) itemObj;
                                        CenikListAdapter.CenikItem item = parseCenikVrItem(itemSoap);
                                        if (item != null) {
                                            if (item.cenikId <= 0 && headerCenikId > 0) {
                                                item.cenikId = headerCenikId;
                                            }
                                            list.add(item);
                                        }
                                    }
                                }
                            }
                        }
                        if (cglSoap.hasProperty("CENIKVRVR")) {
                            Object cvrvrObj = cglSoap.getProperty("CENIKVRVR");
                            if (cvrvrObj instanceof SoapObject) {
                                SoapObject cvrvrSoap = (SoapObject) cvrvrObj;
                                int vrvrCount = cvrvrSoap.getPropertyCount();
                                List<CenikVrVrTp> vrvrList = new ArrayList<>();
                                for (int j = 0; j < vrvrCount; j++) {
                                    Object vrvrObj = cvrvrSoap.getProperty(j);
                                    if (vrvrObj instanceof SoapObject) {
                                        CenikVrVrTp vrvrItem = parseCenikVrVrItem((SoapObject) vrvrObj);
                                        if (vrvrItem != null) {
                                            vrvrList.add(vrvrItem);
                                        }
                                    }
                                }
                                Globals.getInstance().setCachedCenikVrVr(vrvrList);
                                Log.d(TAG, "Naloženih CENIKVRVR sestavin paketov: " + vrvrList.size());
                            }
                        }
                        if (cglSoap.hasProperty("CENIKVRCENE")) {
                            Object cvrcObj = cglSoap.getProperty("CENIKVRCENE");
                            if (cvrcObj instanceof SoapObject) {
                                SoapObject cvrcSoap = (SoapObject) cvrcObj;
                                int vrcCount = cvrcSoap.getPropertyCount();
                                java.util.Map<String, BigDecimal> dnCeneMap = new java.util.HashMap<>();
                                for (int k = 0; k < vrcCount; k++) {
                                    Object itemObj = cvrcSoap.getProperty(k);
                                    if (itemObj instanceof SoapObject) {
                                        SoapObject cSoap = (SoapObject) itemObj;
                                        String dnStr = getPropertyStringSafe(cSoap, "DN_ID");
                                        String n4Str = getPropertyStringSafe(cSoap, "NIVO4_ID");
                                        String cStr = getPropertyStringSafe(cSoap, "CENA");
                                        if (cStr == null || cStr.trim().isEmpty()) {
                                            cStr = getPropertyStringSafe(cSoap, "CENA1");
                                        }
                                        if (dnStr != null && n4Str != null && cStr != null) {
                                            try {
                                                BigDecimal dnCena = new BigDecimal(cStr.replace(",", ".").trim());
                                                dnCeneMap.put(dnStr.trim() + "_" + n4Str.trim(), dnCena);
                                            } catch (Exception ignored) {}
                                        }
                                    }
                                }
                                Globals.getInstance().setCachedCenikVrCene(dnCeneMap);
                                Log.d(TAG, "Naloženih CENIKVRCENE cen za delovne naloge: " + dnCeneMap.size());
                            }
                        }
                    }
                }
            }

            String opis = "Klic getCenik (stroskovnoId=" + stroskovnoId + ") -> USPEH. Naloženih artiklov: " + list.size();
            vpisKronologijeDebugL2Async(serverUrl, token, "", opis, 0, 0);

        } catch (Exception e) {
            String msg = formatServerException(e);
            String errorMsg = "getCenik napaka: " + msg;
            Log.e(TAG, errorMsg, e);
            notifyError(methodName, errorMsg, e);
            throw e;
        }

        return list;
    }

    private static CenikListAdapter.CenikItem parseCenikVrItem(SoapObject soap) {
        if (soap == null) return null;

        String nivo4IdStr = getPropertyStringSafe(soap, "NIVO4_ID");
        int nivo4Id = 0;
        if (nivo4IdStr != null) {
            try { nivo4Id = Integer.parseInt(nivo4IdStr); } catch (Exception ignored) {}
        }

        String naziv = getPropertyStringSafe(soap, "NAZIV");
        if (naziv == null || naziv.isEmpty()) {
            naziv = getPropertyStringSafe(soap, "NAZIV_ZA_RAC");
        }

        String cena1Str = getPropertyStringSafe(soap, "CENA1");
        BigDecimal cena = BigDecimal.ZERO;
        if (cena1Str != null) {
            try {
                cena1Str = cena1Str.replace(",", ".").trim();
                cena = new BigDecimal(cena1Str);
            } catch (Exception ignored) {}
        }

        String cena2Str = getPropertyStringSafe(soap, "CENA2");
        BigDecimal cena2 = BigDecimal.ZERO;
        if (cena2Str != null) {
            try {
                cena2Str = cena2Str.replace(",", ".").trim();
                cena2 = new BigDecimal(cena2Str);
            } catch (Exception ignored) {}
        }

        // Ne prepisujemo CENA1 s CENA2 (skladno z Delphi MODELCENA2 = 1 vs 2)
        String nacinProdajeStr = getPropertyStringSafe(soap, "NACIN_PRODAJE");
        int nacinProdaje = 0;
        if (nacinProdajeStr != null) {
            try { nacinProdaje = Integer.parseInt(nacinProdajeStr); } catch (Exception ignored) {}
        }

        String polnjenjeStr = getPropertyStringSafe(soap, "POLNJENJE");
        double polnjenje = 1.0;
        if (polnjenjeStr != null) {
            try {
                polnjenjeStr = polnjenjeStr.replace(",", ".").trim();
                polnjenje = Double.parseDouble(polnjenjeStr);
            } catch (Exception ignored) {}
        }

        String pluStr = getPropertyStringSafe(soap, "PLU_CODE");

        String paketStr = getPropertyStringSafe(soap, "PAKET");
        int paket = 0;
        if (paketStr != null) {
            try { paket = Integer.parseInt(paketStr); } catch (Exception ignored) {}
        }

        BigDecimal cena1 = cena;
        Globals g = Globals.getInstance();
        if (g.isCena2Aktivna() && cena2 != null && cena2.compareTo(BigDecimal.ZERO) != 0) {
            cena = cena2;
        }

        CenikListAdapter.CenikItem item = new CenikListAdapter.CenikItem(nivo4Id, naziv, pluStr, cena, nacinProdaje, polnjenje);
        item.cena1 = cena1;
        item.cena2 = cena2;
        item.updateCenaForCurrentState();
        item.paket = paket;

        String tarifaIdStr = getPropertyStringSafe(soap, "TARIFA_ID");
        if (tarifaIdStr != null) {
            try { item.tarifaId = Integer.parseInt(tarifaIdStr); } catch (Exception ignored) {}
        }

        String nivo1IdStr = getPropertyStringSafe(soap, "NIVO1_ID");
        if (nivo1IdStr != null) {
            try { item.nivo1Id = Integer.parseInt(nivo1IdStr); } catch (Exception ignored) {}
        }

        String izvorStrmStr = getPropertyStringSafe(soap, "IZVOR_STRM_ID");
        if (izvorStrmStr != null) {
            try { item.izvorStrmId = Integer.parseInt(izvorStrmStr); } catch (Exception ignored) {}
        }

        String davekStr = getPropertyStringSafe(soap, "DAVEK_PROC");
        if (davekStr != null) {
            try { item.davekProc = Double.parseDouble(davekStr); } catch (Exception ignored) {}
        }

        String emStr = getPropertyStringSafe(soap, "ENOTA_MERE_ID");
        if (emStr == null || emStr.trim().isEmpty()) {
            emStr = getPropertyStringSafe(soap, "EM");
        }
        if (emStr != null) {
            try { item.em = Integer.parseInt(emStr.trim()); } catch (Exception ignored) {}
        }

        String izpisNarStr = getPropertyStringSafe(soap, "IZPIS_NAROCILA");
        if (izpisNarStr != null) {
            try { item.izpisNarocila = Integer.parseInt(izpisNarStr.trim()); } catch (Exception ignored) {}
        }

        String stdStr = getPropertyStringSafe(soap, "STANDARD");
        if (stdStr != null) {
            item.standard = stdStr.trim();
            item.niMoznaIzbira = "SKRIJ".equalsIgnoreCase(item.standard);
        }

        String cenikIdStr = getPropertyStringSafe(soap, "CENIK_ID");
        if (cenikIdStr != null) {
            try { item.cenikId = Integer.parseInt(cenikIdStr.trim()); } catch (Exception ignored) {}
        }

        return item;
    }

    private static CenikVrVrTp parseCenikVrVrItem(SoapObject soap) {
        if (soap == null) return null;
        CenikVrVrTp item = new CenikVrVrTp();

        String cvrNivo4Str = getPropertyStringSafe(soap, "CENIKVRNIVO4_ID");
        if (cvrNivo4Str != null) {
            try { item.setCenikvrnivo4Id(Integer.parseInt(cvrNivo4Str)); } catch (Exception ignored) {}
        }

        String nivo4Str = getPropertyStringSafe(soap, "NIVO4_ID");
        if (nivo4Str != null) {
            try { item.setNivo4Id(Integer.parseInt(nivo4Str)); } catch (Exception ignored) {}
        }

        String kolStr = getPropertyStringSafe(soap, "KOLICINA");
        if (kolStr != null) {
            try { item.setKolicina(Double.parseDouble(kolStr.replace(",", ".").trim())); } catch (Exception ignored) {}
        }

        String c1Str = getPropertyStringSafe(soap, "CENA1");
        if (c1Str != null) {
            try { item.setCena1(new BigDecimal(c1Str.replace(",", ".").trim())); } catch (Exception ignored) {}
        }

        String c2Str = getPropertyStringSafe(soap, "CENA2");
        if (c2Str != null) {
            try { item.setCena2(new BigDecimal(c2Str.replace(",", ".").trim())); } catch (Exception ignored) {}
        }

        String strmStr = getPropertyStringSafe(soap, "IZVOR_STRM_ID");
        if (strmStr != null) {
            try { item.setIzvorStrmId(Integer.parseInt(strmStr)); } catch (Exception ignored) {}
        }

        String prihStr = getPropertyStringSafe(soap, "IZVOR_PRIHODEK_ID");
        if (prihStr != null) {
            try { item.setIzvorPrihodekId(Integer.parseInt(prihStr)); } catch (Exception ignored) {}
        }

        String nivo1Str = getPropertyStringSafe(soap, "NIVO1_ID");
        if (nivo1Str != null) {
            try { item.setNivo1Id(Integer.parseInt(nivo1Str)); } catch (Exception ignored) {}
        }

        String popDaneStr = getPropertyStringSafe(soap, "POPUST_DANE");
        if (popDaneStr != null) {
            try { item.setPopustDane(Integer.parseInt(popDaneStr)); } catch (Exception ignored) {}
        }

        String cenikIdStr = getPropertyStringSafe(soap, "CENIK_ID");
        if (cenikIdStr != null) {
            try { item.setCenikId(Integer.parseInt(cenikIdStr)); } catch (Exception ignored) {}
        }

        String tarifaIdStr = getPropertyStringSafe(soap, "TARIFA_ID");
        if (tarifaIdStr != null) {
            try { item.setTarifaId(Integer.parseInt(tarifaIdStr)); } catch (Exception ignored) {}
        }

        return item;
    }

    public static List<DodatekTp> getDodatki(String serverUrl, String token) throws Exception {
        String methodName = "getDodatki";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<DodatekTp> result = new ArrayList<>();

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, null);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);
            checkResponseFault(envelope, methodName);

            SoapObject response = null;
            if (envelope.bodyIn instanceof SoapObject) {
                response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getDodatkiResult")) {
                    Object resObj = response.getProperty("getDodatkiResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }
            }

            if (response != null && response.hasProperty("Dodatki")) {
                Object dodatkiProp = response.getProperty("Dodatki");
                if (dodatkiProp instanceof SoapObject) {
                    SoapObject dodatkiSoap = (SoapObject) dodatkiProp;
                    int count = dodatkiSoap.getPropertyCount();
                    for (int i = 0; i < count; i++) {
                        Object itemObj = dodatkiSoap.getProperty(i);
                        if (itemObj instanceof SoapObject) {
                            SoapObject dSoap = (SoapObject) itemObj;
                            int dId = 0;
                            String idStr = getPropertyStringSafe(dSoap, "DODATEK_ID");
                            if (idStr != null) {
                                try { dId = Integer.parseInt(idStr); } catch (Exception ignored) {}
                            }
                            String dText = getPropertyStringSafe(dSoap, "DODATEK_TEXT");
                            if (dText != null && !dText.trim().isEmpty()) {
                                result.add(new DodatekTp(dId, dText.trim()));
                            }
                        }
                    }
                }
            }

            Globals.getInstance().setCachedDodatki(result);
            String opis = "Klic getDodatki -> USPEH. Naloženih dodatkov/opomb: " + result.size();
            vpisKronologijeDebugL2Async(serverUrl, token, "", opis, 0, 0);

        } catch (Exception e) {
            String msg = formatServerException(e);
            Log.e(TAG, "getDodatki napaka: " + msg, e);
            notifyError(methodName, "getDodatki napaka: " + msg, e);
            throw e;
        }

        return result;
    }

    public static List<NacPlacTp> getNacPlac2(String serverUrl, String token, int mobileId) throws Exception {
        String methodName = "getNacPlac2";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("mobileId", mobileId > 0 ? mobileId : 1);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<NacPlacTp> result = new ArrayList<>();

        try {
            transport.call(soapAction, envelope);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);
            checkResponseFault(envelope, methodName);

            SoapObject response = null;
            if (envelope.bodyIn instanceof SoapObject) {
                response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getNacPlac2Result")) {
                    Object resObj = response.getProperty("getNacPlac2Result");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }
            }

            if (response != null && response.hasProperty("NACPLAC")) {
                Object nacPlacProp = response.getProperty("NACPLAC");
                if (nacPlacProp instanceof SoapObject) {
                    SoapObject nacPlacSoap = (SoapObject) nacPlacProp;
                    int count = nacPlacSoap.getPropertyCount();
                    for (int i = 0; i < count; i++) {
                        Object itemObj = nacPlacSoap.getProperty(i);
                        if (itemObj instanceof SoapObject) {
                            NacPlacTp np = parseNacPlacTp((SoapObject) itemObj);
                            if (np != null) result.add(np);
                        }
                    }
                }
            }

            String opis = "Klic getNacPlac2 (mobileId=" + mobileId + ") -> USPEH. Naloženih plačil: " + result.size();
            vpisKronologijeDebugL2Async(serverUrl, token, String.valueOf(mobileId), opis, 0, 0);

        } catch (Exception e) {
            if (isConnectivityFailure(e)) {
                logAndNotifyTransportException(methodName, "mobileId=" + (mobileId > 0 ? mobileId : 1), e);
                throw e;
            }
            Log.w(TAG, "getNacPlac2 ni uspel, poskus z getNacPlac fallback: " + e.getMessage());
            try {
                result = getNacPlac(serverUrl, token);
            } catch (Exception fallbackEx) {
                String msg = formatServerException(fallbackEx);
                Log.e(TAG, "getNacPlac2 napaka: " + msg, fallbackEx);
                notifyError(methodName, "getNacPlac2 napaka: " + msg, fallbackEx);
                throw fallbackEx;
            }
        }

        return result;
    }

    public static List<NacPlacTp> getNacPlac(String serverUrl, String token) throws Exception {
        String methodName = "getNacPlac";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<NacPlacTp> result = new ArrayList<>();
        callSoapTransport(transport, soapAction, envelope, methodName, null);
        checkResponseFault(envelope, methodName);

        SoapObject response = null;
        if (envelope.bodyIn instanceof SoapObject) {
            response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("getNacPlacResult")) {
                Object resObj = response.getProperty("getNacPlacResult");
                if (resObj instanceof SoapObject) response = (SoapObject) resObj;
            }
        }

        if (response != null && response.hasProperty("NACPLAC")) {
            Object nacPlacProp = response.getProperty("NACPLAC");
            if (nacPlacProp instanceof SoapObject) {
                SoapObject nacPlacSoap = (SoapObject) nacPlacProp;
                int count = nacPlacSoap.getPropertyCount();
                for (int i = 0; i < count; i++) {
                    Object itemObj = nacPlacSoap.getProperty(i);
                    if (itemObj instanceof SoapObject) {
                        NacPlacTp np = parseNacPlacTp((SoapObject) itemObj);
                        if (np != null) result.add(np);
                    }
                }
            }
        }
        return result;
    }

    private static NacPlacTp parseNacPlacTp(SoapObject soap) {
        if (soap == null) return null;
        NacPlacTp np = new NacPlacTp();

        String plIdStr = getPropertyStringSafe(soap, "PLACILO_ID");
        if (plIdStr != null) {
            try { np.setPlaciloId(Integer.parseInt(plIdStr)); } catch (Exception ignored) {}
        }

        String nazivStr = getPropertyStringSafe(soap, "NAZIV");
        if (nazivStr != null) np.setNaziv(nazivStr);

        String metodaStr = getPropertyStringSafe(soap, "METODA");
        if (metodaStr != null) {
            try { np.setMetoda(Integer.parseInt(metodaStr)); } catch (Exception ignored) {}
        }

        String fiskStr = getPropertyStringSafe(soap, "FISKALNO");
        if (fiskStr != null) {
            try { np.setFiskalno(Integer.parseInt(fiskStr)); } catch (Exception ignored) {}
        }

        String inkasoStr = getPropertyStringSafe(soap, "INKASO");
        if (inkasoStr != null) {
            try { np.setInkaso(Integer.parseInt(inkasoStr)); } catch (Exception ignored) {}
        }

        String kupecStr = getPropertyStringSafe(soap, "KUPEC_ID");
        if (kupecStr != null) {
            try { np.setKupecId(Long.parseLong(kupecStr)); } catch (Exception ignored) {}
        }

        String stKopijStr = getPropertyStringSafe(soap, "STKOPIJ");
        if (stKopijStr != null) {
            try { np.setStKopij(Integer.parseInt(stKopijStr)); } catch (Exception ignored) {}
        }

        String storitevStr = getPropertyStringSafe(soap, "STORITEV_ID");
        if (storitevStr != null) {
            try { np.setStoritevId(Integer.parseInt(storitevStr)); } catch (Exception ignored) {}
        }

        String vrstaStr = getPropertyStringSafe(soap, "VRSTA");
        if (vrstaStr != null) {
            try { np.setVrsta(Integer.parseInt(vrstaStr)); } catch (Exception ignored) {}
        }

        String crmStr = getPropertyStringSafe(soap, "CRM");
        if (crmStr != null) {
            try { np.setCrm(Integer.parseInt(crmStr)); } catch (Exception ignored) {}
        }

        String fPlaciloStr = getPropertyStringSafe(soap, "F_PLACILO");
        if (fPlaciloStr != null) np.setfPlacilo(fPlaciloStr);

        return np;
    }

    /**
     * Kliče SOAP metodo getRacuni (ArrayOfRacunTp), ki za razliko od getRacuniSeznam
     * vsebuje tudi PLACANO in RACPLACI — nujno za takojšen pravilen prikaz plačanih miz (zelena barva).
     */
    public static List<RacunSeznamItem> getRacuniForMize(String serverUrl, String token, String mobileId, int status, String odDatum, int osebaId, int strmId) throws Exception {
        String methodName = "getRacuni";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "GetRacuniRqTp");
        if (odDatum != null && !odDatum.isEmpty()) {
            rq.addProperty("OD_DATUM", odDatum);
        }
        if (osebaId > 0) {
            rq.addProperty("OSEBA_ID", osebaId);
        }
        rq.addProperty("STATUS", status);
        if (strmId > 0) {
            rq.addProperty("TOCILNICA_ID", strmId);
        }

        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<RacunSeznamItem> list = new ArrayList<>();
        try {
            transport.call(soapAction, envelope);
            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                throw new Exception("SoapFault: " + fault.faultstring);
            }
            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getRacuniResult")) {
                    Object resObj = response.getProperty("getRacuniResult");
                    if (resObj instanceof SoapObject) {
                        response = (SoapObject) resObj;
                    }
                }
                String faultVal = getPropertyStringSafe(response, "fault");
                if (faultVal != null && !faultVal.isEmpty()) {
                    throw new Exception("SERVER FAULT v " + methodName + ": " + faultVal);
                }
                if (response.hasProperty("Racuni")) {
                    Object racuniProp = response.getProperty("Racuni");
                    if (racuniProp instanceof SoapObject) {
                        SoapObject racuniObj = (SoapObject) racuniProp;
                        int count = racuniObj.getPropertyCount();
                        for (int i = 0; i < count; i++) {
                            Object itemObj = racuniObj.getProperty(i);
                            if (itemObj instanceof SoapObject) {
                                RacunTp r = parseRacunTp((SoapObject) itemObj);
                                if (r != null && r.getRacunId() > 0) {
                                    RacunSeznamItem si = new RacunSeznamItem();
                                    si.setRacunId(r.getRacunId());
                                    si.setMarker(r.getMarker());
                                    si.setStatus(r.getStatus());
                                    si.setKasiral(r.getKasiral());
                                    si.setStornoRacunId(r.getStornoRacunId());
                                    si.setStornoOriginal(r.getStornoOriginal());
                                    si.setZnesek(r.getZnesek());
                                    si.setDatum(r.getDatum());
                                    si.setUra(r.getUra());

                                    BigDecimal placano = r.getPlacano() != null ? r.getPlacano() : BigDecimal.ZERO;
                                    boolean imaAktivnoPlacilo = false;
                                    if (r.getRacPlaci() != null) {
                                        BigDecimal sumPl = BigDecimal.ZERO;
                                        for (PlaciloTp pl : r.getRacPlaci()) {
                                            if (pl != null && !pl.isRowDeleted() && pl.getPlaciloId() > 0 && pl.getPlaciloId() != 99) {
                                                imaAktivnoPlacilo = true;
                                                if (pl.getDelniZnesek() != null && pl.getDelniZnesek().compareTo(BigDecimal.ZERO) != 0) {
                                                    sumPl = sumPl.add(pl.getDelniZnesek());
                                                } else if (pl.getZnesek() != null && pl.getZnesek().compareTo(BigDecimal.ZERO) != 0) {
                                                    sumPl = sumPl.add(pl.getZnesek());
                                                }
                                            }
                                        }
                                        if (sumPl.abs().compareTo(placano.abs()) > 0) {
                                            placano = sumPl;
                                        }
                                    }
                                    si.setPlacano(placano);
                                    si.setPlacanoPresentInSoap(true);
                                    if (imaAktivnoPlacilo || placano.compareTo(BigDecimal.ZERO) != 0) {
                                        si.setIsLocked(true);
                                        Globals.getInstance().setRacunPlacano(r.getRacunId(), placano);
                                    } else {
                                        Globals.getInstance().removeRacunPlacano(r.getRacunId());
                                    }
                                    list.add(si);
                                }
                            }
                        }
                    }
                }
            }
            return list;
        } catch (Exception e) {
            if (isConnectivityFailure(e)) {
                logAndNotifyTransportException(methodName, "STATUS=" + status, e);
                throw e;
            }
            Log.w(TAG, "getRacuni za mize ni uspel, fallback na getRacuniSeznam: " + e.getMessage());
            return getRacuniSeznam(serverUrl, token, mobileId, status, odDatum, osebaId, strmId);
        }
    }

    /**
     * Pametno pridobivanje seznama računov z dvosmerno združljivostjo:
     * - Na posodobljenih SOAP strežnikih (RacunSeznamTp vsebuje PLACANO) kliče lahki getRacuniSeznam.
     * - Na starejših SOAP strežnikih brez polja PLACANO za odprte račune (STATUS=1) samodejno
     *   uporabi sedanji model/algoritem getRacuniForMize (izračun iz RACGLAVA.PLACANO + RACPLACI != 99).
     */
    public static List<RacunSeznamItem> getOpenRacuniSmart(String serverUrl, String token, String mobileId, int status, String odDatum, int osebaId, int strmId) throws Exception {
        Globals g = Globals.getInstance();
        if (status == 1 && g.getSeznamPlacanoMode(serverUrl) == Globals.SeznamPlacanoMode.LEGACY) {
            return getRacuniForMize(serverUrl, token, mobileId, status, odDatum, osebaId, strmId);
        }
        List<RacunSeznamItem> seznam = getRacuniSeznam(serverUrl, token, mobileId, status, odDatum, osebaId, strmId);
        if (status == 1 && seznam != null && !seznam.isEmpty()
                && g.getSeznamPlacanoMode(serverUrl) == Globals.SeznamPlacanoMode.LEGACY) {
            Log.i(TAG, "Zaznan starejši SOAP strežnik brez polja PLACANO v RacunSeznamTp -> preklop na getRacuniForMize.");
            return getRacuniForMize(serverUrl, token, mobileId, status, odDatum, osebaId, strmId);
        }
        return seznam;
    }

    public static List<RacunSeznamItem> getRacuniSeznam(String serverUrl, String token, String mobileId, int status, String odDatum) throws Exception {
        return getRacuniSeznam(serverUrl, token, mobileId, status, odDatum, 0, 0);
    }

    public static List<RacunSeznamItem> getRacuniSeznam(String serverUrl, String token, String mobileId, int status, String odDatum, int osebaId, int strmId) throws Exception {
        String methodName = "getRacuniSeznam";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);

        SoapObject rq = new SoapObject(NAMESPACE, "GetRacuniRqTp");
        if (odDatum != null && !odDatum.isEmpty()) {
            rq.addProperty("OD_DATUM", odDatum);
        }
        if (osebaId > 0) {
            rq.addProperty("OSEBA_ID", osebaId);
        }
        rq.addProperty("STATUS", status);
        if (strmId > 0) {
            rq.addProperty("TOCILNICA_ID", strmId);
        }

        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<RacunSeznamItem> list = new ArrayList<>();

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "STATUS=" + status);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = "SoapFault: " + fault.faultstring;
                Exception faultEx = new Exception(faultMsg);
                notifyError(methodName, faultMsg, faultEx);
                throw faultEx;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;

                if (response.hasProperty("getRacuniSeznamResult")) {
                    Object resObj = response.getProperty("getRacuniSeznamResult");
                    if (resObj instanceof SoapObject) {
                        response = (SoapObject) resObj;
                    }
                }

                String faultVal = getPropertyStringSafe(response, "fault");
                if (faultVal != null && !faultVal.isEmpty()) {
                    String errorMsg = "SERVER FAULT v " + methodName + ": " + faultVal;
                    notifyError(methodName, errorMsg);
                    throw new Exception(errorMsg);
                }

                if (response.hasProperty("Racuni")) {
                    Object racuniProperty = response.getProperty("Racuni");
                    if (racuniProperty instanceof SoapObject) {
                        SoapObject racuniObj = (SoapObject) racuniProperty;
                        int count = racuniObj.getPropertyCount();
                        for (int i = 0; i < count; i++) {
                            Object itemObj = racuniObj.getProperty(i);
                            if (itemObj instanceof SoapObject) {
                                SoapObject itemSoap = (SoapObject) itemObj;
                                RacunSeznamItem item = parseRacunSeznamItem(itemSoap, serverUrl);
                                if (item != null) {
                                    list.add(item);
                                }
                            }
                        }
                    }
                }
            }

            String opis = "Klic getRacuniSeznam (STATUS=" + status + ", OD_DATUM=" + odDatum + ") -> pridobljeno " + list.size() + " računov.";
            vpisKronologijeDebugL2Async(serverUrl, token, mobileId, opis, 0, 0);

        } catch (Exception e) {
            String msg = formatServerException(e);
            String errorMsg = "getRacuniSeznam napaka: " + msg;
            Log.e(TAG, errorMsg, e);
            notifyError(methodName, errorMsg, e);

            throw e;
        }

        return list;
    }

    public static List<StornoRazlogTp> getStornoRazlogi(String serverUrl, String token) throws Exception {
        String methodName = "getStornoRazlogi";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<StornoRazlogTp> list = new ArrayList<>();
        try {
            callSoapTransport(transport, soapAction, envelope, methodName, null);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            checkResponseFault(envelope, methodName);

            SoapObject response = null;
            if (envelope.bodyIn instanceof SoapObject) {
                response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getStornoRazlogiResult")) {
                    Object resObj = response.getProperty("getStornoRazlogiResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }
            }

            if (response != null && response.hasProperty("StornoRazlogi")) {
                Object razlogiProp = response.getProperty("StornoRazlogi");
                if (razlogiProp instanceof SoapObject) {
                    SoapObject razlogiSoap = (SoapObject) razlogiProp;
                    int count = razlogiSoap.getPropertyCount();
                    for (int i = 0; i < count; i++) {
                        Object itemObj = razlogiSoap.getProperty(i);
                        if (itemObj instanceof SoapObject) {
                            SoapObject itemSoap = (SoapObject) itemObj;
                            StornoRazlogTp r = new StornoRazlogTp();
                            String idStr = getPropertyStringSafe(itemSoap, "STORNO_RAZLOG_ID");
                            if (idStr != null) {
                                try { r.setStornoRazlogId(Integer.parseInt(idStr)); } catch (Exception ignored) {}
                            }
                            String nazivStr = getPropertyStringSafe(itemSoap, "NAZIV");
                            if (nazivStr != null) r.setNaziv(nazivStr);
                            list.add(r);
                        }
                    }
                }
            }
            Log.d(TAG, "getStornoRazlogi USPEŠNO: pridobljenih " + list.size() + " razlogov.");
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "getStornoRazlogi napaka: " + msg, e);
            throw e;
        }

        return list;
    }

    public static List<LojalnostnaTp> getLojalnostna(String serverUrl, String token) throws Exception {
        String methodName = "getLojalnostna";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<LojalnostnaTp> list = new ArrayList<>();

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, null);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultStr = fault.faultstring != null ? fault.faultstring : fault.toString();
                notifyError(methodName, "SoapFault: " + faultStr);
                throw new Exception(faultStr);
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getLojalnostnaResult")) {
                    Object resObj = response.getProperty("getLojalnostnaResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }

                if (response.hasProperty("Lojalnostna")) {
                    Object lojProp = response.getProperty("Lojalnostna");
                    if (lojProp instanceof SoapObject) {
                        SoapObject lojSoap = (SoapObject) lojProp;
                        int count = lojSoap.getPropertyCount();
                        for (int i = 0; i < count; i++) {
                            Object itemObj = lojSoap.getProperty(i);
                            if (itemObj instanceof SoapObject) {
                                SoapObject itemSoap = (SoapObject) itemObj;
                                LojalnostnaTp item = new LojalnostnaTp();
                                String razredStr = getPropertyStringSafe(itemSoap, "BONITETNI_RAZRED");
                                if (razredStr != null) {
                                    try { item.setBonitetniRazred(Integer.parseInt(razredStr)); } catch (Exception ignored) {}
                                }
                                String nazivStr = getPropertyStringSafe(itemSoap, "NAZIV");
                                if (nazivStr != null) item.setNaziv(nazivStr);
                                list.add(item);
                            }
                        }
                    }
                }
            }
            Log.d(TAG, "getLojalnostna USPEŠNO: pridobljenih " + list.size() + " razredov.");
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "getLojalnostna napaka: " + msg, e);
            throw e;
        }

        return list;
    }

    public static GetRacunRsTp setLojalnost(String serverUrl, String token, int bonitetniRazred, int racunId, int verzija) throws Exception {
        String methodName = "setLojalnost";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("bonitetniRazred", bonitetniRazred);
        request.addProperty("racunId", racunId);
        request.addProperty("verzija", verzija);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        GetRacunRsTp result = new GetRacunRsTp();

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultStr = fault.faultstring != null ? fault.faultstring : fault.toString();
                notifyError(methodName, "SoapFault: " + faultStr);
                throw new Exception(faultStr);
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("setLojalnostResult")) {
                    Object resObj = response.getProperty("setLojalnostResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }

                String faultVal = getPropertyStringSafe(response, "fault");
                String data1Val = getPropertyStringSafe(response, "data1");
                result.setFault(faultVal);
                result.setData1(data1Val);

                if (faultVal != null && !faultVal.isEmpty()) {
                    throw new Exception(faultVal);
                }

                if (response.hasProperty("RACGLAVA")) {
                    Object rgObj = response.getProperty("RACGLAVA");
                    if (rgObj instanceof SoapObject) {
                        RacunTp returnedRacun = parseRacunTp((SoapObject) rgObj);
                        if (returnedRacun != null) {
                            returnedRacun.setOriginalObject(returnedRacun.deepCopy());
                            if (returnedRacun.getRacPozic() != null) {
                                for (PozicijaTp p : returnedRacun.getRacPozic()) {
                                    if (p != null) p.setOriginalObject(p.deepCopy());
                                }
                            }
                            if (returnedRacun.getRacPlaci() != null) {
                                for (PlaciloTp pl : returnedRacun.getRacPlaci()) {
                                    if (pl != null) pl.setOriginalObject(pl.deepCopy());
                                }
                            }
                            result.setRacGlava(returnedRacun);
                        }
                    }
                }
            }

            String opis = "Klic setLojalnost (RACUN_ID=" + racunId + ", BONITETNI_RAZRED=" + bonitetniRazred + ", VERZIJA=" + verzija + ") -> USPEH. Nova VERZIJA=" + (result.getRacGlava() != null ? result.getRacGlava().getVerzijaZapisa() : "?");
            Log.d(TAG, opis);
            vpisKronologijeAsync(serverUrl, token, "", opis, 0, 0);
        } catch (Exception e) {
            String msg = formatServerException(e);
            Log.e(TAG, "setLojalnost napaka: " + msg, e);
            notifyError(methodName, msg, e);
            throw e;
        }

        return result;
    }

    public static GetRacunRsTp natisniHod(String serverUrl, String token, int racunId, String hod) throws Exception {
        String methodName = "natisniHod";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "NatisniHodRqTp");
        rq.addProperty("RACUN_ID", racunId);
        rq.addProperty("HOD", hod != null ? hod : "");
        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        GetRacunRsTp result = new GetRacunRsTp();

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultStr = fault.faultstring != null ? fault.faultstring : fault.toString();
                notifyError(methodName, "SoapFault: " + faultStr);
                throw new Exception(faultStr);
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("natisniHodResult")) {
                    Object resObj = response.getProperty("natisniHodResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }

                String faultVal = getPropertyStringSafe(response, "fault");
                String data1Val = getPropertyStringSafe(response, "data1");
                result.setFault(faultVal);
                result.setData1(data1Val);

                if (faultVal != null && !faultVal.isEmpty()) {
                    throw new Exception(faultVal);
                }

                if (response.hasProperty("RACGLAVA")) {
                    Object rgObj = response.getProperty("RACGLAVA");
                    if (rgObj instanceof SoapObject) {
                        RacunTp returnedRacun = parseRacunTp((SoapObject) rgObj);
                        if (returnedRacun != null) {
                            returnedRacun.setOriginalObject(returnedRacun.deepCopy());
                            if (returnedRacun.getRacPozic() != null) {
                                for (PozicijaTp p : returnedRacun.getRacPozic()) {
                                    if (p != null) p.setOriginalObject(p.deepCopy());
                                }
                            }
                            if (returnedRacun.getRacPlaci() != null) {
                                for (PlaciloTp pl : returnedRacun.getRacPlaci()) {
                                    if (pl != null) pl.setOriginalObject(pl.deepCopy());
                                }
                            }
                            result.setRacGlava(returnedRacun);
                        }
                    }
                }
            }

            String opis = "Klic natisniHod (RACUN_ID=" + racunId + ", HOD=" + hod + ") -> USPEH";
            Log.d(TAG, opis);
            vpisKronologijeAsync(serverUrl, token, "", opis, 0, 0);
        } catch (Exception e) {
            String msg = formatServerException(e);
            Log.e(TAG, "natisniHod napaka: " + msg, e);
            notifyError(methodName, msg, e);
            throw e;
        }

        return result;
    }

    public static StornoResult setStornoRacuna(String serverUrl, String token, int racunId, int verzijaZapisa, int osebaId, Integer stornoRazlogId, boolean novoNarocilo, Integer novoNarociloUrejamStorno) throws Exception {
        String methodName = "setStornoRacuna";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "SetStornoRacunaRqTp");
        rq.addProperty("RACUN_ID", racunId);
        rq.addProperty("VERZIJA_ZAPISA", verzijaZapisa);
        rq.addProperty("OSEBA_ID", osebaId);
        if (stornoRazlogId != null && stornoRazlogId > 0) {
            rq.addProperty("STORNO_RAZLOG_ID", stornoRazlogId);
        }
        rq.addProperty("NovoNarocilo", novoNarocilo);
        if (novoNarociloUrejamStorno != null) {
            rq.addProperty("NovoNarocilo_UREJAMSTORNO", novoNarociloUrejamStorno);
        }

        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        StornoResult res = new StornoResult();
        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = fault.faultstring != null ? fault.faultstring : fault.toString();
                res.setSuccess(false);
                res.setFault(faultMsg);
                notifyError(methodName, faultMsg);
                return res;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("setStornoRacunaResult")) {
                    Object resObj = response.getProperty("setStornoRacunaResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }

                String faultStr = getPropertyStringSafe(response, "fault");
                String data1Str = getPropertyStringSafe(response, "data1");
                String data2Str = getPropertyStringSafe(response, "data2");

                res.setFault(faultStr != null ? faultStr : "");
                res.setData1(data1Str != null ? data1Str : "");
                res.setData2(data2Str != null ? data2Str : "");

                if (faultStr != null && !faultStr.isEmpty() && !faultStr.contains("JSON")) {
                    res.setSuccess(false);
                } else {
                    res.setSuccess(true);
                }
            }

            String opis = "Klic setStornoRacuna (RACUN_ID=" + racunId + ", RAZLOG=" + stornoRazlogId + ", NOVO=" + novoNarocilo + ") -> data1=" + res.getData1() + ", data2=" + res.getData2() + ", fault=" + res.getFault();
            vpisKronologijeAsync(serverUrl, token, "", opis, 0, 0);

        } catch (Exception e) {
            String msg = formatServerException(e);
            Log.e(TAG, "setStornoRacuna napaka: " + msg, e);
            res.setSuccess(false);
            res.setFault(msg);
            notifyError(methodName, msg, e);
            throw e;
        }

        return res;
    }

    public static List<KartprijTp> getKartprij(String serverUrl, String token, String najdi, int obratId, Integer destinacijaId, String hisObratiCsv, boolean isDestinacijaSearch) throws Exception {
        return getKartprij(serverUrl, token, najdi, obratId, destinacijaId, hisObratiCsv, isDestinacijaSearch, false);
    }

    public static List<KartprijTp> getKartprij(String serverUrl, String token, String najdi, int obratId, Integer destinacijaId, String hisObratiCsv, boolean isDestinacijaSearch, boolean includeDepartingToday) throws Exception {
        String methodName = "getKartprij";
        String soapAction = NAMESPACE + "/" + methodName;
        List<KartprijTp> list = new ArrayList<>();

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "GetKartprijRqTp");

            if (najdi != null && !najdi.trim().isEmpty()) {
                rq.addProperty("Najdi", najdi.trim().toUpperCase(Locale.ROOT));
            } else {
                rq.addProperty("Najdi", "");
            }

            if (isDestinacijaSearch || obratId == 0) {
                if (hisObratiCsv != null && !hisObratiCsv.trim().isEmpty()) {
                    SoapObject obratiSoap = new SoapObject(NAMESPACE, "ArrayOfInt1");
                    String[] parts = hisObratiCsv.split(",");
                    for (String part : parts) {
                        try {
                            int oId = Integer.parseInt(part.trim());
                            obratiSoap.addProperty("int", oId);
                        } catch (Exception ignored) {}
                    }
                    rq.addProperty("OBRATI", obratiSoap);
                } else if (destinacijaId != null && destinacijaId > 0) {
                    rq.addProperty("DESTINACIJA_ID", destinacijaId);
                } else if (obratId > 0) {
                    rq.addProperty("OBRAT_ID", obratId);
                }
            } else {
                if (obratId > 0) {
                    rq.addProperty("OBRAT_ID", obratId);
                }
            }

            if (includeDepartingToday) {
                SimpleDateFormat sdfOdh = new SimpleDateFormat("yyyy-MM-dd'T'00:00:00", Locale.US);
                rq.addProperty("DAT_ODH_X", sdfOdh.format(new Date()));
            }

            request.addProperty("rq", rq);
            if (token != null && !token.isEmpty()) {
                request.addProperty("token", token);
            }

            SoapSerializationEnvelope envelope = createEnvelope(request);
            String fullEndpoint = formatEndpoint(serverUrl);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            transport.debug = true;
            callSoapTransport(transport, soapAction, envelope, methodName, null);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = "SoapFault: " + fault.faultstring;
                Log.e(TAG, methodName + " SoapFault: " + faultMsg);
                Exception faultEx = new Exception(faultMsg);
                notifyError(methodName, faultMsg, faultEx);
                throw faultEx;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getKartprijResult")) {
                    Object resObj = response.getProperty("getKartprijResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                } else if (response.hasProperty("GetKartprijResult")) {
                    Object resObj = response.getProperty("GetKartprijResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }

                if (response != null) {
                    SoapObject container = null;
                    if (response.hasProperty("KARTPRIJ")) {
                        Object o = response.getProperty("KARTPRIJ");
                        if (o instanceof SoapObject) container = (SoapObject) o;
                    } else if (response.hasProperty("Kartprij")) {
                        Object o = response.getProperty("Kartprij");
                        if (o instanceof SoapObject) container = (SoapObject) o;
                    }

                    if (container != null) {
                        for (int i = 0; i < container.getPropertyCount(); i++) {
                            Object prop = container.getProperty(i);
                            if (prop instanceof SoapObject) {
                                KartprijTp kp = parseKartprijTp((SoapObject) prop);
                                if (kp != null && (kp.getPrijavaId() > 0 || kp.getProstorId() > 0 || (kp.getImeGosta() != null && !kp.getImeGosta().isEmpty()))) {
                                    list.add(kp);
                                }
                            }
                        }
                    }

                    if (list.isEmpty()) {
                        for (int i = 0; i < response.getPropertyCount(); i++) {
                            Object prop = response.getProperty(i);
                            if (prop instanceof SoapObject) {
                                SoapObject itemSoap = (SoapObject) prop;
                                String name = itemSoap.getName();
                                if ("KARTPRIJ".equalsIgnoreCase(name) || "ArrayOfKartprijTp".equalsIgnoreCase(name)) {
                                    for (int j = 0; j < itemSoap.getPropertyCount(); j++) {
                                        Object sub = itemSoap.getProperty(j);
                                        if (sub instanceof SoapObject) {
                                            KartprijTp kp = parseKartprijTp((SoapObject) sub);
                                            if (kp != null && (kp.getPrijavaId() > 0 || kp.getProstorId() > 0 || (kp.getImeGosta() != null && !kp.getImeGosta().isEmpty()))) {
                                                list.add(kp);
                                            }
                                        }
                                    }
                                } else if ("KartprijTp".equalsIgnoreCase(name)) {
                                    KartprijTp kp = parseKartprijTp(itemSoap);
                                    if (kp != null && (kp.getPrijavaId() > 0 || kp.getProstorId() > 0 || (kp.getImeGosta() != null && !kp.getImeGosta().isEmpty()))) {
                                        list.add(kp);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Log.d(TAG, "getKartprij USPEŠNO: pridobljenih " + list.size() + " sob/prijav.");
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "getKartprij napaka: " + msg, e);
            throw e;
        }

        return list;
    }

    private static KartprijTp parseKartprijTp(SoapObject soap) {
        if (soap == null) return null;
        KartprijTp kp = new KartprijTp();

        String prijIdStr = getPropertyStringSafe(soap, "PRIJAVA_ID");
        if (prijIdStr != null) {
            try { kp.setPrijavaId(Integer.parseInt(prijIdStr)); } catch (Exception ignored) {}
        }

        String prostorIdStr = getPropertyStringSafe(soap, "PROSTOR_ID");
        if (prostorIdStr != null) {
            try { kp.setProstorId(Integer.parseInt(prostorIdStr)); } catch (Exception ignored) {}
        }

        String obratIdStr = getPropertyStringSafe(soap, "OBRAT_ID");
        if (obratIdStr != null) {
            try { kp.setObratId(Integer.parseInt(obratIdStr)); } catch (Exception ignored) {}
        }

        String imeGosta = getPropertyStringSafe(soap, "IMEGOSTA");
        if (imeGosta != null) kp.setImeGosta(imeGosta.trim());

        String storitev = getPropertyStringSafe(soap, "NAZIVSTORITVE");
        if (storitev != null) kp.setNazivStoritve(storitev.trim());

        String strm = getPropertyStringSafe(soap, "NAZIV_STRM");
        if (strm != null) kp.setNazivStrm(strm.trim());

        String tipKart = getPropertyStringSafe(soap, "TIP_KART");
        if (tipKart != null) kp.setTipKart(tipKart.trim());

        String obratNaziv = getPropertyStringSafe(soap, "OBRAT_NAZIV");
        if (obratNaziv != null) kp.setObratNaziv(obratNaziv.trim());

        return kp;
    }

    public static List<PartnerTp> getPartner(String serverUrl, String token, String iskanje, Integer partnerId, Integer tipPartner, Integer strMestoId, boolean neIsciPoDurs) throws Exception {
        String methodName = "getPartner";
        String soapAction = NAMESPACE + "/" + methodName;
        List<PartnerTp> list = new ArrayList<>();

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "GetPartnerRqTp");

            if (iskanje != null && !iskanje.trim().isEmpty()) {
                rq.addProperty("Iskanje", iskanje.trim());
            }
            if (partnerId != null && partnerId > 0) {
                rq.addProperty("PARTNER_ID", partnerId);
            }
            if (tipPartner != null && tipPartner > 0) {
                rq.addProperty("TIP_PARTNER", tipPartner);
            }
            if (strMestoId != null && strMestoId > 0) {
                rq.addProperty("STR_MESTO_ID", strMestoId);
            }
            rq.addProperty("NeIsciPoDurs", neIsciPoDurs);

            request.addProperty("rq", rq);
            if (token != null && !token.isEmpty()) {
                request.addProperty("token", token);
            }

            SoapSerializationEnvelope envelope = createEnvelope(request);
            String fullEndpoint = formatEndpoint(serverUrl);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            transport.debug = true;
            callSoapTransport(transport, soapAction, envelope, methodName, null);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = "SoapFault: " + fault.faultstring;
                Log.e(TAG, methodName + " SoapFault: " + faultMsg);
                Exception faultEx = new Exception(faultMsg);
                notifyError(methodName, faultMsg, faultEx);
                throw faultEx;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getPartnerResult")) {
                    Object resObj = response.getProperty("getPartnerResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                } else if (response.hasProperty("GetPartnerResult")) {
                    Object resObj = response.getProperty("GetPartnerResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }

                if (response != null) {
                    SoapObject partnerContainer = null;
                    if (response.hasProperty("PARTNER")) {
                        Object o = response.getProperty("PARTNER");
                        if (o instanceof SoapObject) partnerContainer = (SoapObject) o;
                    } else if (response.hasProperty("Partner")) {
                        Object o = response.getProperty("Partner");
                        if (o instanceof SoapObject) partnerContainer = (SoapObject) o;
                    }

                    if (partnerContainer != null) {
                        for (int i = 0; i < partnerContainer.getPropertyCount(); i++) {
                            Object prop = partnerContainer.getProperty(i);
                            if (prop instanceof SoapObject) {
                                PartnerTp pt = parsePartnerTp((SoapObject) prop);
                                if (pt != null && pt.getNaziv() != null && !pt.getNaziv().trim().isEmpty()) {
                                    list.add(pt);
                                }
                            }
                        }
                    }

                    if (list.isEmpty()) {
                        for (int i = 0; i < response.getPropertyCount(); i++) {
                            Object prop = response.getProperty(i);
                            if (prop instanceof SoapObject) {
                                SoapObject itemSoap = (SoapObject) prop;
                                String name = itemSoap.getName();
                                if ("PARTNER".equalsIgnoreCase(name) || "ArrayOfPartnerTp".equalsIgnoreCase(name)) {
                                    for (int j = 0; j < itemSoap.getPropertyCount(); j++) {
                                        Object sub = itemSoap.getProperty(j);
                                        if (sub instanceof SoapObject) {
                                            PartnerTp pt = parsePartnerTp((SoapObject) sub);
                                            if (pt != null && pt.getNaziv() != null && !pt.getNaziv().trim().isEmpty()) {
                                                list.add(pt);
                                            }
                                        }
                                    }
                                } else if ("PartnerTp".equalsIgnoreCase(name)) {
                                    PartnerTp pt = parsePartnerTp(itemSoap);
                                    if (pt != null && pt.getNaziv() != null && !pt.getNaziv().trim().isEmpty()) {
                                        list.add(pt);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Log.d(TAG, "getPartner USPEŠNO: pridobljenih " + list.size() + " partnerjev.");
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "getPartner napaka: " + msg, e);
            throw e;
        }

        return list;
    }

    private static PartnerTp parsePartnerTp(SoapObject soap) {
        if (soap == null) return null;
        PartnerTp pt = new PartnerTp();

        String partIdStr = getPropertyStringSafe(soap, "PARTNER_ID");
        if (partIdStr != null) {
            try { pt.setPartnerId(Integer.parseInt(partIdStr)); } catch (Exception ignored) {}
        }

        String naziv = getPropertyStringSafe(soap, "NAZIV");
        if (naziv != null) pt.setNaziv(naziv.trim());

        String ulica = getPropertyStringSafe(soap, "NAS_ULICA");
        if (ulica != null) pt.setNasUlica(ulica.trim());

        String posta = getPropertyStringSafe(soap, "NAZIVPOSTA");
        if (posta != null) pt.setNazivPosta(posta.trim());

        String davcna = getPropertyStringSafe(soap, "DAVCNAST");
        if (davcna != null) pt.setDavcnaSt(davcna.trim());

        String rabatStr = getPropertyStringSafe(soap, "RABAT");
        if (rabatStr != null) {
            try {
                rabatStr = rabatStr.replace(",", ".").trim();
                pt.setRabat(new BigDecimal(rabatStr));
            } catch (Exception ignored) {}
        }

        String sklic = getPropertyStringSafe(soap, "SKLIC");
        if (sklic != null) pt.setSklic(sklic.trim());

        String dsNaziv = getPropertyStringSafe(soap, "NAZIV_DAVCNASKUPINA");
        if (dsNaziv != null && !dsNaziv.trim().isEmpty()) {
            pt.setNazivDavcnaSkupina(dsNaziv.trim());
        }
        String dsNaslov = getPropertyStringSafe(soap, "NAS_ULICA_DAVCNASKUPINA");
        if (dsNaslov != null && !dsNaslov.trim().isEmpty()) {
            pt.setNasUlicaDavcnaSkupina(dsNaslov.trim());
        }
        String dsDavcna = getPropertyStringSafe(soap, "DAVCNASTSKUPINA");
        if (dsDavcna != null && !dsDavcna.trim().isEmpty()) {
            pt.setDavcnaStSkupina(dsDavcna.trim());
        }

        String davcnaSkupina = getPropertyStringSafe(soap, "DAVCNA_SKUPINA");
        if (davcnaSkupina == null || davcnaSkupina.trim().isEmpty()) {
            davcnaSkupina = getPropertyStringSafe(soap, "DAVCNA_SKUPINA_NAZIV");
        }
        if (davcnaSkupina != null && !davcnaSkupina.trim().isEmpty()) {
            pt.setDavcnaSkupina(davcnaSkupina.trim());
        }

        return pt;
    }

    public static KartprijTp getPrijava(String serverUrl, String token, int prijavaId) {
        String methodName = "getPrijava";
        String soapAction = NAMESPACE + "/" + methodName;
        if (prijavaId <= 0) return null;

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "GetPrijavaRqTp");
            rq.addProperty("PRIJAVA_ID", prijavaId);
            request.addProperty("rq", rq);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = new SoapSerializationEnvelope(SoapEnvelope.VER11);
            envelope.dotNet = true;
            envelope.setOutputSoapObject(request);

            HttpTransportSE transport = new HttpTransportSE(serverUrl, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "prijavaId=" + prijavaId);

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("getPrijavaResult")) {
                    Object o = response.getProperty("getPrijavaResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else if (response.hasProperty("GetPrijavaResult")) {
                    Object o = response.getProperty("GetPrijavaResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null) {
                    if (resObj.hasProperty("PRIJAVA")) {
                        Object o = resObj.getProperty("PRIJAVA");
                        if (o instanceof SoapObject) return parseKartprijTp((SoapObject) o);
                    } else if (resObj.hasProperty("Prijava")) {
                        Object o = resObj.getProperty("Prijava");
                        if (o instanceof SoapObject) return parseKartprijTp((SoapObject) o);
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "getPrijava napaka za prijavaId=" + prijavaId + ": " + e.getMessage());
        }
        return null;
    }

    public static List<SlipEmaTp> getSlipEma2(String serverUrl, String token, int racunId) {
        String methodName = "getSlipEma2";
        String soapAction = NAMESPACE + "/" + methodName;
        List<SlipEmaTp> list = new ArrayList<>();
        if (racunId <= 0) return list;

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "GetSlipEma2RqTp");
            rq.addProperty("STEVILKA_RACUNA", racunId);
            request.addProperty("rq", rq);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = createEnvelope(request);
            String fullEndpoint = formatEndpoint(serverUrl);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("getSlipEma2Result")) {
                    Object o = response.getProperty("getSlipEma2Result");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else if (response.hasProperty("GetSlipEma2Result")) {
                    Object o = response.getProperty("GetSlipEma2Result");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null) {
                    SoapObject slipListObj = null;
                    if (resObj.hasProperty("SlipList")) {
                        Object o = resObj.getProperty("SlipList");
                        if (o instanceof SoapObject) slipListObj = (SoapObject) o;
                    }
                    if (slipListObj != null) {
                        for (int i = 0; i < slipListObj.getPropertyCount(); i++) {
                            Object item = slipListObj.getProperty(i);
                            if (item instanceof SoapObject) {
                                SoapObject itemSoap = (SoapObject) item;
                                SlipEmaTp s = new SlipEmaTp();
                                String stRac = getPropertyStringSafe(itemSoap, "STEVILKA_RACUNA");
                                if (stRac != null) {
                                    try { s.setStevilkaRacuna(Integer.parseInt(stRac)); } catch (Exception ignored) {}
                                }
                                String pozId = getPropertyStringSafe(itemSoap, "POZICIJA_ID");
                                if (pozId != null) {
                                    try { s.setPozicijaId(Integer.parseInt(pozId)); } catch (Exception ignored) {}
                                }
                                String avt = getPropertyStringSafe(itemSoap, "AVTORIZACIJA");
                                if (avt != null) s.setAvtorizacija(avt.trim());
                                String transRef = getPropertyStringSafe(itemSoap, "ACQTRANSREF");
                                if (transRef != null) s.setAcqTransRef(transRef.trim());
                                String ref = getPropertyStringSafe(itemSoap, "ACQREFERENCE");
                                if (ref != null) s.setAcqReference(ref.trim());
                                String stType = getPropertyStringSafe(itemSoap, "STTYPE");
                                if (stType != null) s.setStType(stType.trim());
                                String cardNum = getPropertyStringSafe(itemSoap, "CARDNUMBER");
                                if (cardNum != null) s.setCardNumber(cardNum.trim());
                                String stKart = getPropertyStringSafe(itemSoap, "STEVILKA_KARTICE");
                                if (stKart != null) s.setStevilkaKartice(stKart.trim());
                                String slipPrint = getPropertyStringSafe(itemSoap, "SLIP_PRINT");
                                if (slipPrint != null) s.setSlipPrint(slipPrint.trim());
                                String slipPrints = getPropertyStringSafe(itemSoap, "SLIP_PRINTS");
                                if (slipPrints != null) s.setSlipPrints(slipPrints.trim());
                                list.add(s);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "getSlipEma2 napaka za racunId=" + racunId + ": " + e.getMessage());
        }
        return list;
    }

    public static boolean setSlipEma(String serverUrl, String token, SlipEmaTp req) {
        String methodName = "setSlipEma";
        String soapAction = NAMESPACE + "/" + methodName;
        if (req == null) return false;

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "SetSlipEmaRqTp");
            rq.addProperty("STEVILKA_RACUNA", req.getStevilkaRacuna());
            rq.addProperty("POZICIJA_ID", req.getPozicijaId());
            rq.addProperty("STEVILKA_KARTICE", req.getStevilkaKartice() != null ? req.getStevilkaKartice() : "");
            rq.addProperty("SLIP_PRINT", req.getSlipPrint() != null ? req.getSlipPrint() : "");
            rq.addProperty("USPELO", req.getUspelo() != null ? req.getUspelo() : "DA");
            rq.addProperty("SLIP_PRINTS", req.getSlipPrints() != null ? req.getSlipPrints() : "");
            rq.addProperty("AVTORIZACIJA", req.getAvtorizacija() != null ? req.getAvtorizacija() : "PAY");
            rq.addProperty("PROJEKT_ID", req.getProjektId());
            rq.addProperty("ACQTRANSREF", req.getAcqTransRef() != null ? req.getAcqTransRef() : "");
            String stTypeVal = req.getStType() != null ? req.getStType() : "";
            if (stTypeVal.length() > 19) {
                // Skladno z Delphi uSixTapPayment.pas: Copy(pOperacija, 0, 19) (Oracle STTYPE omejitev)
                stTypeVal = stTypeVal.substring(0, 19);
            }
            rq.addProperty("STTYPE", stTypeVal);
            rq.addProperty("APPIDENTIFIER", req.getAppIdentifier() != null ? req.getAppIdentifier() : "");
            rq.addProperty("AUTHREFERENCE", req.getAuthReference() != null ? req.getAuthReference() : "");
            rq.addProperty("AUTHNUMBER", req.getAuthNumber() != null ? req.getAuthNumber() : "");
            rq.addProperty("CARDNUMBER", req.getCardNumber() != null ? req.getCardNumber() : "");
            rq.addProperty("ACQREFERENCE", req.getAcqReference() != null ? req.getAcqReference() : "");
            Integer strmId = req.getStrmId();
            if (strmId == null || strmId <= 0) {
                Integer fallbackToc = Globals.getInstance().getTocilnicaId();
                if (fallbackToc != null && fallbackToc > 0) {
                    strmId = fallbackToc;
                }
            }
            if (strmId != null) {
                rq.addProperty("STRM_ID", strmId);
            }
            if (req.getZnesekSlip() != null) {
                rq.addProperty("ZNESEK_SLIP", req.getZnesekSlip().toPlainString());
            }
            if (req.getZnesek() != null) {
                rq.addProperty("ZNESEK", req.getZnesek().toPlainString());
            }

            request.addProperty("rq", rq);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = createEnvelope(request);
            String fullEndpoint = formatEndpoint(serverUrl);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            transport.debug = true;
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + req.getStevilkaRacuna());
            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultStr = fault.faultstring != null ? fault.faultstring : fault.toString();
                Log.w(TAG, "setSlipEma SoapFault: " + faultStr);
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP setSlipEma R:" + req.getStevilkaRacuna(), "SoapFault: " + faultStr);
                return false;
            }
            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject res = (SoapObject) envelope.bodyIn;
                if (res.hasProperty("setSlipEmaResult")) {
                    Object rObj = res.getProperty("setSlipEmaResult");
                    if (rObj instanceof SoapObject) {
                        String f = getPropertyStringSafe((SoapObject) rObj, "fault");
                        if (f != null && !f.trim().isEmpty()) {
                            Log.w(TAG, "setSlipEma server fault: " + f);
                            Globals.getInstance().vpisiNapakoKronologija("setSlipEma fault", f);
                            return false;
                        }
                    }
                }
            }
            return true;
        } catch (Exception e) {
            Log.w(TAG, "setSlipEma napaka: " + e.getMessage());
            Globals.getInstance().vpisiNapakoKronologija("setSlipEma", e);
            return false;
        }
    }

    public static List<AkcijaTp> akcijaSetKuponiRacuna(String serverUrl, String token, int racunId) {
        String methodName = "akcijaSetKuponiRacuna";
        String soapAction = NAMESPACE + "/" + methodName;
        List<AkcijaTp> list = new ArrayList<>();
        if (racunId <= 0) {
            String msg = methodName + " preklican R:" + racunId + " (racunId <= 0)";
            Log.d(TAG, msg);
            Globals.getInstance().vpisiKronologijoDebugL2(msg);
            return list;
        }

        Globals.getInstance().vpisiKronologijoDebugL2("Klic " + methodName + " zacetek R:" + racunId);

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            request.addProperty("racunId", racunId);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = new SoapSerializationEnvelope(SoapEnvelope.VER11);
            envelope.dotNet = true;
            envelope.setOutputSoapObject(request);

            HttpTransportSE transport = new HttpTransportSE(serverUrl, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = methodName + " SoapFault: " + fault.faultstring;
                Log.e(TAG, faultMsg);
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP " + methodName + " R:" + racunId, "SoapFault: " + fault.faultstring);
                return list;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("akcijaSetKuponiRacunaResult")) {
                    Object o = response.getProperty("akcijaSetKuponiRacunaResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null && resObj.hasProperty("Akcije")) {
                    Object o = resObj.getProperty("Akcije");
                    if (o instanceof SoapObject) {
                        SoapObject akcijeObj = (SoapObject) o;
                        for (int i = 0; i < akcijeObj.getPropertyCount(); i++) {
                            Object item = akcijeObj.getProperty(i);
                            if (item instanceof SoapObject) {
                                AkcijaTp a = parseAkcijaTp((SoapObject) item);
                                if (a != null) list.add(a);
                            }
                        }
                    }
                }
            }
            String succMsg = methodName + " uspeh R:" + racunId + ", prejetih kuponov: " + list.size();
            Log.d(TAG, succMsg);
            Globals.getInstance().vpisiKronologijoDebugL2(succMsg);
        } catch (Exception e) {
            String errMsg = methodName + " napaka R:" + racunId + ": " + e.getMessage();
            Log.w(TAG, errMsg, e);
            Globals.getInstance().vpisiNapakoKronologija(methodName + " R:" + racunId, e);
        }
        return list;
    }

    public static List<AkcijaTp> akcijaGet(String serverUrl, String token, int racunId) {
        String methodName = "akcijaGet";
        String soapAction = NAMESPACE + "/" + methodName;
        List<AkcijaTp> list = new ArrayList<>();
        if (racunId <= 0) {
            String msg = methodName + " preklican R:" + racunId + " (racunId <= 0)";
            Log.d(TAG, msg);
            Globals.getInstance().vpisiKronologijoDebugL2(msg);
            return list;
        }

        Globals.getInstance().vpisiKronologijoDebugL2("Klic " + methodName + " zacetek R:" + racunId);

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "AkcijaGetRqTp");
            rq.addProperty("RACUN_ID", racunId);
            request.addProperty("rq", rq);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = new SoapSerializationEnvelope(SoapEnvelope.VER11);
            envelope.dotNet = true;
            envelope.setOutputSoapObject(request);

            HttpTransportSE transport = new HttpTransportSE(serverUrl, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = methodName + " SoapFault: " + fault.faultstring;
                Log.e(TAG, faultMsg);
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP " + methodName + " R:" + racunId, "SoapFault: " + fault.faultstring);
                return list;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("akcijaGetResult")) {
                    Object o = response.getProperty("akcijaGetResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null && resObj.hasProperty("Akcije")) {
                    Object o = resObj.getProperty("Akcije");
                    if (o instanceof SoapObject) {
                        SoapObject akcijeObj = (SoapObject) o;
                        for (int i = 0; i < akcijeObj.getPropertyCount(); i++) {
                            Object item = akcijeObj.getProperty(i);
                            if (item instanceof SoapObject) {
                                AkcijaTp a = parseAkcijaTp((SoapObject) item);
                                if (a != null) list.add(a);
                            }
                        }
                    }
                }
            }
            String succMsg = methodName + " uspeh R:" + racunId + ", prejetih kuponov: " + list.size();
            Log.d(TAG, succMsg);
            Globals.getInstance().vpisiKronologijoDebugL2(succMsg);
        } catch (Exception e) {
            String errMsg = methodName + " napaka R:" + racunId + ": " + e.getMessage();
            Log.w(TAG, errMsg, e);
            Globals.getInstance().vpisiNapakoKronologija(methodName + " R:" + racunId, e);
        }
        return list;
    }

    public static AkcijaTp akcijaNaziv(String serverUrl, String token, int akcijaId) {
        String methodName = "akcijaNaziv";
        String soapAction = NAMESPACE + "/" + methodName;
        if (akcijaId <= 0) return null;

        Globals.getInstance().vpisiKronologijoDebugL0("Klic " + methodName + " zacetek za akcijaId=" + akcijaId);

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            request.addProperty("akcijaId", akcijaId);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = new SoapSerializationEnvelope(SoapEnvelope.VER11);
            envelope.dotNet = true;
            envelope.setOutputSoapObject(request);

            HttpTransportSE transport = new HttpTransportSE(serverUrl, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "akcijaId=" + akcijaId);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = methodName + " SoapFault: " + fault.faultstring;
                Log.e(TAG, faultMsg);
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP " + methodName + " akcijaId=" + akcijaId, "SoapFault: " + fault.faultstring);
                return null;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("akcijaNazivResult")) {
                    Object o = response.getProperty("akcijaNazivResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null) {
                    AkcijaTp a = parseAkcijaTp(resObj);
                    if (a.getAkcijaId() <= 0) {
                        a.setAkcijaId(akcijaId);
                    }
                    String succMsg = methodName + " uspeh za akcijaId=" + akcijaId + ": " + a.getNaziv();
                    Log.d(TAG, succMsg);
                    Globals.getInstance().vpisiKronologijoDebugL0(succMsg);
                    return a;
                }
            }
        } catch (Exception e) {
            String errMsg = methodName + " napaka za akcijaId=" + akcijaId + ": " + e.getMessage();
            Log.w(TAG, errMsg, e);
            if (!isServerExceptionLogged(e)) {
                Globals.getInstance().vpisiKronologijoDebugL0(errMsg);
            }
        }
        return null;
    }

    private static AkcijaTp parseAkcijaTp(SoapObject soap) {
        if (soap == null) return null;
        AkcijaTp a = new AkcijaTp();
        String idStr = getPropertyStringSafe(soap, "AKCIJA_ID");
        if (idStr != null) {
            try { a.setAkcijaId(Integer.parseInt(idStr.trim())); } catch (Exception ignored) {}
        }
        String tipAkcStr = getPropertyStringSafe(soap, "TIP_AKCIJE");
        if (tipAkcStr != null) {
            try { a.setTipAkcije(Integer.parseInt(tipAkcStr.trim())); } catch (Exception ignored) {}
        }
        String placIdStr = getPropertyStringSafe(soap, "PLACILO_ID");
        if (placIdStr != null) {
            try { a.setPlaciloId(Integer.parseInt(placIdStr.trim())); } catch (Exception ignored) {}
        }
        String partIdStr = getPropertyStringSafe(soap, "PARTNER_ID_ZAPLACILO");
        if (partIdStr != null) {
            try { a.setPartnerIdZaPlacilo(Integer.parseInt(partIdStr.trim())); } catch (Exception ignored) {}
        }
        String popProcStr = getPropertyStringSafe(soap, "POPUST_PROC");
        if (popProcStr != null && !popProcStr.trim().isEmpty()) {
            try { a.setPopustProc(new BigDecimal(popProcStr.replace(",", ".").trim())); } catch (Exception ignored) {}
        }
        String popZnStr = getPropertyStringSafe(soap, "POPUST_ZNESEK");
        if (popZnStr != null && !popZnStr.trim().isEmpty()) {
            try { a.setPopustZnesek(new BigDecimal(popZnStr.replace(",", ".").trim())); } catch (Exception ignored) {}
        }
        String minVrStr = getPropertyStringSafe(soap, "MIN_VREDNOST_RACUNA");
        if (minVrStr != null && !minVrStr.trim().isEmpty()) {
            try { a.setMinVrednostRacuna(new BigDecimal(minVrStr.replace(",", ".").trim())); } catch (Exception ignored) {}
        }
        String kuponId = getPropertyStringSafe(soap, "KUPON_ID");
        if (kuponId != null) a.setKuponId(kuponId.trim());
        String naziv = getPropertyStringSafe(soap, "NAZIV");
        if (naziv != null) a.setNaziv(naziv.trim());
        String tipNaziv = getPropertyStringSafe(soap, "TIP_NAZIV");
        if (tipNaziv != null) a.setTipNaziv(tipNaziv.trim());
        String opis = getPropertyStringSafe(soap, "OPIS");
        if (opis != null) a.setOpis(opis.trim());
        String tisk = getPropertyStringSafe(soap, "TISK");
        if (tisk != null) a.setTisk(tisk.trim());
        String datumOd = getPropertyStringSafe(soap, "DATUM_OD");
        if (datumOd != null) a.setDatumOd(datumOd.trim());
        String datumDo = getPropertyStringSafe(soap, "DATUM_DO");
        if (datumDo != null) a.setDatumDo(datumDo.trim());
        return a;
    }

    public static class AkcijaGetResult {
        public final List<AkcijaTp> akcije = new ArrayList<>();
        public String fault = "";
        public String data1 = "";
    }

    public static class AkcijaArtikliResult {
        public final List<AkcijaArtikelTp> artikli = new ArrayList<>();
        public String fault = "";
    }

    /**
     * Poišče veljavne kupone po KUPON_ID ali PRIJAVA_ID za izbrano stroškovno mesto in današnji datum.
     * WSDL zaporedje v AkcijaGetRqTp: PRIJAVA_ID, KUPON_ID, STR_MESTO_ID, DATUM_OD, DATUM_DO, RACUN_ID.
     */
    public static AkcijaGetResult akcijaGetByKuponOrPrijava(String serverUrl, String token, String kuponId, int prijavaId, int strMestoId) {
        String methodName = "akcijaGet";
        String soapAction = NAMESPACE + "/" + methodName;
        AkcijaGetResult res = new AkcijaGetResult();
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "AkcijaGetRqTp");

            if (prijavaId > 0) {
                rq.addProperty("PRIJAVA_ID", prijavaId);
            } else if (kuponId != null && !kuponId.trim().isEmpty()) {
                rq.addProperty("KUPON_ID", kuponId.trim());
            }
            if (strMestoId > 0) {
                rq.addProperty("STR_MESTO_ID", strMestoId);
            }
            String todayIso = new SimpleDateFormat("yyyy-MM-dd'T'00:00:00", Locale.US).format(new Date());
            rq.addProperty("DATUM_OD", todayIso);
            rq.addProperty("DATUM_DO", todayIso);

            request.addProperty("rq", rq);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = createEnvelope(request);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            String ctx = prijavaId > 0 ? ("PRIJAVA:" + prijavaId) : ("K:" + kuponId);
            callSoapTransport(transport, soapAction, envelope, methodName, ctx);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                res.fault = fault.faultstring != null ? fault.faultstring : "SoapFault";
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP " + methodName + " " + ctx, "SoapFault: " + res.fault);
                return res;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("akcijaGetResult")) {
                    Object o = response.getProperty("akcijaGetResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null) {
                    String f = getPropertyStringSafe(resObj, "fault");
                    if (f != null && !f.trim().isEmpty()) res.fault = f.trim();
                    String d1 = getPropertyStringSafe(resObj, "data1");
                    if (d1 != null) res.data1 = d1.trim();

                    if (resObj.hasProperty("Akcije")) {
                        Object o = resObj.getProperty("Akcije");
                        if (o instanceof SoapObject) {
                            SoapObject akcijeObj = (SoapObject) o;
                            for (int i = 0; i < akcijeObj.getPropertyCount(); i++) {
                                Object item = akcijeObj.getProperty(i);
                                if (item instanceof SoapObject) {
                                    AkcijaTp a = parseAkcijaTp((SoapObject) item);
                                    if (a != null) res.akcije.add(a);
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            res.fault = e.getMessage() != null ? e.getMessage() : "Napaka povezave";
            Globals.getInstance().vpisiNapakoKronologija(methodName, e);
        }
        return res;
    }

    /**
     * Pridobi seznam artiklov za akcijo (akcijaArtikli).
     */
    public static AkcijaArtikliResult akcijaArtikli(String serverUrl, String token, int akcijaId) {
        String methodName = "akcijaArtikli";
        String soapAction = NAMESPACE + "/" + methodName;
        AkcijaArtikliResult res = new AkcijaArtikliResult();
        if (akcijaId <= 0) return res;
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "AkcijaArtikliRqTp");
            rq.addProperty("AKCIJA_ID", akcijaId);
            request.addProperty("rq", rq);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = createEnvelope(request);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "akcijaId=" + akcijaId);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                res.fault = fault.faultstring != null ? fault.faultstring : "SoapFault";
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP " + methodName + " akcijaId=" + akcijaId, "SoapFault: " + res.fault);
                return res;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("akcijaArtikliResult")) {
                    Object o = response.getProperty("akcijaArtikliResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null) {
                    String f = getPropertyStringSafe(resObj, "fault");
                    if (f != null && !f.trim().isEmpty()) res.fault = f.trim();
                    if (resObj.hasProperty("Artikli")) {
                        Object o = resObj.getProperty("Artikli");
                        if (o instanceof SoapObject) {
                            SoapObject arr = (SoapObject) o;
                            for (int i = 0; i < arr.getPropertyCount(); i++) {
                                Object item = arr.getProperty(i);
                                if (item instanceof SoapObject) {
                                    AkcijaArtikelTp aa = parseAkcijaArtikelTp((SoapObject) item);
                                    if (aa != null) res.artikli.add(aa);
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            res.fault = e.getMessage() != null ? e.getMessage() : "Napaka povezave";
            Globals.getInstance().vpisiNapakoKronologija(methodName + " akcijaId=" + akcijaId, e);
        }
        return res;
    }

    private static AkcijaArtikelTp parseAkcijaArtikelTp(SoapObject soap) {
        if (soap == null) return null;
        AkcijaArtikelTp aa = new AkcijaArtikelTp();
        String n4 = getPropertyStringSafe(soap, "NIVO4_ID");
        if (n4 != null) {
            try { aa.setNivo4Id(Integer.parseInt(n4.trim())); } catch (Exception ignored) {}
        }
        String izb = getPropertyStringSafe(soap, "IZBIRA");
        if (izb != null) {
            try { aa.setIzbira(Integer.parseInt(izb.trim())); } catch (Exception ignored) {}
        }
        String ep = getPropertyStringSafe(soap, "ENOTA_PRODAJE");
        if (ep != null && !ep.trim().isEmpty()) {
            try { aa.setEnotaProdaje(new BigDecimal(ep.replace(",", ".").trim())); } catch (Exception ignored) {}
        }
        String kol = getPropertyStringSafe(soap, "KOLICINA");
        if (kol != null && !kol.trim().isEmpty()) {
            try { aa.setKolicina(new BigDecimal(kol.replace(",", ".").trim())); } catch (Exception ignored) {}
        }
        String cena = getPropertyStringSafe(soap, "CENA");
        if (cena != null && !cena.trim().isEmpty()) {
            try { aa.setCena(new BigDecimal(cena.replace(",", ".").trim())); } catch (Exception ignored) {}
        }
        return aa;
    }

    /**
     * Označi kupon kot izkoriščen (akcijaKoristiKupon). Skladno z Delphi TdmGisOrder.KoristiKupon.
     */
    public static boolean akcijaKoristiKupon(String serverUrl, String token, String kuponId) {
        String methodName = "akcijaKoristiKupon";
        String soapAction = NAMESPACE + "/" + methodName;
        if (kuponId == null || kuponId.trim().isEmpty()) return false;
        String trimmed = kuponId.trim();
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            request.addProperty("kuponId", trimmed);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = createEnvelope(request);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "K:" + trimmed);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP " + methodName + " K:" + trimmed, "SoapFault: " + fault.faultstring);
                return false;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("akcijaKoristiKuponResult")) {
                    Object o = response.getProperty("akcijaKoristiKuponResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null) {
                    String fault = getPropertyStringSafe(resObj, "fault");
                    String data1 = getPropertyStringSafe(resObj, "data1");
                    if (fault == null || fault.trim().isEmpty()) {
                        Globals.getInstance().vpisiKronologijoDebugL0("AKCIJA KoristiKupon K:" + trimmed + " update zapisov:" + (data1 != null ? data1 : ""));
                        return true;
                    } else {
                        Globals.getInstance().vpisiKronologijoDebugL1("Napaka AKCIJA KoristiKupon K:" + trimmed + " Fault:" + fault);
                        return false;
                    }
                }
            }
        } catch (Exception e) {
            Globals.getInstance().vpisiNapakoKronologija(methodName + " K:" + trimmed, e);
        }
        return false;
    }

    /**
     * Stornira / sprosti kupone vezane na račun (akcijaStornoKupon). Skladno z Delphi TdmGisOrder.StornoKupona.
     */
    public static boolean akcijaStornoKupon(String serverUrl, String token, int racunId) {
        String methodName = "akcijaStornoKupon";
        String soapAction = NAMESPACE + "/" + methodName;
        if (racunId <= 0) return false;
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            request.addProperty("racunId", racunId);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = createEnvelope(request);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP " + methodName + " R:" + racunId, "SoapFault: " + fault.faultstring);
                return false;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("akcijaStornoKuponResult")) {
                    Object o = response.getProperty("akcijaStornoKuponResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null) {
                    String fault = getPropertyStringSafe(resObj, "fault");
                    String fStr = fault != null ? fault.trim() : "";
                    Globals.getInstance().vpisiKronologijoDebugL0("AKCIJA STORNO KUPONA ZA R:" + racunId + (fStr.isEmpty() ? "" : (" " + fStr)));
                    return fStr.isEmpty();
                }
            }
        } catch (Exception e) {
            Globals.getInstance().vpisiNapakoKronologija(methodName + " R:" + racunId, e);
        }
        return false;
    }

    /**
     * Razveljavi avtomatsko izdane kupone (TIP_AKCIJE=5/99) ob stornu računa, tako da vsak izdan kupon označi kot koriščen.
     * Skladno z Delphi TdmGisOrder.StornoAkcijaAvtomatKupon.
     */
    public static void stornoAkcijaAvtomatKupon(String serverUrl, String token, int racunId) {
        if (racunId <= 0) return;
        List<AkcijaTp> izdaniKuponi = akcijaGet(serverUrl, token, racunId);
        if (izdaniKuponi != null) {
            for (AkcijaTp k : izdaniKuponi) {
                if (k != null && !k.getKuponId().isEmpty()) {
                    akcijaKoristiKupon(serverUrl, token, k.getKuponId());
                }
            }
        }
    }

    /**
     * Strežniški obračun lojalnostnega akcijskega popusta (TIP_AKCIJE=2) prek akcijaSetLojalnost.
     * WSDL zaporedje v AkcijaSetLojalnostRqTp: AKCIJA_ID, RACUN_ID, VERZIJA, VrniRacun.
     */
    public static GetRacunRsTp akcijaSetLojalnost(String serverUrl, String token, int akcijaId, int racunId, int verzija, boolean vrniRacun) {
        String methodName = "akcijaSetLojalnost";
        String soapAction = NAMESPACE + "/" + methodName;
        GetRacunRsTp out = new GetRacunRsTp();
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "AkcijaSetLojalnostRqTp");
            rq.addProperty("AKCIJA_ID", akcijaId);
            rq.addProperty("RACUN_ID", racunId);
            rq.addProperty("VERZIJA", verzija);
            rq.addProperty("VrniRacun", vrniRacun);
            request.addProperty("rq", rq);
            request.addProperty("token", token != null ? token : "");

            SoapSerializationEnvelope envelope = createEnvelope(request);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                out.setFault(fault.faultstring != null ? fault.faultstring : "SoapFault");
                Globals.getInstance().vpisiOnNapakaKronologija("SOAP " + methodName + " R:" + racunId, "SoapFault: " + out.getFault());
                return out;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("akcijaSetLojalnostResult")) {
                    Object o = response.getProperty("akcijaSetLojalnostResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                }
                if (resObj != null) {
                    String topFault = getPropertyStringSafe(resObj, "fault");
                    if (topFault != null && !topFault.trim().isEmpty()) {
                        out.setFault(topFault.trim());
                    }
                    if (resObj.hasProperty("Racun")) {
                        Object racWrapperObj = resObj.getProperty("Racun");
                        if (racWrapperObj instanceof SoapObject) {
                            SoapObject racWrapper = (SoapObject) racWrapperObj;
                            String innerFault = getPropertyStringSafe(racWrapper, "fault");
                            if (innerFault != null && !innerFault.trim().isEmpty() && out.getFault().isEmpty()) {
                                out.setFault(innerFault.trim());
                            }
                            if (racWrapper.hasProperty("RACGLAVA")) {
                                Object rgObj = racWrapper.getProperty("RACGLAVA");
                                if (rgObj instanceof SoapObject) {
                                    out.setRacGlava(parseRacunTp((SoapObject) rgObj));
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            out.setFault(e.getMessage() != null ? e.getMessage() : "Napaka povezave");
            Globals.getInstance().vpisiNapakoKronologija(methodName + " R:" + racunId, e);
        }
        return out;
    }

    public static void insertIzpisan(String serverUrl, String token, IzpisanTp izpisan) throws Exception {
        String methodName = "insertIzpisan";
        String soapAction = NAMESPACE + "/" + methodName;

        try {
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            SoapObject rq = new SoapObject(NAMESPACE, "IzpisanTp");

            // WSDL IzpisanTp zaporedje:
            // 1. CAS_IZPISA (s:dateTime)
            if (izpisan.getCasIzpisa() != null && !izpisan.getCasIzpisa().isEmpty()) {
                rq.addProperty("CAS_IZPISA", izpisan.getCasIzpisa());
            } else {
                SimpleDateFormat sdfCas = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                rq.addProperty("CAS_IZPISA", sdfCas.format(new Date()));
            }

            // 2. DATUM (s:dateTime)
            if (izpisan.getDatum() != null && !izpisan.getDatum().isEmpty()) {
                rq.addProperty("DATUM", izpisan.getDatum());
            } else {
                SimpleDateFormat sdfDate = new SimpleDateFormat("yyyy-MM-dd'T'00:00:00'Z'", Locale.US);
                rq.addProperty("DATUM", sdfDate.format(new Date()));
            }

            // 3. IZPIS_AI (s:int, minOccurs=1)
            rq.addProperty("IZPIS_AI", izpisan.getIzpisAi());

            // 4. OSEBA_ID (s:int, minOccurs=1)
            rq.addProperty("OSEBA_ID", izpisan.getOsebaId());

            // 5. RACUN_ID (s:int, minOccurs=1)
            rq.addProperty("RACUN_ID", izpisan.getRacunId());

            // 6. STATUS (s:int, minOccurs=1)
            rq.addProperty("STATUS", izpisan.getStatus() > 0 ? izpisan.getStatus() : 2);

            // 7. TOCILNICA_ID (s:int, minOccurs=1)
            rq.addProperty("TOCILNICA_ID", izpisan.getTocilnicaId());

            // 8. URA (s:dateTime, minOccurs=1)
            if (izpisan.getUra() != null && !izpisan.getUra().isEmpty()) {
                rq.addProperty("URA", izpisan.getUra());
            } else {
                SimpleDateFormat sdfUra = new SimpleDateFormat("'1899-12-30T'HH:mm:ss'Z'", Locale.US);
                rq.addProperty("URA", sdfUra.format(new Date()));
            }

            // 9. VSEBINA (s:string, minOccurs=0)
            rq.addProperty("VSEBINA", izpisan.getVsebina() != null ? izpisan.getVsebina() : "");

            // 10. ZAKLJUCEN (s:int, minOccurs=1)
            rq.addProperty("ZAKLJUCEN", izpisan.getZakljucen());

            request.addProperty("rq", rq);
            if (token != null && !token.isEmpty()) {
                request.addProperty("token", token);
            }

            Globals.getInstance().vpisiKronologijoDebugL2(serverUrl, token, "",
                    "ws.insertIzpisan post R:" + izpisan.getRacunId() + " OSEBA:" + izpisan.getOsebaId() + " TOC:" + izpisan.getTocilnicaId(),
                    izpisan.getOsebaId(), izpisan.getTocilnicaId());

            SoapSerializationEnvelope envelope = createEnvelope(request);
            String fullEndpoint = formatEndpoint(serverUrl);
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            transport.debug = true;
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + izpisan.getRacunId());
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = "SoapFault: " + fault.faultstring;
                Log.e(TAG, methodName + " SoapFault: " + faultMsg);
                Exception faultEx = new Exception(faultMsg);
                notifyError(methodName + " R:" + izpisan.getRacunId(), faultMsg, faultEx);
                throw faultEx;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("insertIzpisanResult")) {
                    Object o = response.getProperty("insertIzpisanResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else if (response.hasProperty("InsertIzpisanResult")) {
                    Object o = response.getProperty("InsertIzpisanResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else {
                    resObj = response;
                }
                if (resObj != null) {
                    String fault = getPropertyStringSafe(resObj, "fault");
                    if (fault != null && !fault.trim().isEmpty()) {
                        Log.e(TAG, "insertIzpisan server fault: " + fault);
                        Globals.getInstance().vpisiKronologijoDebugL1(serverUrl, token, "",
                                "ws.insertIzpisan FAULT R:" + izpisan.getRacunId() + " " + fault,
                                izpisan.getOsebaId(), izpisan.getTocilnicaId());
                        throw new Exception("Server fault: " + fault);
                    }
                }
            }

            Log.d(TAG, "insertIzpisan USPEŠNO za račun: " + izpisan.getRacunId());
            Globals.getInstance().vpisiKronologijoDebugL2(serverUrl, token, "",
                    "ws.insertIzpisan USPEH R:" + izpisan.getRacunId(),
                    izpisan.getOsebaId(), izpisan.getTocilnicaId());
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "insertIzpisan napaka za račun " + izpisan.getRacunId() + ": " + msg, e);
            throw e;
        }
    }

    /**
     * Finančni pregled 2 (Izpis inkasa) po zgledu Delphi TdmGisOrder.FinancniPregled2:
     * Function TdmGisOrder.FinancniPregled2(const pStrm,pOsebaId:Integer):String;
     * reqreport.Report := 'Zakljucni1';
     * reqreport.StrmId.AsInteger := pStrm;
     * if pOsebaId <> 0 then reqreport.OsebaId.AsInteger := pOsebaId;
     * reqreport.format := pReportFormat;
     */
    public static SoapReportResult financniPregled2(String serverUrl, String token, int strmId, int osebaId) throws Exception {
        String format = Globals.getInstance().getReportFormat();
        if (format == null || format.trim().isEmpty()) {
            format = "txt";
        } else {
            format = format.trim().toLowerCase();
        }
        return getReport(serverUrl, token, "Zakljucni1", strmId, osebaId, format);
    }

    public static SoapReportResult getReport(String serverUrl, String token, String report, int strmId, int osebaId, String format) throws Exception {
        String methodName = "getReport";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "GetReportRqTp");

        // WSDL GetReportRqTp sequence: Format, Report, StrmId, OsebaId
        if (format != null && !format.isEmpty()) {
            rq.addProperty("Format", format);
        }
        if (report != null && !report.isEmpty()) {
            rq.addProperty("Report", report);
        }
        rq.addProperty("StrmId", strmId);
        if (osebaId > 0) {
            rq.addProperty("OsebaId", osebaId);
        }

        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            transport.debug = true;
            callSoapTransport(transport, soapAction, envelope, methodName, "report=" + report);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = "SoapFault: " + fault.faultstring;
                Log.e(TAG, methodName + " SoapFault: " + faultMsg);
                Exception faultEx = new Exception(faultMsg);
                notifyError(methodName, faultMsg, faultEx);
                throw faultEx;
            }

            SoapReportResult result = new SoapReportResult();
            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("getReportResult")) {
                    Object o = response.getProperty("getReportResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else if (response.hasProperty("GetReportResult")) {
                    Object o = response.getProperty("GetReportResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else {
                    resObj = response;
                }

                if (resObj != null) {
                    String fault = getPropertyStringSafe(resObj, "fault");
                    if (fault != null) result.setFault(fault);

                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    if (resObj.hasProperty("strings")) {
                        Object strObj = resObj.getProperty("strings");
                        if (strObj instanceof SoapObject) {
                            SoapObject arrStr = (SoapObject) strObj;
                            int count = arrStr.getPropertyCount();
                            for (int i = 0; i < count; i++) {
                                String chunk = arrStr.getPropertyAsString(i);
                                if (chunk != null && !chunk.isEmpty()) {
                                    try {
                                        byte[] decoded = Base64.decode(chunk, Base64.DEFAULT);
                                        baos.write(decoded);
                                    } catch (Exception ignored) {}
                                }
                            }
                        }
                    }
                    result.setPrintBytes(baos.toByteArray());
                    try {
                        result.setTextPreview(new String(result.getPrintBytes(), "Windows-1250"));
                    } catch (Exception e) {
                        result.setTextPreview(new String(result.getPrintBytes()));
                    }
                }
            }
            Log.d(TAG, "getReport USPEŠNO za report=" + report + ", bytes=" + (result.getPrintBytes() != null ? result.getPrintBytes().length : 0));
            return result;
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "getReport napaka: " + msg, e);
            throw e;
        }
    }

    public static SoapReportResult narediObracun(String serverUrl, String token, int vrstaObracuna, int strm, int osebaId, String reportFormat) throws Exception {
        String methodName = "narediObracun";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "NarediObracunRqTp");
        rq.addProperty("VrstaObracuna", vrstaObracuna);
        rq.addProperty("Strm", strm);
        rq.addProperty("OsebaId", osebaId);
        if (reportFormat != null && !reportFormat.isEmpty()) {
            rq.addProperty("ReportFormat", reportFormat);
        }
        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            transport.debug = true;
            callSoapTransport(transport, soapAction, envelope, methodName, "strm=" + strm);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = "SoapFault: " + fault.faultstring;
                Log.e(TAG, methodName + " SoapFault: " + faultMsg);
                Exception faultEx = new Exception(faultMsg);
                notifyError(methodName, faultMsg, faultEx);
                throw faultEx;
            }

            SoapReportResult result = new SoapReportResult();
            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("narediObracunResult")) {
                    Object o = response.getProperty("narediObracunResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else if (response.hasProperty("NarediObracunResult")) {
                    Object o = response.getProperty("NarediObracunResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else {
                    resObj = response;
                }

                if (resObj != null) {
                    String fault = getPropertyStringSafe(resObj, "fault");
                    if (fault != null) result.setFault(fault);

                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    if (resObj.hasProperty("strings")) {
                        Object strObj = resObj.getProperty("strings");
                        if (strObj instanceof SoapObject) {
                            SoapObject arrStr = (SoapObject) strObj;
                            int count = arrStr.getPropertyCount();
                            for (int i = 0; i < count; i++) {
                                String chunk = arrStr.getPropertyAsString(i);
                                if (chunk != null && !chunk.isEmpty()) {
                                    try {
                                        byte[] decoded = Base64.decode(chunk, Base64.DEFAULT);
                                        baos.write(decoded);
                                    } catch (Exception ignored) {}
                                }
                            }
                        }
                    }
                    result.setPrintBytes(baos.toByteArray());
                    try {
                        result.setTextPreview(new String(result.getPrintBytes(), "Windows-1250"));
                    } catch (Exception e) {
                        result.setTextPreview(new String(result.getPrintBytes()));
                    }
                }
            }
            Log.d(TAG, "narediObracun USPEŠNO za vrsta=" + vrstaObracuna + ", bytes=" + (result.getPrintBytes() != null ? result.getPrintBytes().length : 0));
            return result;
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "narediObracun napaka: " + msg, e);
            throw e;
        }
    }

    public static String zdruziRacune(String serverUrl, String token, int osebaId, List<Integer> racuni, String marker) throws Exception {
        String methodName = "zdruziRacune";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "ZdruziRacuneRqTp");
        rq.addProperty("OSEBA_ID", osebaId);
        if (marker != null && !marker.isEmpty()) {
            rq.addProperty("MARKER", marker);
        }

        SoapObject arrRacuni = new SoapObject(NAMESPACE, "ArrayOfInt1");
        if (racuni != null) {
            for (Integer rId : racuni) {
                arrRacuni.addProperty("int", rId);
            }
        }
        rq.addProperty("Racuni", arrRacuni);
        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            transport.debug = true;
            callSoapTransport(transport, soapAction, envelope, methodName, "marker=" + marker);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = "SoapFault: " + fault.faultstring;
                Log.e(TAG, methodName + " SoapFault: " + faultMsg);
                Exception faultEx = new Exception(faultMsg);
                notifyError(methodName, faultMsg, faultEx);
                throw faultEx;
            }

            String fault = "";
            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("zdruziRacuneResult")) {
                    Object o = response.getProperty("zdruziRacuneResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else if (response.hasProperty("ZdruziRacuneResult")) {
                    Object o = response.getProperty("ZdruziRacuneResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else {
                    resObj = response;
                }
                if (resObj != null) {
                    fault = getPropertyStringSafe(resObj, "fault");
                }
            }
            Log.d(TAG, "zdruziRacune končano, fault=" + fault);
            return fault != null ? fault : "";
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "zdruziRacune napaka: " + msg, e);
            throw e;
        }
    }

    public static List<DelovniNalogTp> getDelovniNalogi(String serverUrl, String token) throws Exception {
        String methodName = "getDelovniNalogi";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);

        try {
            HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
            transport.debug = true;
            callSoapTransport(transport, soapAction, envelope, methodName, null);

            List<DelovniNalogTp> list = new ArrayList<>();
            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                SoapObject resObj = null;
                if (response.hasProperty("getDelovniNalogiResult")) {
                    Object o = response.getProperty("getDelovniNalogiResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else if (response.hasProperty("GetDelovniNalogiResult")) {
                    Object o = response.getProperty("GetDelovniNalogiResult");
                    if (o instanceof SoapObject) resObj = (SoapObject) o;
                } else {
                    resObj = response;
                }

                if (resObj != null && resObj.hasProperty("Nalogi")) {
                    Object nalogiObj = resObj.getProperty("Nalogi");
                    if (nalogiObj instanceof SoapObject) {
                        SoapObject nalogiSoap = (SoapObject) nalogiObj;
                        int count = nalogiSoap.getPropertyCount();
                        for (int i = 0; i < count; i++) {
                            Object itemObj = nalogiSoap.getProperty(i);
                            if (itemObj instanceof SoapObject) {
                                SoapObject itemSoap = (SoapObject) itemObj;
                                DelovniNalogTp dn = new DelovniNalogTp();
                                String aiStr = getPropertyStringSafe(itemSoap, "DN_AI");
                                if (aiStr != null) {
                                    try { dn.setDnAi(Integer.parseInt(aiStr)); } catch (Exception ignored) {}
                                }
                                String idStr = getPropertyStringSafe(itemSoap, "DN_ID");
                                if (idStr != null) dn.setDnId(idStr);
                                String nazStr = getPropertyStringSafe(itemSoap, "NAZIV");
                                if (nazStr != null) dn.setNaziv(nazStr);
                                String partIdStr = getPropertyStringSafe(itemSoap, "PARTNER_ID");
                                if (partIdStr != null) {
                                    try { dn.setPartnerId(Integer.parseInt(partIdStr)); } catch (Exception ignored) {}
                                }
                                String partNazStr = getPropertyStringSafe(itemSoap, "PARTNER_NAZIV");
                                if (partNazStr != null) dn.setPartnerNaziv(partNazStr);
                                String strIdStr = getPropertyStringSafe(itemSoap, "STR_MESTO_ID");
                                if (strIdStr != null) {
                                    try { dn.setStrMestoId(Integer.parseInt(strIdStr)); } catch (Exception ignored) {}
                                }
                                String strNazStr = getPropertyStringSafe(itemSoap, "STR_MESTO_NAZIV");
                                if (strNazStr != null) dn.setStrMestoNaziv(strNazStr);
                                String firmaStr = getPropertyStringSafe(itemSoap, "FIRMA");
                                if (firmaStr != null) dn.setFirma(firmaStr);
                                list.add(dn);
                            }
                        }
                    }
                }
            }
            Log.d(TAG, "getDelovniNalogi USPEŠNO: pridobljenih " + list.size() + " delovnih nalogov.");
            return list;
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "getDelovniNalogi napaka: " + msg, e);
            throw e;
        }
    }

    public static List<HitraTipkaTp> getHitreTipke(String serverUrl, String token, int stroskovnoId) throws Exception {
        String methodName = "getHitreTipke";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("stroskovnoId", stroskovnoId);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        List<HitraTipkaTp> list = new ArrayList<>();

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "pos=" + stroskovnoId);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultMsg = "SoapFault: " + fault.faultstring;
                Exception faultEx = new Exception(faultMsg);
                notifyError(methodName, faultMsg, faultEx);
                throw faultEx;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;

                if (response.hasProperty("getHitreTipkeResult")) {
                    Object resObj = response.getProperty("getHitreTipkeResult");
                    if (resObj instanceof SoapObject) {
                        response = (SoapObject) resObj;
                    }
                }

                String faultVal = getPropertyStringSafe(response, "fault");
                if (faultVal != null && !faultVal.isEmpty()) {
                    String errorMsg = "SERVER FAULT v " + methodName + ": " + faultVal;
                    notifyError(methodName, errorMsg);
                    throw new Exception(errorMsg);
                }

                if (response.hasProperty("HITRETIPKE")) {
                    Object tipkeProperty = response.getProperty("HITRETIPKE");
                    if (tipkeProperty instanceof SoapObject) {
                        SoapObject tipkeObj = (SoapObject) tipkeProperty;
                        int count = tipkeObj.getPropertyCount();
                        for (int i = 0; i < count; i++) {
                            Object itemObj = tipkeObj.getProperty(i);
                            if (itemObj instanceof SoapObject) {
                                SoapObject itemSoap = (SoapObject) itemObj;
                                HitraTipkaTp item = parseHitraTipkaTp(itemSoap);
                                if (item != null) {
                                    list.add(item);
                                }
                            }
                        }
                    }
                }
            }

            String opis = "Klic getHitreTipke (stroskovnoId=" + stroskovnoId + ") -> pridobljeno " + list.size() + " hitrih tipk.";
            vpisKronologijeDebugL2Async(serverUrl, token, "", opis, 0, 0);

        } catch (Exception e) {
            String msg = formatServerException(e);
            String errorMsg = "getHitreTipke napaka: " + msg;
            Log.e(TAG, errorMsg, e);
            notifyError(methodName, errorMsg, e);

            throw e;
        }

        return list;
    }

    private static HitraTipkaTp parseHitraTipkaTp(SoapObject soap) {
        if (soap == null) return null;
        HitraTipkaTp item = new HitraTipkaTp();

        String tipkaIdStr = getPropertyStringSafe(soap, "TIPKA_ID");
        if (tipkaIdStr != null) {
            try { item.setTipkaId(Integer.parseInt(tipkaIdStr)); } catch (Exception ignored) {}
        }

        String nazivStr = getPropertyStringSafe(soap, "NAZIV");
        if (nazivStr != null) {
            item.setNaziv(nazivStr);
        }

        String barvaStr = getPropertyStringSafe(soap, "BARVA");
        if (barvaStr != null) {
            try { item.setBarva(Integer.parseInt(barvaStr)); } catch (Exception ignored) {}
        }

        String skupinaStr = getPropertyStringSafe(soap, "SKUPINA_ID");
        if (skupinaStr != null) {
            try { item.setSkupinaId(Integer.parseInt(skupinaStr)); } catch (Exception ignored) {}
        }

        String nivo4Str = getPropertyStringSafe(soap, "NIVO4_ID");
        if (nivo4Str != null) {
            try { item.setNivo4Id(Integer.parseInt(nivo4Str)); } catch (Exception ignored) {}
        }

        String enotaStr = getPropertyStringSafe(soap, "ENOTA_PRODAJE_ID");
        if (enotaStr == null || enotaStr.trim().isEmpty()) {
            enotaStr = getPropertyStringSafe(soap, "ENOTA_PRODAJE");
        }
        if (enotaStr != null) {
            try {
                enotaStr = enotaStr.replace(",", ".").trim();
                item.setEnotaProdaje(new BigDecimal(enotaStr));
            } catch (Exception ignored) {}
        }

        String kolStr = getPropertyStringSafe(soap, "KOLICINA");
        if (kolStr != null) {
            try { item.setKolicina(Integer.parseInt(kolStr.trim())); } catch (Exception ignored) {}
        }

        String dodatekStr = getPropertyStringSafe(soap, "DODATEK_ID");
        if (dodatekStr != null) {
            try { item.setDodatekId(Integer.parseInt(dodatekStr.trim())); } catch (Exception ignored) {}
        }

        return item;
    }

    /**
     * Preveri, ali je podani datum praznik (klic getPrazniki na SOAP strežnik).
     * Ustreza Delphi: Function TfrmKasaMobile.VrniPraznike(const pDatum:TdateTime; pObrat:Integer=0):Boolean;
     */
    public static boolean vrniPraznike(String serverUrl, String token, Date datum, int obratId) {
        String methodName = "getPrazniki";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "rq");
        if (obratId > 0) {
            rq.addProperty("OBRAT_ID", obratId);
        }
        Date dateToUse = (datum != null) ? datum : new Date();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'00:00:00", Locale.US);
        rq.addProperty("DATUM", sdf.format(dateToUse));

        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, null);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                Object resObj = getPropertyObjSafe(response, "getPraznikiResult");
                if (resObj instanceof SoapObject) {
                    response = (SoapObject) resObj;
                }
                String fault = getPropertyStringSafe(response, "Fault");
                if (fault != null && !fault.isEmpty()) {
                    return false;
                }
                Object praznikiObj = getPropertyObjSafe(response, "Prazniki");
                if (praznikiObj instanceof SoapObject) {
                    SoapObject praznikiArr = (SoapObject) praznikiObj;
                        SimpleDateFormat daySdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                        String targetDay = daySdf.format(dateToUse);

                        // Preveri, če je sam praznikiArr neposredno PraznikTp z lastnostjo DATUM
                        String singleDatum = getPropertyStringSafe(praznikiArr, "DATUM");
                        if (singleDatum != null && singleDatum.length() >= 10) {
                            if (targetDay.equals(singleDatum.substring(0, 10))) {
                                return true;
                            }
                        }

                        // Iteracija po elementih v primeru polja (ArrayOfPraznikTp)
                        for (int i = 0; i < praznikiArr.getPropertyCount(); i++) {
                            Object item = praznikiArr.getProperty(i);
                            if (item instanceof SoapObject) {
                                SoapObject pItem = (SoapObject) item;
                                String itemDatum = getPropertyStringSafe(pItem, "DATUM");
                                if (itemDatum != null && itemDatum.length() >= 10) {
                                    if (targetDay.equals(itemDatum.substring(0, 10))) {
                                        return true;
                                    }
                                }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "vrniPraznike izjema: " + e.getMessage());
        }
        return false;
    }

    private static void checkResponseFault(SoapSerializationEnvelope envelope, String methodName) throws Exception {
        if (envelope == null || envelope.bodyIn == null) {
            return;
        }

        if (envelope.bodyIn instanceof SoapFault) {
            SoapFault fault = (SoapFault) envelope.bodyIn;
            String faultText = fault.faultstring != null ? fault.faultstring : fault.toString();
            String errorMsg = "SoapFault v " + methodName + ": " + faultText;
            Exception faultEx = new Exception(errorMsg);
            notifyError(methodName, errorMsg, faultEx);
            throw faultEx;
        }

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject body = (SoapObject) envelope.bodyIn;

            if (body.hasProperty(methodName + "Result")) {
                Object res = body.getProperty(methodName + "Result");
                if (res instanceof SoapObject) {
                    body = (SoapObject) res;
                }
            }

            String faultStr = getPropertyStringSafe(body, "fault");
            if (faultStr != null && !faultStr.isEmpty()) {
                String errorMsg = "SERVER FAULT v " + methodName + ": " + faultStr;
                Exception faultEx = new Exception(errorMsg);
                notifyError(methodName, errorMsg, faultEx);
                throw faultEx;
            }
        }
    }

    private static boolean hasSoapPropertyIgnoreCase(SoapObject soap, String name) {
        if (soap == null || name == null) return false;
        if (soap.hasProperty(name)) {
            return true;
        }
        for (int i = 0; i < soap.getPropertyCount(); i++) {
            PropertyInfo info = new PropertyInfo();
            soap.getPropertyInfo(i, info);
            if (info.name != null && info.name.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private static String getPropertyStringSafe(SoapObject soap, String name) {
        if (soap == null || name == null) return null;
        if (soap.hasProperty(name)) {
            Object obj = soap.getProperty(name);
            if (obj != null && !obj.toString().equals("anyType{}")) {
                return obj.toString();
            }
        }
        for (int i = 0; i < soap.getPropertyCount(); i++) {
            PropertyInfo info = new PropertyInfo();
            soap.getPropertyInfo(i, info);
            if (info.name != null && info.name.equalsIgnoreCase(name)) {
                Object obj = soap.getProperty(i);
                if (obj != null && !obj.toString().equals("anyType{}")) {
                    return obj.toString();
                }
            }
        }
        return null;
    }

    private static Object getPropertyObjSafe(SoapObject soap, String name) {
        if (soap == null || name == null) return null;
        if (soap.hasProperty(name)) {
            Object obj = soap.getProperty(name);
            if (obj != null && !obj.toString().equals("anyType{}")) {
                return obj;
            }
        }
        for (int i = 0; i < soap.getPropertyCount(); i++) {
            PropertyInfo info = new PropertyInfo();
            soap.getPropertyInfo(i, info);
            if (info.name != null && info.name.equalsIgnoreCase(name)) {
                Object obj = soap.getProperty(i);
                if (obj != null && !obj.toString().equals("anyType{}")) {
                    return obj;
                }
            }
        }
        return null;
    }

    private static OsebaTp parseOsebaTp(SoapObject soap) {
        if (soap == null) return null;
        OsebaTp o = new OsebaTp();
        String idStr = getPropertyStringSafe(soap, "OSEBA_ID");
        if (idStr != null) {
            try { o.setOsebaId(Integer.parseInt(idStr)); } catch (Exception ignored) {}
        }
        o.setNaziv(getPropertyStringSafe(soap, "NAZIV"));
        o.setUporabniskoIme(getPropertyStringSafe(soap, "UPORABNISKO_IME"));
        o.setPin(getPropertyStringSafe(soap, "PIN"));
        o.setPrivilegiji(getPropertyStringSafe(soap, "PRIVILEGIJI"));
        o.setOddelek(getPropertyStringSafe(soap, "ODDELEK"));
        o.setKarticaId(getPropertyStringSafe(soap, "KARTICA_ID"));
        o.setKartica2Id(getPropertyStringSafe(soap, "KARTICA2_ID"));
        String pravice = getPropertyStringSafe(soap, "Pravice");
        if (pravice == null || pravice.isEmpty()) {
            pravice = getPropertyStringSafe(soap, "PRAVICE");
        }
        o.setPravice(pravice != null ? pravice : "");
        String prioStr = getPropertyStringSafe(soap, "prioriteta");
        if (prioStr == null) prioStr = getPropertyStringSafe(soap, "PRIORITETA");
        if (prioStr != null) {
            try { o.setPrioriteta(Integer.parseInt(prioStr)); } catch (Exception ignored) {}
        }
        String veljStr = getPropertyStringSafe(soap, "VELJAVNOSTPIN");
        if (veljStr != null) {
            try { o.setVeljavnostPin(Integer.parseInt(veljStr)); } catch (Exception ignored) {}
        }
        String datumStr = getPropertyStringSafe(soap, "DATUM_SPREMEMBEPIN");
        if (datumStr != null && !datumStr.trim().isEmpty()) {
            o.setDatumSpremembePin(parseSoapDateSafe(datumStr));
        }
        return o;
    }

    private static PrioritetaProjektaTp parsePrioritetaProjektaTp(SoapObject soap) {
        if (soap == null) return null;
        PrioritetaProjektaTp p = new PrioritetaProjektaTp();
        p.setCaption(getPropertyStringSafe(soap, "CAPTION"));
        String posStr = getPropertyStringSafe(soap, "POZICIJA_ID");
        if (posStr != null) {
            try { p.setPozicijaId(Integer.parseInt(posStr)); } catch (Exception ignored) {}
        }
        return p;
    }

    private static TarifaTp parseTarifaTp(SoapObject soap) {
        if (soap == null) return null;
        TarifaTp t = new TarifaTp();
        String idStr = getPropertyStringSafe(soap, "TARIFA_ID");
        if (idStr != null) {
            try { t.setTarifaId(Integer.parseInt(idStr)); } catch (Exception ignored) {}
        }
        t.setNaziv(getPropertyStringSafe(soap, "NAZIV"));
        t.setOznaka(getPropertyStringSafe(soap, "OZNAKA"));
        String metStr = getPropertyStringSafe(soap, "METODA_ID");
        if (metStr != null) {
            try { t.setMetodaId(Integer.parseInt(metStr)); } catch (Exception ignored) {}
        }
        String davekStr = getPropertyStringSafe(soap, "DAVEK_PROC");
        if (davekStr != null) {
            try { t.setDavekProc(new BigDecimal(davekStr.replace(',', '.'))); } catch (Exception ignored) {}
        }
        return t;
    }

    private static MizaTp parseMizaTp(SoapObject soap) {
        if (soap == null) return null;
        MizaTp m = new MizaTp();
        m.setNaziv(getPropertyStringSafe(soap, "NAZIV"));
        String rajStr = getPropertyStringSafe(soap, "RAJON");
        if (rajStr != null) {
            try { m.setRajon(Integer.parseInt(rajStr)); } catch (Exception ignored) {}
        }
        String zapStr = getPropertyStringSafe(soap, "ZAP");
        if (zapStr != null) {
            try { m.setZap(Integer.parseInt(zapStr)); } catch (Exception ignored) {}
        }
        return m;
    }

    private static Date parseSoapDateSafe(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) return null;
        String[] formats = new String[] {
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        };
        for (String f : formats) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(f, Locale.US);
                return sdf.parse(dateStr.trim());
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static void notifyError(String method, String errorMsg) {
        notifyError(method, errorMsg, null);
    }

    private static void notifyError(String method, String errorMsg, Throwable cause) {
        if (cause != null && isServerExceptionLogged(cause)) {
            return;
        }
        if (cause != null) {
            markExceptionAsLogged(cause);
        }
        if (errorMsg == null) errorMsg = "Neznana napaka (null)";
        final String finalMsg = errorMsg;
        // Centralni vpis SOAP / strežniških napak v kronologijo (brez rekurzije za vpisKronologije)
        // Za sistemske izjeme in SoapFault zapiše "OnNapaka SOAP ...", za poslovne validacije ("SERVER FAULT") pa "Napaka SOAP ..."
        if (!isKronologijaMethod(method)) {
            String ctx = "SOAP " + (method != null ? method : "");
            if (finalMsg.startsWith("SERVER FAULT")) {
                Globals.getInstance().vpisiNapakoKronologija(ctx, finalMsg);
            } else {
                Globals.getInstance().vpisiOnNapakaKronologija(ctx, finalMsg);
            }
        }
        if (errorListener != null) {
            postToMain(() -> errorListener.onError(method, finalMsg));
        }
    }

    public static RacunSeznamItem parseRacunSeznamItem(SoapObject soap) {
        return parseRacunSeznamItem(soap, null);
    }

    public static RacunSeznamItem parseRacunSeznamItem(SoapObject soap, String serverUrl) {
        if (soap == null) return null;
        RacunSeznamItem item = new RacunSeznamItem();

        String racunIdStr = getPropertyStringSafe(soap, "RACUN_ID");
        if (racunIdStr != null) {
            try {
                item.setRacunId(Integer.parseInt(racunIdStr.trim()));
            } catch (Exception ignored) {}
        }

        String markerStr = getPropertyStringSafe(soap, "MARKER");
        if (markerStr != null) {
            item.setMarker(markerStr);
        }

        String statusStr = getPropertyStringSafe(soap, "STATUS");
        if (statusStr != null) {
            try {
                item.setStatus(Integer.parseInt(statusStr.trim()));
            } catch (Exception ignored) {}
        }

        String kasiralStr = getPropertyStringSafe(soap, "KASIRAL");
        if (kasiralStr != null) {
            try {
                item.setKasiral(Integer.parseInt(kasiralStr.trim()));
            } catch (Exception ignored) {}
        }

        String stornoStr = getPropertyStringSafe(soap, "STORNO_RACUN_ID");
        if (stornoStr != null) {
            try {
                item.setStornoRacunId(Integer.parseInt(stornoStr.trim()));
            } catch (Exception ignored) {}
        }

        String stornoOrigStr = getPropertyStringSafe(soap, "STORNO_ORIGINAL");
        if (stornoOrigStr != null) {
            try {
                item.setStornoOriginal(Integer.parseInt(stornoOrigStr.trim()));
            } catch (Exception ignored) {}
        }

        String znesekStr = getPropertyStringSafe(soap, "ZNESEK");
        if (znesekStr != null) {
            try {
                item.setZnesek(new BigDecimal(znesekStr.replace(",", ".").trim()));
            } catch (Exception ignored) {}
        }

        boolean hasPlacanoProp = hasSoapPropertyIgnoreCase(soap, "PLACANO");
        if (hasPlacanoProp) {
            item.setPlacanoPresentInSoap(true);
            if (serverUrl != null && !serverUrl.trim().isEmpty()) {
                Globals.getInstance().updateSeznamPlacanoMode(serverUrl, Globals.SeznamPlacanoMode.SUPPORTED);
            }
            String placanoStr = getPropertyStringSafe(soap, "PLACANO");
            BigDecimal parsedPlacano = BigDecimal.ZERO;
            if (placanoStr != null && !placanoStr.trim().isEmpty()) {
                try {
                    parsedPlacano = new BigDecimal(placanoStr.replace(",", ".").trim());
                } catch (Exception ignored) {}
            }
            item.setPlacano(parsedPlacano);

            if (item.getRacunId() > 0) {
                if (item.getStatus() != null && item.getStatus() == 1
                        && parsedPlacano.compareTo(BigDecimal.ZERO) != 0) {
                    Globals.getInstance().setRacunPlacano(item.getRacunId(), parsedPlacano);
                } else {
                    Globals.getInstance().removeRacunPlacano(item.getRacunId());
                }
            }
        } else {
            item.setPlacanoPresentInSoap(false);
            if (serverUrl != null && !serverUrl.trim().isEmpty()) {
                Globals.getInstance().updateSeznamPlacanoMode(serverUrl, Globals.SeznamPlacanoMode.LEGACY);
            }
            String delniStr = getPropertyStringSafe(soap, "DELNI_ZNESEK");
            if (delniStr != null && !delniStr.trim().isEmpty()) {
                try {
                    item.setPlacano(new BigDecimal(delniStr.replace(",", ".").trim()));
                } catch (Exception ignored) {}
            }
            // V LEGACY načinu NE brišemo Globals.paidRacuniMap — vzdržujeta ga getRacuniForMize in setCurrentRacun!
        }

        String zaklenjenoStr = getPropertyStringSafe(soap, "ZAKLENJENO");
        if (zaklenjenoStr != null) {
            try {
                int z = Integer.parseInt(zaklenjenoStr.trim());
                if (z == 1) {
                    item.setIsLocked(true);
                }
            } catch (Exception ignored) {}
        }

        String datumStr = getPropertyStringSafe(soap, "DATUM");
        if (datumStr == null || datumStr.trim().isEmpty()) {
            datumStr = getPropertyStringSafe(soap, "DATUM_URA");
        }
        if (datumStr != null && !datumStr.trim().isEmpty()) {
            item.setDatum(datumStr);
        }

        String uraStr = getPropertyStringSafe(soap, "URA");
        if (uraStr == null || uraStr.trim().isEmpty()) {
            uraStr = getPropertyStringSafe(soap, "URA_PLACILA");
        }
        if (uraStr != null && !uraStr.trim().isEmpty()) {
            item.setUra(uraStr);
        }

        return item;
    }

    public static int getVerzijaOfRacglava(String serverUrl, String token, int racunId) throws Exception {
        String methodName = "getVerzijaOfRacglava";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("racunId", racunId);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);
            checkResponseFault(envelope, methodName);

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                String res = getPropertyStringSafe(response, "getVerzijaOfRacglavaResult");
                if (res != null) {
                    try { return Integer.parseInt(res); } catch (Exception ignored) {}
                }
            }
        } catch (Exception e) {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : (e != null ? e.toString() : "Neznana napaka");
            Log.e(TAG, "getVerzijaOfRacglava napaka: " + msg, e);
            throw e;
        }
        return 0;
    }

    public static RacunTp getRacun(String serverUrl, String token, int racunId) throws Exception {
        return getRacun(serverUrl, token, racunId, 0, null);
    }

    /**
     * Pridobi posamezen račun po RACUN_ID (tudi za STATUS=4 / obračunani računi za daljše obdobje maxDniNazaj).
     * Ustreza Delphi: R16K.Servis.getRacuni(rqGetRacuniWS(pRacunid, pRacunid, 0, 0, TekociStrm, 0, 0, 0, date - DatumNazajDni), token)
     */
    public static RacunTp getRacun(String serverUrl, String token, int racunId, int tocilnicaId, String odDatum) throws Exception {
        String methodName = "getRacuni";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "GetRacuniRqTp");
        // Exact alphabetical order matching .NET DataContract (STATUS omitted when 0, matching Delphi rqGetRacuniWS)
        rq.addProperty("DO_RACUN_ID", racunId);
        if (odDatum != null && !odDatum.trim().isEmpty()) {
            rq.addProperty("OD_DATUM", odDatum.trim());
        }
        rq.addProperty("OD_RACUN_ID", racunId);
        if (tocilnicaId > 0) {
            rq.addProperty("TOCILNICA_ID", tocilnicaId);
        }
        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        RacunTp racun = null;

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);
            checkResponseFault(envelope, methodName);

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("getRacuniResult")) {
                    Object resObj = response.getProperty("getRacuniResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }

                if (response.hasProperty("Racuni")) {
                    Object racuniProp = response.getProperty("Racuni");
                    if (racuniProp instanceof SoapObject) {
                        SoapObject racuniSoap = (SoapObject) racuniProp;
                        int count = racuniSoap.getPropertyCount();
                        for (int i = 0; i < count; i++) {
                            Object itemObj = racuniSoap.getProperty(i);
                            if (itemObj instanceof SoapObject) {
                                RacunTp candidate = parseRacunTp((SoapObject) itemObj);
                                if (candidate != null) {
                                    if (candidate.getRacunId() == racunId) {
                                        racun = candidate;
                                        break;
                                    } else if (racun == null) {
                                        racun = candidate;
                                    }
                                }
                            }
                        }
                    }
                }
                if (racun == null) {
                    Object rtObj = getPropertyObjSafe(response, "RacunTp");
                    if (rtObj instanceof SoapObject && ((SoapObject) rtObj).getPropertyCount() > 0) {
                        racun = parseRacunTp((SoapObject) rtObj);
                    }
                }
                if (racun == null) {
                    Object rgObj = getPropertyObjSafe(response, "RACGLAVA");
                    if (rgObj instanceof SoapObject && ((SoapObject) rgObj).getPropertyCount() > 0) {
                        racun = parseRacunTp((SoapObject) rgObj);
                    }
                }
            }

            if (racun != null) {
                racun.preracunajVsote();
                RacunTp origSnap = racun.deepCopy();
                origSnap.setOriginalObject(null);
                racun.setOriginalObject(origSnap);
                if (racun.getRacPozic() != null) {
                    for (PozicijaTp p : racun.getRacPozic()) {
                        if (p != null) {
                            PozicijaTp pSnap = p.deepCopy();
                            pSnap.setOriginalObject(null);
                            p.setOriginalObject(pSnap);
                        }
                    }
                }
                if (racun.getRacPlaci() != null) {
                    for (PlaciloTp pl : racun.getRacPlaci()) {
                        if (pl != null) {
                            PlaciloTp plSnap = pl.deepCopy();
                            plSnap.setOriginalObject(null);
                            pl.setOriginalObject(plSnap);
                        }
                    }
                }
            }

            String opis = "Klic getRacuni (RACUN_ID=" + racunId + ") -> " + (racun != null ? "Naložen račun V=" + racun.getVerzijaZapisa() + " Pozicij=" + (racun.getRacPozic() != null ? racun.getRacPozic().size() : 0) : "Ni podatkov");
            vpisKronologijeDebugL2Async(serverUrl, token, "", opis, 0, 0);

        } catch (Exception e) {
            String msg = formatServerException(e);
            Log.e(TAG, "getRacun napaka: " + msg, e);
            notifyError(methodName + " R:" + racunId, "getRacun napaka: " + msg, e);
            throw e;
        }

        return racun;
    }

    public static GetRacunRsTp setRacun(String serverUrl, String token, int mobileId, RacunTp racun) throws Exception {
        String methodName = "setRacun";
        String soapAction = NAMESPACE + "/" + methodName;

        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject racunSoap = buildSoapRacunTp(racun, 0);
        request.addProperty("racun", racunSoap);
        request.addProperty("mobileId", mobileId > 0 ? mobileId : 1);
        if (token != null && !token.isEmpty()) {
            request.addProperty("token", token);
        }

        SoapSerializationEnvelope envelope = createEnvelope(request);
        String fullEndpoint = formatEndpoint(serverUrl);
        HttpTransportSE transport = new HttpTransportSE(fullEndpoint, TIMEOUT_MS);
        transport.debug = true;

        GetRacunRsTp result = new GetRacunRsTp();

        try {
            callSoapTransport(transport, soapAction, envelope, methodName, "R:" + (racun != null ? racun.getRacunId() : 0));
            if (transport.requestDump != null) Log.d(TAG, methodName + " Request XML: " + transport.requestDump);
            if (transport.responseDump != null) Log.d(TAG, methodName + " Response XML: " + transport.responseDump);

            if (envelope.bodyIn instanceof SoapFault) {
                SoapFault fault = (SoapFault) envelope.bodyIn;
                String faultStr = fault.faultstring != null ? fault.faultstring : fault.toString();
                if (faultStr.toLowerCase().contains("verzija") || faultStr.toLowerCase().contains("version") || faultStr.toLowerCase().contains("race")) {
                    throw new VersionConflictException(racun.getRacunId(), racun.getVerzijaZapisa(), -1, faultStr);
                }
                Exception faultEx = new Exception(faultStr);
                notifyError(methodName + " R:" + racun.getRacunId(), "SoapFault: " + faultStr, faultEx);
                throw faultEx;
            }

            if (envelope.bodyIn instanceof SoapObject) {
                SoapObject response = (SoapObject) envelope.bodyIn;
                if (response.hasProperty("setRacunResult")) {
                    Object resObj = response.getProperty("setRacunResult");
                    if (resObj instanceof SoapObject) response = (SoapObject) resObj;
                }

                String faultVal = getPropertyStringSafe(response, "fault");
                String data1Val = getPropertyStringSafe(response, "data1");
                result.setFault(faultVal);
                result.setData1(data1Val);

                if (faultVal != null && !faultVal.isEmpty()) {
                    if (faultVal.toLowerCase().contains("verzija") || faultVal.toLowerCase().contains("version") || faultVal.toLowerCase().contains("race")) {
                        throw new VersionConflictException(racun.getRacunId(), racun.getVerzijaZapisa(), -1, faultVal);
                    }
                    throw new Exception("SERVER FAULT v setRacun: " + faultVal);
                }

                Object rgObj = getPropertyObjSafe(response, "RACGLAVA");
                if (rgObj instanceof SoapObject && ((SoapObject) rgObj).getPropertyCount() > 0) {
                    RacunTp returnedRacun = parseRacunTp((SoapObject) rgObj);
                    if (returnedRacun != null && returnedRacun.getRacunId() != 0) {
                        // Enotna uskladitev vrnjenega računa (ohrani RACPLACI.ZNESEK za PLACILO_ID=99, nazive in enonivojski __OriginalObject)
                        returnedRacun = Globals.getInstance().uskladiVrnjenRacun(returnedRacun, racun, true);
                        result.setRacGlava(returnedRacun);
                    }
                }
            }

            String opis = "Klic setRacun (R:" + racun.getRacunId() + ", STATUS=" + racun.getStatus() + ") -> USPEH. Nova VERZIJA=" + (result.getRacGlava() != null ? result.getRacGlava().getVerzijaZapisa() : "?");
            vpisKronologijeDebugL2Async(serverUrl, token, String.valueOf(mobileId), opis, 0, 0);

        } catch (VersionConflictException vce) {
            String opis = "Klic setRacun KONFLIKT VERZIJE: R:" + racun.getRacunId() + " " + vce.getMessage();
            Log.w(TAG, opis);
            vpisKronologijeAsync(serverUrl, token, String.valueOf(mobileId), opis, 0, 0);
            throw vce;
        } catch (Exception e) {
            String msg = formatServerException(e);
            String opis = "Klic setRacun NAPAKA: R:" + racun.getRacunId() + " " + msg;
            Log.e(TAG, opis, e);
            notifyError(methodName + " R:" + racun.getRacunId(), msg, e);
            throw e;
        }

        return result;
    }

    /**
     * Za ŽE fiskaliziran račun (F_OZNAKA_DU / F_PODPIS / F_STEVILKA_RACUNA je že določen)
     * pošlje VSE podatke (glavo + RACPOZIC + RACPLACI) popolnoma enake originalu
     * (tudi poz.__OriginalObject == poz in pl.__OriginalObject == pl),
     * spremeni pa IZKLJUČNO STATUS in STKOPIJ.
     */
    public static GetRacunRsTp setRacunStatusOnly(String serverUrl, String token, int mobileId,
                                                  RacunTp racun, int newStatus, int newStKopij) throws Exception {
        if (racun == null) throw new Exception("Racun je null");
        RacunTp base = (racun.getOriginalObject() != null) ? racun.getOriginalObject().deepCopy() : racun.deepCopy();
        base.setOriginalObject(null);
        // Zagotovi, da sta RACPOZIC in RACPLACI prisotna in 100% enaka svojemu __OriginalObject (brez diffa na detajlih!)
        if ((base.getRacPozic() == null || base.getRacPozic().isEmpty()) && racun.getRacPozic() != null) {
            List<PozicijaTp> origPoz = new ArrayList<>();
            for (PozicijaTp p : racun.getRacPozic()) {
                if (p != null) {
                    PozicijaTp src = (p.getOriginalObject() != null) ? p.getOriginalObject().deepCopy() : p.deepCopy();
                    src.setOriginalObject(null);
                    origPoz.add(src);
                }
            }
            base.setRacPozic(origPoz);
        }
        if ((base.getRacPlaci() == null || base.getRacPlaci().isEmpty()) && racun.getRacPlaci() != null) {
            List<PlaciloTp> origPl = new ArrayList<>();
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl != null) {
                    PlaciloTp src = (pl.getOriginalObject() != null) ? pl.getOriginalObject().deepCopy() : pl.deepCopy();
                    src.setOriginalObject(null);
                    origPl.add(src);
                }
            }
            base.setRacPlaci(origPl);
        }

        RacunTp updated = base.deepCopy();
        if (updated.getRacPozic() != null) {
            for (PozicijaTp p : updated.getRacPozic()) {
                if (p != null) {
                    PozicijaTp pOrig = p.deepCopy();
                    pOrig.setOriginalObject(null);
                    p.setOriginalObject(pOrig);
                }
            }
        }
        if (updated.getRacPlaci() != null) {
            for (PlaciloTp pl : updated.getRacPlaci()) {
                if (pl != null) {
                    PlaciloTp plOrig = pl.deepCopy();
                    plOrig.setOriginalObject(null);
                    pl.setOriginalObject(plOrig);
                }
            }
        }
        updated.setStatus(newStatus);
        updated.setStKopij(newStKopij);
        updated.setOriginalObject(base);
        return setRacun(serverUrl, token, mobileId, updated);
    }

    static SoapObject buildSoapRacunTp(RacunTp racun, int depth) {
        return buildSoapRacunTp(racun, depth, racun != null && racun.isRowDeleted());
    }

    private static SoapObject buildSoapRacunTp(RacunTp racun, int depth, boolean rootDeleting) {
        SoapObject soap = new SoapObject(NAMESPACE, "RacunTp");
        int racunId = racun.getRacunId();
        if (racunId == 0) racunId = -1;

        if (racun.getBlagId() != null && racun.getBlagId() != 0) {
            soap.addProperty("BLAG_ID", racun.getBlagId());
        }

        if (racun.getCrmId() != null && !racun.getCrmId().isEmpty()) {
            soap.addProperty("CRM_ID", racun.getCrmId());
        }

        // DATUM: yyyy-MM-ddT00:00:00Z (lokalni datum naprave)
        String datumStr = racun.getDatum();
        if (datumStr == null || datumStr.trim().isEmpty()) {
            SimpleDateFormat sdfDate = new SimpleDateFormat("yyyy-MM-dd'T'00:00:00'Z'", Locale.US);
            datumStr = sdfDate.format(new Date());
        }
        soap.addProperty("DATUM", datumStr);

        if (racun.getDnId() != null && !racun.getDnId().isEmpty()) {
            soap.addProperty("DN_ID", racun.getDnId());
        }

        // Todo.md: Update FISKALIZACIJA je samo za FISKALIZACIJA=1 drugače je null.
        if (racun.getFiskalizacija() != null && racun.getFiskalizacija() == 1) {
            soap.addProperty("FISKALIZACIJA", 1);
        }
        if (racun.getfOznakaDu() != null && !racun.getfOznakaDu().isEmpty()) {
            soap.addProperty("F_OZNAKA_DU", racun.getfOznakaDu());
        }
        if (racun.getfPodpis() != null && !racun.getfPodpis().isEmpty()) {
            soap.addProperty("F_PODPIS", racun.getfPodpis());
        }

        int fPoslovniProstorId = (racun.getfPoslovniProstorId() != null && racun.getfPoslovniProstorId() > 0)
                ? racun.getfPoslovniProstorId()
                : (Globals.getInstance().getfPoslovniProstorId() != null && Globals.getInstance().getfPoslovniProstorId() > 0 ? Globals.getInstance().getfPoslovniProstorId() : 0);
        soap.addProperty("F_POSLOVNI_PROSTOR_ID", fPoslovniProstorId);

        int tipkePosIdVal = Globals.getInstance().getTipkePosId();
        int fPosId = (racun.getfPosId() != null && racun.getfPosId() > 0 && (tipkePosIdVal <= 0 || racun.getfPosId() != tipkePosIdVal || racun.getfPosId() == Globals.getInstance().getfPosId()))
                ? racun.getfPosId()
                : (Globals.getInstance().getfPosId() != null && Globals.getInstance().getfPosId() > 0 ? Globals.getInstance().getfPosId() : 0);
        soap.addProperty("F_POS_ID", fPosId);

        if (racun.getfPrintKoda() != null && !racun.getfPrintKoda().isEmpty()) {
            soap.addProperty("F_PRINT_KODA", racun.getfPrintKoda());
        }
        if (racun.getfPrintVrsta() != null && !racun.getfPrintVrsta().isEmpty()) {
            soap.addProperty("F_PRINT_VRSTA", racun.getfPrintVrsta());
        }
        if (racun.getfStevilkaRacuna() != null && racun.getfStevilkaRacuna() != 0) {
            soap.addProperty("F_STEVILKA_RACUNA", racun.getfStevilkaRacuna());
        }

        int kasiral = (racun.getKasiral() != null && racun.getKasiral() > 0) ? racun.getKasiral() : Globals.getInstance().getTekocaOsebaId();
        soap.addProperty("KASIRAL", kasiral);

        if (racun.getLojalnostId() != null && racun.getLojalnostId() != 0) {
            soap.addProperty("LOJALNOST_ID", racun.getLojalnostId());
        }

        if (racun.getMarker() != null && !racun.getMarker().isEmpty()) {
            soap.addProperty("MARKER", racun.getMarker());
        }

        // PLACANO
        soap.addProperty("PLACANO", racun.getPlacano() != null ? racun.getPlacano().toPlainString() : "0.00");

        // RACPLACI - pred RACPOZIC po WSDL shemi
        // Skladno z Delphi DataGisOrder.pas:3695 (SetLength(mojaplacila, ...)) mora biti na rootu in ob brisanju
        // RACPLACI vedno inicializiran (tudi kot prazen <RACPLACI />), sicer C# strežnik vrže NullReferenceException (GS0008).
        boolean hasRacPlaci = racun.getRacPlaci() != null && !racun.getRacPlaci().isEmpty();
        if (hasRacPlaci || depth == 0 || racun.isRowDeleted() || rootDeleting) {
            SoapObject racPlaciSoap = new SoapObject(NAMESPACE, "ArrayOfPlaciloTp");
            if (hasRacPlaci) {
                int negPlId = -1;
                for (int i = 0; i < racun.getRacPlaci().size(); i++) {
                    PlaciloTp pl = racun.getRacPlaci().get(i);
                    if (pl != null) {
                        int defaultPlId = (pl.getPozicijaId() != 0) ? pl.getPozicijaId() : (negPlId--);
                        racPlaciSoap.addProperty("PlaciloTp", buildSoapPlaciloTp(pl, racun, racunId, defaultPlId, depth));
                    }
                }
            }
            requestPropertySafe(soap, "RACPLACI", racPlaciSoap);
        }

        // RACPOZIC - po RACPLACI in pred RACUN_ID po WSDL shemi
        // Skladno z Delphi DataGisOrder.pas:3505 (SetLength(mojepozicije, ...)) mora biti RACPOZIC inicializiran
        // tudi, ko je prazen (<RACPOZIC />), razen pri status-only posodobitvi že fiskaliziranega računa brez naloženih postavk.
        boolean includePozOrig = racun.isZeFiskaliziran();
        boolean hasRacPozic = racun.getRacPozic() != null && !racun.getRacPozic().isEmpty();
        if (hasRacPozic || racun.isRowDeleted() || rootDeleting || (depth == 0 && !racun.isZeFiskaliziran())) {
            SoapObject racPozicSoap = new SoapObject(NAMESPACE, "ArrayOfPozicijaTp");
            if (hasRacPozic) {
                int negIdx = -1;
                for (int i = 0; i < racun.getRacPozic().size(); i++) {
                    PozicijaTp poz = racun.getRacPozic().get(i);
                    if (poz != null) {
                        int defaultPozId = (poz.getPozicijaId() != 0) ? poz.getPozicijaId() : (negIdx--);
                        racPozicSoap.addProperty("PozicijaTp", buildSoapPozicijaTp(poz, racunId, defaultPozId, depth, includePozOrig));
                    }
                }
            }
            requestPropertySafe(soap, "RACPOZIC", racPozicSoap);
        }

        soap.addProperty("RACUN_ID", racunId);
        soap.addProperty("RowDeleted", racun.isRowDeleted());

        int status = racun.getStatus();
        if (status <= 0) status = 1;
        soap.addProperty("STATUS", status);

        int stKopij = racun.getStKopij() != null ? racun.getStKopij() : 0;
        soap.addProperty("STKOPIJ", stKopij);

        if (racun.getStornoOriginal() != null && racun.getStornoOriginal() != 0) {
            soap.addProperty("STORNO_ORIGINAL", racun.getStornoOriginal());
        }
        if (racun.getStornoOsebaId() != null && racun.getStornoOsebaId() != 0) {
            soap.addProperty("STORNO_OSEBA_ID", racun.getStornoOsebaId());
        }
        if (racun.getStornoRacunId() != null && racun.getStornoRacunId() != 0) {
            soap.addProperty("STORNO_RACUN_ID", racun.getStornoRacunId());
        }

        int stPogrinjkov = (racun.getStPogrinjkov() != null && racun.getStPogrinjkov() > 0) ? racun.getStPogrinjkov() : 1;
        soap.addProperty("STPOGRINJKOV", stPogrinjkov);

        if (racun.getTip() != null && racun.getTip() > 0) {
            soap.addProperty("TIP", racun.getTip());
        }

        int tipRacuna = (racun.getTipRacuna() != null && racun.getTipRacuna() > 0) ? racun.getTipRacuna() : 1;
        soap.addProperty("TIP_RACUNA", tipRacuna);

        int tocilnicaId = (racun.getTocilnicaId() != null && racun.getTocilnicaId() > 0)
                ? racun.getTocilnicaId()
                : (Globals.getInstance().getTocilnicaId() != null && Globals.getInstance().getTocilnicaId() > 0 ? Globals.getInstance().getTocilnicaId() : 0);
        soap.addProperty("TOCILNICA_ID", tocilnicaId);

        // URA: 1899-12-30THH:mm:ssZ (lokalni čas naprave, enako kot Kronologija)
        String uraStr = racun.getUra();
        if (uraStr == null || uraStr.trim().isEmpty()) {
            SimpleDateFormat sdfTime = new SimpleDateFormat("'1899-12-30T'HH:mm:ss'Z'", Locale.US);
            uraStr = sdfTime.format(new Date());
        }
        soap.addProperty("URA", uraStr);

        // URA_PLACILA: 1899-12-30THH:mm:ssZ (lokalni čas ob plačilu)
        if (racun.getUraPlacila() != null && !racun.getUraPlacila().isEmpty()) {
            soap.addProperty("URA_PLACILA", racun.getUraPlacila());
        } else if (racun.getPlacano() != null && racun.getPlacano().compareTo(BigDecimal.ZERO) > 0) {
            SimpleDateFormat sdfUraPlacila = new SimpleDateFormat("'1899-12-30T'HH:mm:ss'Z'", Locale.US);
            soap.addProperty("URA_PLACILA", sdfUraPlacila.format(new Date()));
        }

        if (racun.getUrejamStorno() != null) {
            soap.addProperty("UREJAMSTORNO", racun.getUrejamStorno());
        }

        soap.addProperty("VERZIJA_ZAPISA", racun.getVerzijaZapisa());

        if (racun.getvStatus() != null && racun.getvStatus() > 0) {
            soap.addProperty("V_STATUS", racun.getvStatus());
        }

        soap.addProperty("ZNESEK", racun.getZnesek() != null ? racun.getZnesek().toPlainString() : "0.00");

        // Vgnezdena zgodovina __OriginalObject (do 3 stopnje) - po ZNESEK po WSDL shemi
        if (depth < 3 && racun.getOriginalObject() != null) {
            soap.addProperty("__OriginalObject", buildSoapRacunTp(racun.getOriginalObject(), depth + 1, rootDeleting));
        }

        if (racun.getStornoRazlogId() != null && racun.getStornoRazlogId() != 0) {
            soap.addProperty("STORNO_RAZLOG_ID", racun.getStornoRazlogId());
        }
        if (racun.getLokator() != null && !racun.getLokator().isEmpty()) {
            soap.addProperty("LOKATOR", racun.getLokator());
        }
        if (racun.getAkcijaId() != null && racun.getAkcijaId() != 0) {
            soap.addProperty("AKCIJA_ID", racun.getAkcijaId());
        }
        if (racun.getTipAkcije() != null && racun.getTipAkcije() != 0) {
            soap.addProperty("TIP_AKCIJE", racun.getTipAkcije());
        }
        if (racun.getKuponId() != null && !racun.getKuponId().isEmpty()) {
            soap.addProperty("KUPON_ID", racun.getKuponId());
        }
        boolean hasOpombaNow = racun.getOpomba() != null && !racun.getOpomba().isEmpty();
        boolean hadOpombaOrig = racun.getOriginalObject() != null
                && racun.getOriginalObject().getOpomba() != null
                && !racun.getOriginalObject().getOpomba().isEmpty();
        if (hasOpombaNow || hadOpombaOrig) {
            soap.addProperty("OPOMBA", racun.getOpomba() != null ? racun.getOpomba() : "");
        }
        if (racun.getPartnerId() != null && racun.getPartnerId() > 0) {
            soap.addProperty("PARTNER_ID", racun.getPartnerId());
        }

        return soap;
    }

    private static void requestPropertySafe(SoapObject parent, String name, Object val) {
        if (parent != null && name != null && val != null) {
            parent.addProperty(name, val);
        }
    }

    private static SoapObject buildSoapPozicijaTp(PozicijaTp poz, int parentRacunId, int defaultPozId, int depth, boolean includeOriginalObject) {
        SoapObject soap = new SoapObject(NAMESPACE, "PozicijaTp");

        int pozId = poz.getPozicijaId() != 0 ? poz.getPozicijaId() : defaultPozId;
        soap.addProperty("POZICIJA_ID", pozId);

        int rId = poz.getRacunId() != 0 ? poz.getRacunId() : parentRacunId;
        if (rId == 0) rId = -1;
        soap.addProperty("RACUN_ID", rId);
        soap.addProperty("VERZIJA_ZAPISA", poz.getVerzijaZapisa());

        int cenikId = (poz.getCenikId() != null && poz.getCenikId() > 0) ? poz.getCenikId() : 11246;
        soap.addProperty("CENIK_ID", cenikId);

        int nivo4Id = poz.getNivo4Id() != null ? poz.getNivo4Id() : 0;
        if (nivo4Id <= 0 && poz.getNaziv() != null) {
            String n = poz.getNaziv().trim().toUpperCase(Locale.ROOT);
            if (Globals.getInstance().hasCachedCenik()) {
                for (CenikListAdapter.CenikItem ci : Globals.getInstance().getCachedCenik()) {
                    if (ci.naziv != null && (ci.naziv.trim().equalsIgnoreCase(n) || ci.naziv.toUpperCase(Locale.ROOT).contains(n) || n.contains(ci.naziv.toUpperCase(Locale.ROOT)))) {
                        nivo4Id = ci.nivo4Id;
                        if (ci.tarifaId > 0 && (poz.getTarifaId() == null || poz.getTarifaId() == 0)) {
                            poz.setTarifaId(ci.tarifaId);
                        }
                        if (ci.davekProc > 0 && poz.getStopnjaDavka() <= 0) {
                            poz.setStopnjaDavka(ci.davekProc);
                        }
                        break;
                    }
                }
            }
            if (nivo4Id <= 0) {
                if (n.contains("COCA COLA")) nivo4Id = 1001;
                else if (n.contains("KAVA")) nivo4Id = 1002;
                else if (n.contains("LAŠKO") || n.contains("LASKO")) nivo4Id = 1003;
                else if (n.contains("RAMSTEK")) nivo4Id = 1004;
                else if (n.contains("VRAČILO") || n.contains("VRACILO")) nivo4Id = 1005;
                else if (n.contains("VB7")) nivo4Id = 2933;
                else if (n.contains("WHISKY")) nivo4Id = 3744;
                else if (poz.getCena() != null && poz.getCena().compareTo(new BigDecimal("23.00")) == 0) nivo4Id = 315100008;
                else nivo4Id = 315100008; // Delphi fallback test item
            }
            poz.setNivo4Id(nivo4Id);
        }
        if (nivo4Id <= 0) nivo4Id = 315100008;
        soap.addProperty("NIVO4_ID", nivo4Id);

        int mobileIdDef = Globals.getInstance().getMobileId() > 0 ? Globals.getInstance().getMobileId() : 1;
        int tipkePosId = Globals.getInstance().getTipkePosId();
        int fPosIdVal = Globals.getInstance().getfPosId() != null && Globals.getInstance().getfPosId() > 0 ? Globals.getInstance().getfPosId() : 0;
        int posId = (poz.getPosId() != null && poz.getPosId() > 0 && (tipkePosId <= 0 || poz.getPosId() != tipkePosId || poz.getPosId() == fPosIdVal))
                ? poz.getPosId()
                : (mobileIdDef > 0 ? mobileIdDef : 1);
        soap.addProperty("POS_ID", posId);

        int natakarId = (poz.getNatakarId() != null && poz.getNatakarId() > 0) ? poz.getNatakarId() : Globals.getInstance().getTekocaOsebaId();
        soap.addProperty("NATAKAR_ID", natakarId);

        int tocilnicaId = (poz.getTocilnicaId() != null && poz.getTocilnicaId() > 0) ? poz.getTocilnicaId() : 0;
        soap.addProperty("TOCILNICA_ID", tocilnicaId);

        int kuhinjaId = (poz.getKuhinjaId() != null && poz.getKuhinjaId() > 0) ? poz.getKuhinjaId() : 512600;
        soap.addProperty("KUHINJA_ID", kuhinjaId);

        int izvorStrmId = (poz.getIzvorStrmId() != null && poz.getIzvorStrmId() > 0) ? poz.getIzvorStrmId() : 0;
        soap.addProperty("IZVOR_STRM_ID", izvorStrmId);

        int izvorPrihodekId = (poz.getIzvorPrihodekId() != null && poz.getIzvorPrihodekId() > 0) ? poz.getIzvorPrihodekId() : 0;
        soap.addProperty("IZVOR_PRIHODEK_ID", izvorPrihodekId);

        int tarifaId = (poz.getTarifaId() != null && poz.getTarifaId() > 0) ? poz.getTarifaId() : 40;
        soap.addProperty("TARIFA_ID", tarifaId);

        // _NeNarocaj: v Delphi referenci je true na root pozicijah; če je PRINTAMSTORNONAROCILA=D in pozicija brisana, pošlji false
        boolean neNarocajOut = poz.isNeNarocaj();
        if (poz.isRowDeleted() && Globals.getInstance().isPrintamStornoNarocila()) {
            neNarocajOut = false;
        }
        soap.addProperty("_NeNarocaj", neNarocajOut);
        soap.addProperty("RowDeleted", poz.isRowDeleted());

        if (poz.getBonId() != null && !poz.getBonId().isEmpty()) {
            soap.addProperty("BON_ID", poz.getBonId());
        }
        if (poz.getHod() != null && !poz.getHod().isEmpty()) {
            soap.addProperty("HOD", poz.getHod());
        }

        soap.addProperty("ENOTA_PRODAJE_ID", poz.getEnotaProdajeId() != null ? poz.getEnotaProdajeId().toPlainString() : "1");
        soap.addProperty("STATUS", poz.getStatus() != null ? poz.getStatus().toPlainString() : "0");
        soap.addProperty("KOLICINA", String.format(Locale.US, "%.4f", poz.getKolicina()));
        soap.addProperty("CENA", poz.getCena() != null ? poz.getCena().toPlainString() : "0.00");
        soap.addProperty("CENA_NABAVNA", poz.getCenaNabavna() != null ? poz.getCenaNabavna().toPlainString() : "0");

        double stopnja = poz.getStopnjaDavka();
        if (stopnja <= 0) {
            stopnja = 26.5;
        }
        soap.addProperty("STOPNJA_DAVKA", String.format(Locale.US, "%.2f", stopnja));

        soap.addProperty("ZNESEK", poz.getZnesek() != null ? poz.getZnesek().toPlainString() : "0.00");
        soap.addProperty("ZNESEK_DAVKA", poz.getZnesekDavka() != null ? poz.getZnesekDavka().toPlainString() : "0.00");

        if (poz.getZnesekPopust() != null && poz.getZnesekPopust().compareTo(BigDecimal.ZERO) != 0) {
            soap.addProperty("ZNESEK_POPUST", poz.getZnesekPopust().toPlainString());
        }

        soap.addProperty("LOJALNOST_POPUST", poz.getLojalnostPopust() != null ? poz.getLojalnostPopust().toPlainString() : "0");
        soap.addProperty("ZNESEK_LOJALNOST", poz.getZnesekLojalnost() != null ? poz.getZnesekLojalnost().toPlainString() : "0");

        soap.addProperty("PAKET_KOL", poz.getPaketKol() != null ? poz.getPaketKol().toPlainString() : "1");
        soap.addProperty("PAKET_NIVO4_ID", poz.getPaketNivo4Id() != null ? poz.getPaketNivo4Id() : 0);

        if (poz.getPaketDistinct() != null && poz.getPaketDistinct() != 0) {
            soap.addProperty("PAKET_DISTINCT", poz.getPaketDistinct());
        }
        soap.addProperty("STATUS_POZ", poz.getStatusPoz() != null ? poz.getStatusPoz() : 0);

        if (poz.getNarociloPoslano() != null && poz.getNarociloPoslano() != 0) {
            soap.addProperty("NAROCILO_POSLANO", poz.getNarociloPoslano());
        }
        if (poz.getDodatniOpis() != null && !poz.getDodatniOpis().isEmpty()) {
            soap.addProperty("DODATNI_OPIS", poz.getDodatniOpis().length() > 240 ? poz.getDodatniOpis().substring(0, 240) : poz.getDodatniOpis());
        }

        // Za že fiskalizirane račune (F_OZNAKA_DU != null) strežnik primerja PozicijaTp proti __OriginalObject
        // (če je __OriginalObject null, javi "F_OZNAKA_DU: detail POZIC:...").
        if (includeOriginalObject && depth == 0 && poz.getOriginalObject() != null) {
            soap.addProperty("__OriginalObject", buildSoapPozicijaTp(poz.getOriginalObject(), parentRacunId, defaultPozId, depth + 1, false));
        }

        return soap;
    }

    private static SoapObject buildSoapPlaciloTp(PlaciloTp pl, RacunTp parentRacun, int parentRacunId, int defaultPlId, int depth) {
        SoapObject soap = new SoapObject(NAMESPACE, "PlaciloTp");

        int placiloId = pl.getPlaciloId();
        if (placiloId <= 0 && pl.getVrstaReklame() != null && pl.getVrstaReklame() > 0) {
            placiloId = pl.getVrstaReklame();
        }
        if (placiloId <= 0) {
            placiloId = 1;
        }

        // Strogo zaporedje elementov po WSDL shemi PlaciloTp (RosKasa_ceniki_wsdl.wsdl:1138-1178):
        // 1. AKCIJA_ID
        if (pl.getAkcijaId() != null && pl.getAkcijaId() != 0) {
            soap.addProperty("AKCIJA_ID", pl.getAkcijaId());
        }

        // 2. A_VRSTA_STROSKA (Worldline SixTap WPI_SESSION_ID)
        if (pl.getWpiSessionId() != null && !pl.getWpiSessionId().trim().isEmpty()) {
            soap.addProperty("A_VRSTA_STROSKA", pl.getWpiSessionId().trim());
        }

        // 3. BON_ID (npr. 'POPUST' za metodo 26 ali šifra darilnega bona)
        if (pl.getBonId() != null && !pl.getBonId().trim().isEmpty()) {
            soap.addProperty("BON_ID", pl.getBonId().trim());
        }

        // 4. DATUM: yyyy-MM-ddT00:00:00Z (lokalni datum naprave)
        SimpleDateFormat sdfDate = new SimpleDateFormat("yyyy-MM-dd'T'00:00:00'Z'", Locale.US);
        soap.addProperty("DATUM", sdfDate.format(new Date()));

        // 5. DAVCNAST (v WSDL neposredno za DATUM in pred DELNI_ZNESEK)
        if (pl.getDavcnaSt() != null && !pl.getDavcnaSt().trim().isEmpty()) {
            soap.addProperty("DAVCNAST", pl.getDavcnaSt().trim());
        }

        // 6. DELNI_ZNESEK (Za Popust 99 je DELNI_ZNESEK vedno 0, za ostala plačila pa znesek plačila)
        BigDecimal delniZn = (placiloId == 99)
                ? BigDecimal.ZERO
                : (pl.getDelniZnesek() != null && pl.getDelniZnesek().compareTo(BigDecimal.ZERO) != 0
                    ? pl.getDelniZnesek()
                    : (pl.getZnesek() != null ? pl.getZnesek() : BigDecimal.ZERO));
        soap.addProperty("DELNI_ZNESEK", delniZn.toPlainString());

        // 7. GOST_PRIJAVA_ID
        int prijavaId = pl.getGostPrijavaId() != null ? pl.getGostPrijavaId() : 0;
        soap.addProperty("GOST_PRIJAVA_ID", prijavaId);

        // 8. KUPEC_ID
        int kupecId = pl.getKupecId() != null ? pl.getKupecId() : 0;
        soap.addProperty("KUPEC_ID", kupecId);

        // 9. KUPON_ID (neposredno za KUPEC_ID in pred M_REF)
        if (pl.getKuponId() != null && !pl.getKuponId().trim().isEmpty()) {
            soap.addProperty("KUPON_ID", pl.getKuponId().trim());
        }

        // 10. M_REF (pred NASLOV_PARTNER, NAZIV_PARTNER, PARTNER_ID)
        if (pl.getMRef() != null && !pl.getMRef().trim().isEmpty()) {
            soap.addProperty("M_REF", pl.getMRef().trim());
        }

        // 11..13. NASLOV_PARTNER, NAZIV_PARTNER, PARTNER_ID
        if (pl.getNaslovPartner() != null && !pl.getNaslovPartner().trim().isEmpty()) {
            soap.addProperty("NASLOV_PARTNER", pl.getNaslovPartner().trim());
        }
        if (pl.getNazivPartner() != null && !pl.getNazivPartner().trim().isEmpty()) {
            soap.addProperty("NAZIV_PARTNER", pl.getNazivPartner().trim());
        }
        if (pl.getPartnerId() != null && pl.getPartnerId() != 0) {
            soap.addProperty("PARTNER_ID", pl.getPartnerId());
        }

        // 14. PLACILO_ID
        soap.addProperty("PLACILO_ID", placiloId);

        // 15. POZICIJA_ID
        int pozId = pl.getPozicijaId() != 0 ? pl.getPozicijaId() : defaultPlId;
        soap.addProperty("POZICIJA_ID", pozId);

        // 16. RACUN_ID
        int rId = pl.getRacunId() != 0 ? pl.getRacunId() : parentRacunId;
        if (rId == 0) rId = -1;
        soap.addProperty("RACUN_ID", rId);

        // 17. RowDeleted
        soap.addProperty("RowDeleted", pl.isRowDeleted());

        // 18. STATUS
        soap.addProperty("STATUS", pl.getStatus() != null ? pl.getStatus().toPlainString() : "0");

        // 19. ST_NAROCILNICE (ST_KARTICE se NE polni v RACPLACI)
        String stNaroc = (pl.getStNarocilnice() != null && !pl.getStNarocilnice().trim().isEmpty())
                ? pl.getStNarocilnice().trim()
                : "0";
        soap.addProperty("ST_NAROCILNICE", stNaroc);

        // 20. TOCILNICA_ID
        int tocilnicaId = (pl.getTocilnicaId() != null && pl.getTocilnicaId() > 0)
                ? pl.getTocilnicaId()
                : (Globals.getInstance().getTocilnicaId() != null && Globals.getInstance().getTocilnicaId() > 0 ? Globals.getInstance().getTocilnicaId() : 0);
        soap.addProperty("TOCILNICA_ID", tocilnicaId);

        // 21..22. URA in URA_PLACILA: 1899-12-30THH:mm:ssZ (lokalni čas naprave)
        SimpleDateFormat sdfUra = new SimpleDateFormat("'1899-12-30T'HH:mm:ss'Z'", Locale.US);
        String uraNow = sdfUra.format(new Date());
        soap.addProperty("URA", uraNow);
        soap.addProperty("URA_PLACILA", uraNow);

        // 23. VALUTA_ID
        if (pl.getValutaId() != null && pl.getValutaId() != 0) {
            soap.addProperty("VALUTA_ID", pl.getValutaId());
        }

        // 24. VERZIJA_ZAPISA
        soap.addProperty("VERZIJA_ZAPISA", pl.getVerzijaZapisa());

        // 25. VRSTA_REKLAME
        if (pl.getVrstaReklame() != null && pl.getVrstaReklame() != 0) {
            soap.addProperty("VRSTA_REKLAME", pl.getVrstaReklame());
        }

        // 26. ZNESEK: pri PLACILO_ID == 99 (ročni Popust 99, akcijski popust kupon TIP 3, metoda 26)
        // se v RACPLACI.ZNESEK vedno zapiše znesek popusta (zaokrožen na 2 decimalki).
        // Če bi bil pl.getZnesek() ob ponovnem setRacun klicu 0 (npr. če ga prejšnji odgovor ni vrnil),
        // ga varno rekonstruiramo iz vsote ZNESEK_POPUST na postavkah računa.
        if (placiloId == 99) {
            BigDecimal zn99 = pl.getZnesek();
            if ((zn99 == null || zn99.compareTo(BigDecimal.ZERO) == 0) && parentRacun != null) {
                int st99 = 0;
                if (parentRacun.getRacPlaci() != null) {
                    for (PlaciloTp cand : parentRacun.getRacPlaci()) {
                        if (cand != null && !cand.isRowDeleted() && cand.getPlaciloId() == 99) {
                            st99++;
                        }
                    }
                }
                if (st99 == 1) {
                    BigDecimal sumPop = Globals.getInstance().popust99NaRacunuZnesek(parentRacun);
                    if (sumPop.compareTo(BigDecimal.ZERO) > 0) {
                        zn99 = sumPop;
                        pl.setZnesek(zn99.setScale(2, java.math.RoundingMode.HALF_UP));
                    }
                }
            }
            if (zn99 != null && zn99.compareTo(BigDecimal.ZERO) != 0) {
                soap.addProperty("ZNESEK", zn99.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
            }
        }

        // 27. __OriginalObject (v WSDL neposredno za ZNESEK in pred HIS_CENIK_AI ter NAPITNINA)
        if (depth < 3 && pl.getOriginalObject() != null) {
            soap.addProperty("__OriginalObject", buildSoapPlaciloTp(pl.getOriginalObject(), parentRacun, parentRacunId, defaultPlId, depth + 1));
        }

        // 28. HIS_CENIK_AI (v WSDL za __OriginalObject)
        if (pl.getHisCenikAi() != null && pl.getHisCenikAi() > 0) {
            soap.addProperty("HIS_CENIK_AI", pl.getHisCenikAi());
        }

        // 29. NAPITNINA (v WSDL zadnje polje za HIS_CENIK_AI in STNAROC)
        if (pl.getNapitnina() != null && pl.getNapitnina().compareTo(BigDecimal.ZERO) > 0) {
            soap.addProperty("NAPITNINA", pl.getNapitnina().toPlainString());
        }

        return soap;
    }

    public static RacunTp parseRacunTp(SoapObject soap) {
        if (soap == null) return null;
        RacunTp racun = new RacunTp();

        String racunIdStr = getPropertyStringSafe(soap, "RACUN_ID");
        if (racunIdStr != null) {
            try { racun.setRacunId(Integer.parseInt(racunIdStr)); } catch (Exception ignored) {}
        }

        String verzijaStr = getPropertyStringSafe(soap, "VERZIJA_ZAPISA");
        if (verzijaStr != null) {
            try { racun.setVerzijaZapisa(Integer.parseInt(verzijaStr)); } catch (Exception ignored) {}
        }

        String statusStr = getPropertyStringSafe(soap, "STATUS");
        if (statusStr != null) {
            try { racun.setStatus(Integer.parseInt(statusStr)); } catch (Exception ignored) {}
        }

        String bkartaStr = getPropertyStringSafe(soap, "BKARTA_ID");
        if (bkartaStr != null) racun.setBkartaId(bkartaStr.trim());

        String markerStr = getPropertyStringSafe(soap, "MARKER");
        if (markerStr != null) racun.setMarker(markerStr);

        String znesekStr = getPropertyStringSafe(soap, "ZNESEK");
        if (znesekStr != null) {
            try {
                znesekStr = znesekStr.replace(",", ".").trim();
                racun.setZnesek(new BigDecimal(znesekStr));
            } catch (Exception ignored) {}
        }

        String placanoStr = getPropertyStringSafe(soap, "PLACANO");
        if (placanoStr != null) {
            try {
                placanoStr = placanoStr.replace(",", ".").trim();
                racun.setPlacano(new BigDecimal(placanoStr));
            } catch (Exception ignored) {}
        }

        String kasiralStr = getPropertyStringSafe(soap, "KASIRAL");
        if (kasiralStr != null) {
            try { racun.setKasiral(Integer.parseInt(kasiralStr)); } catch (Exception ignored) {}
        }

        String fPosStr = getPropertyStringSafe(soap, "F_POS_ID");
        if (fPosStr != null) {
            try { racun.setfPosId(Integer.parseInt(fPosStr)); } catch (Exception ignored) {}
        }

        String fPosProstorStr = getPropertyStringSafe(soap, "F_POSLOVNI_PROSTOR_ID");
        if (fPosProstorStr != null) {
            try { racun.setfPoslovniProstorId(Integer.parseInt(fPosProstorStr)); } catch (Exception ignored) {}
        }

        String tocilnicaStr = getPropertyStringSafe(soap, "TOCILNICA_ID");
        if (tocilnicaStr != null) {
            try { racun.setTocilnicaId(Integer.parseInt(tocilnicaStr)); } catch (Exception ignored) {}
        }

        String fStevilkaStr = getPropertyStringSafe(soap, "F_STEVILKA_RACUNA");
        if (fStevilkaStr != null) {
            try { racun.setfStevilkaRacuna(Integer.parseInt(fStevilkaStr)); } catch (Exception ignored) {}
        }

        racun.setfOznakaDu(getPropertyStringSafe(soap, "F_OZNAKA_DU"));
        racun.setfPodpis(getPropertyStringSafe(soap, "F_PODPIS"));
        racun.setDatum(getPropertyStringSafe(soap, "DATUM"));
        racun.setUra(getPropertyStringSafe(soap, "URA"));
        racun.setUraPlacila(getPropertyStringSafe(soap, "URA_PLACILA"));
        racun.setOpomba(getPropertyStringSafe(soap, "OPOMBA"));
        String dnStr = getPropertyStringSafe(soap, "DN_ID");
        if (dnStr != null) racun.setDnId(dnStr);

        String partIdStr = getPropertyStringSafe(soap, "PARTNER_ID");
        if (partIdStr != null) {
            try { racun.setPartnerId(Integer.parseInt(partIdStr)); } catch (Exception ignored) {}
        }

        String fiskStr = getPropertyStringSafe(soap, "FISKALIZACIJA");
        if (fiskStr != null) {
            try { racun.setFiskalizacija(Integer.parseInt(fiskStr)); } catch (Exception ignored) {}
        }

        String stKopijStr = getPropertyStringSafe(soap, "STKOPIJ");
        if (stKopijStr != null) {
            try { racun.setStKopij(Integer.parseInt(stKopijStr)); } catch (Exception ignored) {}
        }

        String stornoOrigStr = getPropertyStringSafe(soap, "STORNO_ORIGINAL");
        if (stornoOrigStr != null) {
            try { racun.setStornoOriginal(Integer.parseInt(stornoOrigStr)); } catch (Exception ignored) {}
        }

        String stornoRacIdStr = getPropertyStringSafe(soap, "STORNO_RACUN_ID");
        if (stornoRacIdStr != null) {
            try { racun.setStornoRacunId(Integer.parseInt(stornoRacIdStr)); } catch (Exception ignored) {}
        }

        String stornoOsebaStr = getPropertyStringSafe(soap, "STORNO_OSEBA_ID");
        if (stornoOsebaStr != null) {
            try { racun.setStornoOsebaId(Integer.parseInt(stornoOsebaStr)); } catch (Exception ignored) {}
        }

        String stornoRazlogStr = getPropertyStringSafe(soap, "STORNO_RAZLOG_ID");
        if (stornoRazlogStr != null) {
            try { racun.setStornoRazlogId(Integer.parseInt(stornoRazlogStr)); } catch (Exception ignored) {}
        }

        String urejamStornoStr = getPropertyStringSafe(soap, "UREJAMSTORNO");
        if (urejamStornoStr != null) {
            try { racun.setUrejamStorno(Integer.parseInt(urejamStornoStr)); } catch (Exception ignored) {}
        }

        String printKoda = getPropertyStringSafe(soap, "F_PRINT_KODA");
        if (printKoda != null) racun.setfPrintKoda(printKoda);

        String printVrsta = getPropertyStringSafe(soap, "F_PRINT_VRSTA");
        if (printVrsta != null) racun.setfPrintVrsta(printVrsta);

        String crmId = getPropertyStringSafe(soap, "CRM_ID");
        if (crmId != null) racun.setCrmId(crmId);

        String lokator = getPropertyStringSafe(soap, "LOKATOR");
        if (lokator != null) racun.setLokator(lokator);

        String lojIdStr = getPropertyStringSafe(soap, "LOJALNOST_ID");
        if (lojIdStr != null) {
            try { racun.setLojalnostId(Integer.parseInt(lojIdStr)); } catch (Exception ignored) {}
        }

        String blagIdStr = getPropertyStringSafe(soap, "BLAG_ID");
        if (blagIdStr != null) {
            try { racun.setBlagId(Integer.parseInt(blagIdStr)); } catch (Exception ignored) {}
        }

        String tipStr = getPropertyStringSafe(soap, "TIP");
        if (tipStr != null) {
            try { racun.setTip(Integer.parseInt(tipStr)); } catch (Exception ignored) {}
        }

        String tipRacunaStr = getPropertyStringSafe(soap, "TIP_RACUNA");
        if (tipRacunaStr != null) {
            try { racun.setTipRacuna(Integer.parseInt(tipRacunaStr)); } catch (Exception ignored) {}
        }

        String stPogrinjkovStr = getPropertyStringSafe(soap, "STPOGRINJKOV");
        if (stPogrinjkovStr != null) {
            try { racun.setStPogrinjkov(Integer.parseInt(stPogrinjkovStr)); } catch (Exception ignored) {}
        }

        String vStatusStr = getPropertyStringSafe(soap, "V_STATUS");
        if (vStatusStr != null) {
            try { racun.setvStatus(Integer.parseInt(vStatusStr)); } catch (Exception ignored) {}
        }

        String akcijaIdStr = getPropertyStringSafe(soap, "AKCIJA_ID");
        if (akcijaIdStr != null) {
            try { racun.setAkcijaId(Integer.parseInt(akcijaIdStr)); } catch (Exception ignored) {}
        }

        String tipAkcijeStr = getPropertyStringSafe(soap, "TIP_AKCIJE");
        if (tipAkcijeStr != null) {
            try { racun.setTipAkcije(Integer.parseInt(tipAkcijeStr)); } catch (Exception ignored) {}
        }

        String kuponIdGlavaStr = getPropertyStringSafe(soap, "KUPON_ID");
        if (kuponIdGlavaStr != null) {
            racun.setKuponId(kuponIdGlavaStr.trim());
        }

        Object origObj = getPropertyObjSafe(soap, "__OriginalObject");
        if (origObj instanceof SoapObject && ((SoapObject) origObj).getPropertyCount() > 0) {
            racun.setOriginalObject(parseRacunTp((SoapObject) origObj));
        }

        // Parsiranje RACPOZIC
        Object rpObj = getPropertyObjSafe(soap, "RACPOZIC");
        if (rpObj instanceof SoapObject) {
            SoapObject rpSoap = (SoapObject) rpObj;
            int count = rpSoap.getPropertyCount();
            for (int i = 0; i < count; i++) {
                Object itemObj = rpSoap.getProperty(i);
                if (itemObj instanceof SoapObject) {
                    PozicijaTp poz = parsePozicijaTp((SoapObject) itemObj);
                    if (poz != null) {
                        racun.getRacPozic().add(poz);
                    }
                }
            }
        }

        // Parsiranje RACPLACI
        Object rplObj = getPropertyObjSafe(soap, "RACPLACI");
        if (rplObj instanceof SoapObject) {
            SoapObject rplSoap = (SoapObject) rplObj;
            int count = rplSoap.getPropertyCount();
            for (int i = 0; i < count; i++) {
                Object itemObj = rplSoap.getProperty(i);
                if (itemObj instanceof SoapObject) {
                    PlaciloTp pl = parsePlaciloTp((SoapObject) itemObj);
                    if (pl != null) {
                        racun.getRacPlaci().add(pl);
                    }
                }
            }
        }

        return racun;
    }

    private static PozicijaTp parsePozicijaTp(SoapObject soap) {
        if (soap == null) return null;
        PozicijaTp poz = new PozicijaTp();

        String pozIdStr = getPropertyStringSafe(soap, "POZICIJA_ID");
        if (pozIdStr != null) {
            try { poz.setPozicijaId(Integer.parseInt(pozIdStr)); } catch (Exception ignored) {}
        }

        String racunIdStr = getPropertyStringSafe(soap, "RACUN_ID");
        if (racunIdStr != null) {
            try { poz.setRacunId(Integer.parseInt(racunIdStr)); } catch (Exception ignored) {}
        }

        String verzijaStr = getPropertyStringSafe(soap, "VERZIJA_ZAPISA");
        if (verzijaStr != null) {
            try { poz.setVerzijaZapisa(Integer.parseInt(verzijaStr)); } catch (Exception ignored) {}
        }

        String nivo4Str = getPropertyStringSafe(soap, "NIVO4_ID");
        if (nivo4Str != null) {
            try { poz.setNivo4Id(Integer.parseInt(nivo4Str)); } catch (Exception ignored) {}
        }

        String cenikIdStr = getPropertyStringSafe(soap, "CENIK_ID");
        if (cenikIdStr != null) {
            try { poz.setCenikId(Integer.parseInt(cenikIdStr)); } catch (Exception ignored) {}
        }

        String nazivStr = getPropertyStringSafe(soap, "NAZIV");
        if (nazivStr != null && !nazivStr.trim().isEmpty()) {
            poz.setNaziv(nazivStr.trim());
        } else if (poz.getNivo4Id() != null && poz.getNivo4Id() > 0) {
            String lookup = Globals.getInstance().findNazivByNivo4Id(poz.getNivo4Id());
            if (lookup != null && !lookup.trim().isEmpty()) {
                poz.setNaziv(lookup.trim());
            }
        }

        String kolStr = getPropertyStringSafe(soap, "KOLICINA");
        if (kolStr != null) {
            try {
                kolStr = kolStr.replace(",", ".").trim();
                poz.setKolicina(Double.parseDouble(kolStr));
            } catch (Exception ignored) {}
        }

        String cenaStr = getPropertyStringSafe(soap, "CENA");
        if (cenaStr != null) {
            try {
                cenaStr = cenaStr.replace(",", ".").trim();
                poz.setCena(new BigDecimal(cenaStr));
            } catch (Exception ignored) {}
        }

        String epStr = getPropertyStringSafe(soap, "ENOTA_PRODAJE_ID");
        if (epStr != null) {
            try {
                epStr = epStr.replace(",", ".").trim();
                poz.setEnotaProdajeId(new BigDecimal(epStr));
            } catch (Exception ignored) {}
        }

        String znesekStr = getPropertyStringSafe(soap, "ZNESEK");
        if (znesekStr != null) {
            try {
                znesekStr = znesekStr.replace(",", ".").trim();
                poz.setZnesek(new BigDecimal(znesekStr));
            } catch (Exception ignored) {}
        }
        if ((poz.getZnesek() == null || poz.getZnesek().compareTo(BigDecimal.ZERO) == 0) && poz.getCena() != null) {
            poz.recalculateZnesek();
        }

        String davekStr = getPropertyStringSafe(soap, "STOPNJA_DAVKA");
        if (davekStr != null) {
            try {
                davekStr = davekStr.replace(",", ".").trim();
                poz.setStopnjaDavka(Double.parseDouble(davekStr));
            } catch (Exception ignored) {}
        }

        String tarifaStr = getPropertyStringSafe(soap, "TARIFA_ID");
        if (tarifaStr != null) {
            try { poz.setTarifaId(Integer.parseInt(tarifaStr)); } catch (Exception ignored) {}
        }

        String statusStr = getPropertyStringSafe(soap, "STATUS");
        if (statusStr != null) {
            try {
                statusStr = statusStr.replace(",", ".").trim();
                poz.setStatus(new BigDecimal(statusStr));
            } catch (Exception ignored) {}
        }

        String zdStr = getPropertyStringSafe(soap, "ZNESEK_DAVKA");
        if (zdStr != null) {
            try {
                zdStr = zdStr.replace(",", ".").trim();
                poz.setZnesekDavka(new BigDecimal(zdStr));
            } catch (Exception ignored) {}
        }

        String popStr = getPropertyStringSafe(soap, "ZNESEK_POPUST");
        if (popStr != null) {
            try {
                popStr = popStr.replace(",", ".").trim();
                poz.setZnesekPopust(new BigDecimal(popStr));
            } catch (Exception ignored) {}
        }

        String natakarStr = getPropertyStringSafe(soap, "NATAKAR_ID");
        if (natakarStr != null) {
            try { poz.setNatakarId(Integer.parseInt(natakarStr)); } catch (Exception ignored) {}
        }

        String tocStr = getPropertyStringSafe(soap, "TOCILNICA_ID");
        if (tocStr != null) {
            try { poz.setTocilnicaId(Integer.parseInt(tocStr)); } catch (Exception ignored) {}
        }

        String kuhStr = getPropertyStringSafe(soap, "KUHINJA_ID");
        if (kuhStr != null) {
            try { poz.setKuhinjaId(Integer.parseInt(kuhStr)); } catch (Exception ignored) {}
        }

        String strmStr = getPropertyStringSafe(soap, "IZVOR_STRM_ID");
        if (strmStr != null) {
            try { poz.setIzvorStrmId(Integer.parseInt(strmStr)); } catch (Exception ignored) {}
        }

        String prihStr = getPropertyStringSafe(soap, "IZVOR_PRIHODEK_ID");
        if (prihStr != null) {
            try { poz.setIzvorPrihodekId(Integer.parseInt(prihStr)); } catch (Exception ignored) {}
        }

        String posStr = getPropertyStringSafe(soap, "POS_ID");
        if (posStr != null) {
            try { poz.setPosId(Integer.parseInt(posStr)); } catch (Exception ignored) {}
        }

        String bonStr = getPropertyStringSafe(soap, "BON_ID");
        if (bonStr != null) poz.setBonId(bonStr);

        String hodStr = getPropertyStringSafe(soap, "HOD");
        if (hodStr != null) poz.setHod(hodStr);

        String opisStr = getPropertyStringSafe(soap, "DODATNI_OPIS");
        if (opisStr != null) poz.setDodatniOpis(opisStr);

        String cenaNabavnaStr = getPropertyStringSafe(soap, "CENA_NABAVNA");
        if (cenaNabavnaStr != null) {
            try {
                cenaNabavnaStr = cenaNabavnaStr.replace(",", ".").trim();
                poz.setCenaNabavna(new BigDecimal(cenaNabavnaStr));
            } catch (Exception ignored) {}
        }

        String lojPopStr = getPropertyStringSafe(soap, "LOJALNOST_POPUST");
        if (lojPopStr != null) {
            try {
                lojPopStr = lojPopStr.replace(",", ".").trim();
                poz.setLojalnostPopust(new BigDecimal(lojPopStr));
            } catch (Exception ignored) {}
        }

        String lojZnStr = getPropertyStringSafe(soap, "ZNESEK_LOJALNOST");
        if (lojZnStr != null) {
            try {
                lojZnStr = lojZnStr.replace(",", ".").trim();
                poz.setZnesekLojalnost(new BigDecimal(lojZnStr));
            } catch (Exception ignored) {}
        }

        String paketKolStr = getPropertyStringSafe(soap, "PAKET_KOL");
        if (paketKolStr != null) {
            try {
                paketKolStr = paketKolStr.replace(",", ".").trim();
                poz.setPaketKol(new BigDecimal(paketKolStr));
            } catch (Exception ignored) {}
        }

        String paketNivo4Str = getPropertyStringSafe(soap, "PAKET_NIVO4_ID");
        if (paketNivo4Str != null) {
            try { poz.setPaketNivo4Id(Integer.parseInt(paketNivo4Str)); } catch (Exception ignored) {}
        }

        String paketDistStr = getPropertyStringSafe(soap, "PAKET_DISTINCT");
        if (paketDistStr != null) {
            try { poz.setPaketDistinct(Integer.parseInt(paketDistStr)); } catch (Exception ignored) {}
        }

        String statusPozStr = getPropertyStringSafe(soap, "STATUS_POZ");
        if (statusPozStr != null) {
            try { poz.setStatusPoz(Integer.parseInt(statusPozStr)); } catch (Exception ignored) {}
        }

        String narPoslanoStr = getPropertyStringSafe(soap, "NAROCILO_POSLANO");
        if (narPoslanoStr != null) {
            try { poz.setNarociloPoslano(Integer.parseInt(narPoslanoStr)); } catch (Exception ignored) {}
        }

        String delStr = getPropertyStringSafe(soap, "RowDeleted");
        if (delStr != null) poz.setRowDeleted("true".equalsIgnoreCase(delStr));

        String neNarocajStr = getPropertyStringSafe(soap, "_NeNarocaj");
        if (neNarocajStr != null) {
            poz.setNeNarocaj("true".equalsIgnoreCase(neNarocajStr));
        }

        Object origObj = getPropertyObjSafe(soap, "__OriginalObject");
        if (origObj instanceof SoapObject && ((SoapObject) origObj).getPropertyCount() > 0) {
            poz.setOriginalObject(parsePozicijaTp((SoapObject) origObj));
        }

        return poz;
    }

    private static PlaciloTp parsePlaciloTp(SoapObject soap) {
        if (soap == null) return null;
        PlaciloTp pl = new PlaciloTp();

        String plIdStr = getPropertyStringSafe(soap, "PLACILO_ID");
        if (plIdStr != null) {
            try { pl.setPlaciloId(Integer.parseInt(plIdStr)); } catch (Exception ignored) {}
        }

        String racunIdStr = getPropertyStringSafe(soap, "RACUN_ID");
        if (racunIdStr != null) {
            try { pl.setRacunId(Integer.parseInt(racunIdStr)); } catch (Exception ignored) {}
        }

        String pozIdStr = getPropertyStringSafe(soap, "POZICIJA_ID");
        if (pozIdStr != null) {
            try { pl.setPozicijaId(Integer.parseInt(pozIdStr)); } catch (Exception ignored) {}
        }

        String verzijaStr = getPropertyStringSafe(soap, "VERZIJA_ZAPISA");
        if (verzijaStr != null) {
            try { pl.setVerzijaZapisa(Integer.parseInt(verzijaStr)); } catch (Exception ignored) {}
        }

        String znesekStr = getPropertyStringSafe(soap, "ZNESEK");
        if (znesekStr != null) {
            try {
                znesekStr = znesekStr.replace(",", ".").trim();
                pl.setZnesek(new BigDecimal(znesekStr));
            } catch (Exception ignored) {}
        }

        String delniZnesekStr = getPropertyStringSafe(soap, "DELNI_ZNESEK");
        if (delniZnesekStr != null) {
            try {
                delniZnesekStr = delniZnesekStr.replace(",", ".").trim();
                pl.setDelniZnesek(new BigDecimal(delniZnesekStr));
            } catch (Exception ignored) {}
        }

        String statusStr = getPropertyStringSafe(soap, "STATUS");
        if (statusStr != null) {
            try {
                statusStr = statusStr.replace(",", ".").trim();
                pl.setStatus(new BigDecimal(statusStr));
            } catch (Exception ignored) {}
        }

        if (pl.getPlaciloId() != 99) {
            if ((pl.getDelniZnesek() == null || pl.getDelniZnesek().compareTo(BigDecimal.ZERO) == 0)
                    && pl.getZnesek() != null && pl.getZnesek().compareTo(BigDecimal.ZERO) != 0) {
                pl.setDelniZnesek(pl.getZnesek());
            }
        } else {
            // Popust 99: delni_znesek je vedno 0 po pravilih iz popusti.md
            pl.setDelniZnesek(BigDecimal.ZERO);
        }

        String tocStr = getPropertyStringSafe(soap, "TOCILNICA_ID");
        if (tocStr != null) {
            try { pl.setTocilnicaId(Integer.parseInt(tocStr)); } catch (Exception ignored) {}
        }

        String valutaStr = getPropertyStringSafe(soap, "VALUTA_ID");
        if (valutaStr != null) {
            try { pl.setValutaId(Integer.parseInt(valutaStr)); } catch (Exception ignored) {}
        }

        String partStr = getPropertyStringSafe(soap, "PARTNER_ID");
        if (partStr != null) {
            try { pl.setPartnerId(Integer.parseInt(partStr)); } catch (Exception ignored) {}
        }

        String vrstaStr = getPropertyStringSafe(soap, "VRSTA_REKLAME");
        if (vrstaStr != null) {
            try { pl.setVrstaReklame(Integer.parseInt(vrstaStr)); } catch (Exception ignored) {}
        }

        String delStr = getPropertyStringSafe(soap, "RowDeleted");
        if (delStr != null) pl.setRowDeleted("true".equalsIgnoreCase(delStr));

        String karticaStr = getPropertyStringSafe(soap, "ST_KARTICE");
        if (karticaStr != null) pl.setStKartice(karticaStr);

        String gostPrijStr = getPropertyStringSafe(soap, "GOST_PRIJAVA_ID");
        if (gostPrijStr != null) {
            try { pl.setGostPrijavaId(Integer.parseInt(gostPrijStr)); } catch (Exception ignored) {}
        }

        String hisCenikStr = getPropertyStringSafe(soap, "HIS_CENIK_AI");
        if (hisCenikStr != null) {
            try { pl.setHisCenikAi(Integer.parseInt(hisCenikStr)); } catch (Exception ignored) {}
        }

        String kupecStr = getPropertyStringSafe(soap, "KUPEC_ID");
        if (kupecStr != null) {
            try { pl.setKupecId(Integer.parseInt(kupecStr)); } catch (Exception ignored) {}
        }

        String plAkcijaStr = getPropertyStringSafe(soap, "AKCIJA_ID");
        if (plAkcijaStr != null) {
            try { pl.setAkcijaId(Integer.parseInt(plAkcijaStr)); } catch (Exception ignored) {}
        }

        String plKuponStr = getPropertyStringSafe(soap, "KUPON_ID");
        if (plKuponStr != null) {
            pl.setKuponId(plKuponStr.trim());
        }

        String plBonStr = getPropertyStringSafe(soap, "BON_ID");
        if (plBonStr != null) {
            pl.setBonId(plBonStr.trim());
        }

        String stNarocStr = getPropertyStringSafe(soap, "ST_NAROCILNICE");
        if (stNarocStr != null) pl.setStNarocilnice(stNarocStr);

        String nazPartStr = getPropertyStringSafe(soap, "NAZIV_PARTNER");
        if (nazPartStr != null) pl.setNazivPartner(nazPartStr);

        String nasPartStr = getPropertyStringSafe(soap, "NASLOV_PARTNER");
        if (nasPartStr != null) pl.setNaslovPartner(nasPartStr);

        String davcnaStr = getPropertyStringSafe(soap, "DAVCNAST");
        if (davcnaStr != null) pl.setDavcnaSt(davcnaStr);

        String mRefStr = getPropertyStringSafe(soap, "M_REF");
        if (mRefStr != null) pl.setMRef(mRefStr.trim());

        String aVrstaStroskaStr = getPropertyStringSafe(soap, "A_VRSTA_STROSKA");
        if (aVrstaStroskaStr != null && !aVrstaStroskaStr.trim().isEmpty()) {
            pl.setWpiSessionId(aVrstaStroskaStr.trim());
        } else {
            String wpiSesStr = getPropertyStringSafe(soap, "WPI_SESSION_ID");
            if (wpiSesStr != null) pl.setWpiSessionId(wpiSesStr.trim());
        }

        String napitninaStr = getPropertyStringSafe(soap, "NAPITNINA");
        if (napitninaStr != null) {
            try {
                napitninaStr = napitninaStr.replace(",", ".").trim();
                pl.setNapitnina(new BigDecimal(napitninaStr));
            } catch (Exception ignored) {}
        }

        Object origObj = getPropertyObjSafe(soap, "__OriginalObject");
        if (origObj instanceof SoapObject && ((SoapObject) origObj).getPropertyCount() > 0) {
            pl.setOriginalObject(parsePlaciloTp((SoapObject) origObj));
        }

        return pl;
    }

    static SoapSerializationEnvelope createEnvelope(SoapObject request) {
        SoapSerializationEnvelope envelope = new SoapSerializationEnvelope(SoapEnvelope.VER11);
        envelope.dotNet = true;
        envelope.setOutputSoapObject(request);
        return envelope;
    }

    public static String formatEndpoint(String url) {
        if (url == null || url.trim().isEmpty()) return "";

        url = url.trim();

        // Popravi morebitne presledke (npr. "kasa asmx" -> "kasa.asmx", "kasa .asmx" -> "kasa.asmx")
        url = url.replaceAll("(?i)\\bkasa\\s+asmx", "kasa.asmx");
        url = url.replaceAll("\\s*\\.\\s*", ".");
        url = url.replaceAll("\\s*/\\s*", "/");
        url = url.replaceAll("\\s+", "");

        // Če je bila napačno dodana stara privzeta pripona "RosKasa_ceniki_wsdl.asmx", jo nadomesti s pravo "kasa.asmx"
        if (url.toLowerCase().endsWith("roskasa_ceniki_wsdl.asmx")) {
            url = url.substring(0, url.length() - "roskasa_ceniki_wsdl.asmx".length()) + "kasa.asmx";
        }

        // Dodaj http:// ali https://, če manjka
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            if (url.startsWith("192.168.") || url.startsWith("10.") || url.startsWith("localhost") || url.startsWith("127.0.0.1")) {
                url = "http://" + url;
            } else {
                url = "https://" + url;
            }
        }

        // Če se URL že konča z .asmx ali .svc (npr. kasa.asmx), ga vrni
        if (url.toLowerCase().endsWith(".asmx") || url.toLowerCase().endsWith(".svc")) {
            return url;
        }

        // Če ima .asmx/ ali .svc/ na koncu poševnico, jo odreži
        if (url.toLowerCase().contains(".asmx/")) {
            return url.substring(0, url.toLowerCase().indexOf(".asmx/") + 5);
        }
        if (url.toLowerCase().contains(".svc/")) {
            return url.substring(0, url.toLowerCase().indexOf(".svc/") + 4);
        }

        // Če se konča z /kasa ali kasa, dodaj .asmx
        if (url.toLowerCase().endsWith("/kasa") || url.toLowerCase().endsWith("kasa")) {
            return url + ".asmx";
        }

        // Privzet ASMX servis je kasa.asmx
        if (!url.endsWith("/")) {
            url = url + "/";
        }
        return url + "kasa.asmx";
    }

    // ==================== FAZA P3 SOAP METODE ====================

    public static class NapitninaSkupajItem {
        public int kasiral;
        public BigDecimal napitnina = BigDecimal.ZERO;
    }

    public static List<NapitninaSkupajItem> getNapitninaSkupaj(String serverUrl, String token, int status, int tocilnicaId, int osebaId, String odDatum) throws Exception {
        String methodName = "getNapitninaSkupaj";
        String soapAction = NAMESPACE + "/" + methodName;
        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "GetNapitninaSkupajRqTp");
        rq.addProperty("STATUS", status);
        rq.addProperty("TOCILNICA_ID", tocilnicaId);
        rq.addProperty("OSEBA_ID", osebaId);
        if (odDatum != null && !odDatum.isEmpty()) {
            rq.addProperty("OD_DATUM", odDatum);
        }
        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) request.addProperty("token", token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
        List<NapitninaSkupajItem> result = new ArrayList<>();
        callSoapTransport(transport, soapAction, envelope, methodName, null);
        checkResponseFault(envelope, methodName);

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("getNapitninaSkupajResult")) {
                Object r = response.getProperty("getNapitninaSkupajResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            }
            Object arrObj = getPropertyObjSafe(response, "Napitnine");
            if (arrObj instanceof SoapObject) {
                SoapObject arr = (SoapObject) arrObj;
                for (int i = 0; i < arr.getPropertyCount(); i++) {
                    Object o = arr.getProperty(i);
                    if (o instanceof SoapObject) {
                        SoapObject s = (SoapObject) o;
                        NapitninaSkupajItem it = new NapitninaSkupajItem();
                        String kStr = getPropertyStringSafe(s, "KASIRAL");
                        if (kStr != null) { try { it.kasiral = Integer.parseInt(kStr.trim()); } catch (Exception ignored) {} }
                        String nStr = getPropertyStringSafe(s, "NAPITNINA");
                        if (nStr != null) { try { it.napitnina = new BigDecimal(nStr.replace(",", ".").trim()); } catch (Exception ignored) {} }
                        result.add(it);
                    }
                }
            }
        }
        return result;
    }

    public static class SkupinaItem {
        public int cenikAi;
        public String skupinaNaziv = "";
        public String storitevNaziv = "";
        public int steviloGostov;
        public int rezervacijaId;
    }

    public static List<SkupinaItem> getListaSkupin(String serverUrl, String token, List<Integer> obrati) throws Exception {
        String methodName = "getListaSkupin";
        String soapAction = NAMESPACE + "/" + methodName;
        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "GetListaSkupinRqTp");
        if (obrati != null && !obrati.isEmpty()) {
            SoapObject obratiArr = new SoapObject(NAMESPACE, "OBRATI");
            for (Integer ob : obrati) {
                if (ob != null && ob > 0) obratiArr.addProperty("int", ob);
            }
            rq.addProperty("OBRATI", obratiArr);
        }
        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) request.addProperty("token", token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
        List<SkupinaItem> result = new ArrayList<>();
        callSoapTransport(transport, soapAction, envelope, methodName, null);
        checkResponseFault(envelope, methodName);

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("getListaSkupinResult")) {
                Object r = response.getProperty("getListaSkupinResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            }
            Object arrObj = getPropertyObjSafe(response, "Skupine");
            if (arrObj instanceof SoapObject) {
                SoapObject arr = (SoapObject) arrObj;
                for (int i = 0; i < arr.getPropertyCount(); i++) {
                    Object o = arr.getProperty(i);
                    if (o instanceof SoapObject) {
                        SoapObject s = (SoapObject) o;
                        SkupinaItem it = new SkupinaItem();
                        String aiStr = getPropertyStringSafe(s, "CENIK_AI");
                        if (aiStr != null) { try { it.cenikAi = Integer.parseInt(aiStr.trim()); } catch (Exception ignored) {} }
                        String sn = getPropertyStringSafe(s, "SKUPINA_NAZIV");
                        if (sn != null) it.skupinaNaziv = sn.trim();
                        String stn = getPropertyStringSafe(s, "STORITEV_NAZIV");
                        if (stn != null) it.storitevNaziv = stn.trim();
                        String sg = getPropertyStringSafe(s, "STEVILO_GOSTOV");
                        if (sg != null) { try { it.steviloGostov = Integer.parseInt(sg.trim()); } catch (Exception ignored) {} }
                        String rez = getPropertyStringSafe(s, "REZERVACIJA_ID");
                        if (rez != null) { try { it.rezervacijaId = Integer.parseInt(rez.trim()); } catch (Exception ignored) {} }
                        result.add(it);
                    }
                }
            }
        }
        return result;
    }

    public static class ObrokItem {
        public String imeGosta = "";
        public int kolicinaZ;
        public int kolicinaK;
        public int kolicinaV;
    }

    public static List<ObrokItem> getObroki(String serverUrl, String token, int obratId, int prostorId, String datumIso) throws Exception {
        String methodName = "getObroki";
        String soapAction = NAMESPACE + "/" + methodName;
        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "GetObrokiRqTp");
        rq.addProperty("OBRAT_ID", obratId);
        rq.addProperty("PROSTOR_ID", prostorId);
        if (datumIso != null && !datumIso.isEmpty()) rq.addProperty("DATUM", datumIso);
        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) request.addProperty("token", token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
        transport.debug = true;
        List<ObrokItem> result = new ArrayList<>();
        callSoapTransport(transport, soapAction, envelope, methodName, null);
        checkResponseFault(envelope, methodName);

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("getObrokiResult")) {
                Object r = response.getProperty("getObrokiResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            } else if (response.hasProperty("GetObrokiResult")) {
                Object r = response.getProperty("GetObrokiResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            }
            Object arrObj = getPropertyObjSafe(response, "Obroki");
            if (arrObj instanceof SoapObject) {
                SoapObject arr = (SoapObject) arrObj;
                for (int i = 0; i < arr.getPropertyCount(); i++) {
                    Object o = arr.getProperty(i);
                    if (o instanceof SoapObject) {
                        result.add(parseObrokSoap((SoapObject) o));
                    }
                }
            } else if (arrObj instanceof java.util.Vector) {
                java.util.Vector<?> vec = (java.util.Vector<?>) arrObj;
                for (Object o : vec) {
                    if (o instanceof SoapObject) {
                        result.add(parseObrokSoap((SoapObject) o));
                    }
                }
            }
        }
        return result;
    }

    private static ObrokItem parseObrokSoap(SoapObject s) {
        ObrokItem it = new ObrokItem();
        String ime = getPropertyStringSafe(s, "IMEGOSTA");
        if (ime != null) it.imeGosta = ime.trim();
        String kz = getPropertyStringSafe(s, "KOLICINA_Z");
        if (kz != null) { try { it.kolicinaZ = Integer.parseInt(kz.trim()); } catch (Exception ignored) {} }
        String kk = getPropertyStringSafe(s, "KOLICINA_K");
        if (kk != null) { try { it.kolicinaK = Integer.parseInt(kk.trim()); } catch (Exception ignored) {} }
        String kv = getPropertyStringSafe(s, "KOLICINA_V");
        if (kv != null) { try { it.kolicinaV = Integer.parseInt(kv.trim()); } catch (Exception ignored) {} }
        return it;
    }

    public static class CrmGostItem {
        public long gostId;
        public String naziv = "";
        public String naslov = "";
    }

    static SoapObject buildSearchGostRequest(String query, String token) {
        SoapObject request = new SoapObject(NAMESPACE, "searchGost");
        // WSDL: <s:element name="search" type="s:string"/> <s:element name="token" type="s:string"/>
        request.addProperty("search", query != null ? query.trim() : "");
        if (token != null && !token.isEmpty()) request.addProperty("token", token);
        return request;
    }

    /**
     * Pripravi unikatne različice velikih/malih črk za iskalni niz (kot vneseno, Začetnice, VELIKE, male),
     * ker strežniška SOAP metoda searchGost izvaja iskanje občutljivo na velikost črk.
     */
    static List<String> buildCaseInsensitiveSearchVariants(String query) {
        String trimmed = query != null ? query.trim() : "";
        java.util.LinkedHashSet<String> variants = new java.util.LinkedHashSet<>();
        if (trimmed.isEmpty()) {
            variants.add("");
            return new ArrayList<>(variants);
        }
        Locale slLocale = new Locale("sl", "SI");
        variants.add(trimmed);
        variants.add(toTitleCase(trimmed, slLocale));
        variants.add(trimmed.toUpperCase(slLocale));
        variants.add(trimmed.toLowerCase(slLocale));
        return new ArrayList<>(variants);
    }

    private static String toTitleCase(String input, Locale locale) {
        String lower = input.toLowerCase(locale);
        StringBuilder sb = new StringBuilder(lower.length());
        boolean capitalizeNext = true;
        for (int i = 0; i < lower.length(); i++) {
            char ch = lower.charAt(i);
            if (Character.isWhitespace(ch) || ch == '-' || ch == '/' || ch == '.') {
                sb.append(ch);
                capitalizeNext = true;
            } else if (capitalizeNext) {
                sb.append(String.valueOf(ch).toUpperCase(locale));
                capitalizeNext = false;
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    /**
     * Iskanje CRM gostov neobčutljivo na velike/male črke: izvede searchGost za vse unikatne
     * različice velikosti črk (vneseno, Začetnice, VELIKE, male), združi brez podvajanj po GOST_ID
     * in uredi po abecedi.
     */
    public static List<CrmGostItem> searchGostCaseInsensitive(String serverUrl, String token, String query) throws Exception {
        List<String> variants = buildCaseInsensitiveSearchVariants(query);
        java.util.LinkedHashMap<String, CrmGostItem> merged = new java.util.LinkedHashMap<>();
        Exception lastError = null;
        int successCount = 0;

        for (String variant : variants) {
            try {
                List<CrmGostItem> partial = searchGost(serverUrl, token, variant);
                successCount++;
                if (partial != null) {
                    for (CrmGostItem item : partial) {
                        if (item == null) continue;
                        String key = item.gostId > 0
                                ? ("ID:" + item.gostId)
                                : ("TXT:" + item.naziv + "|" + item.naslov);
                        if (!merged.containsKey(key)) {
                            merged.put(key, item);
                        }
                    }
                }
            } catch (Exception e) {
                lastError = e;
            }
        }

        if (successCount == 0 && lastError != null) {
            throw lastError;
        }

        List<CrmGostItem> result = new ArrayList<>(merged.values());
        java.text.Collator slCollator = java.text.Collator.getInstance(new Locale("sl", "SI"));
        slCollator.setStrength(java.text.Collator.PRIMARY);
        result.sort((a, b) -> slCollator.compare(
                a.naziv != null ? a.naziv : "",
                b.naziv != null ? b.naziv : ""));
        return result;
    }

    public static List<CrmGostItem> searchGost(String serverUrl, String token, String query) throws Exception {
        String methodName = "searchGost";
        String soapAction = NAMESPACE + "/" + methodName;
        SoapObject request = buildSearchGostRequest(query, token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
        List<CrmGostItem> result = new ArrayList<>();
        callSoapTransport(transport, soapAction, envelope, methodName, null);
        checkResponseFault(envelope, methodName);

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("searchGostResult")) {
                Object r = response.getProperty("searchGostResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            }
            Object arrObj = getPropertyObjSafe(response, "Gosti");
            if (arrObj instanceof SoapObject) {
                SoapObject arr = (SoapObject) arrObj;
                for (int i = 0; i < arr.getPropertyCount(); i++) {
                    Object o = arr.getProperty(i);
                    if (o instanceof SoapObject) {
                        SoapObject s = (SoapObject) o;
                        CrmGostItem it = new CrmGostItem();
                        String idStr = getPropertyStringSafe(s, "GOST_ID");
                        if (idStr != null) { try { it.gostId = Long.parseLong(idStr.trim()); } catch (Exception ignored) {} }
                        String naz = getPropertyStringSafe(s, "NAZIV");
                        if (naz != null && !naz.trim().isEmpty()) {
                            it.naziv = naz.trim();
                        } else {
                            String ime = getPropertyStringSafe(s, "IME");
                            String priimek = getPropertyStringSafe(s, "PRIIMEK");
                            it.naziv = ((ime != null ? ime.trim() : "") + " " + (priimek != null ? priimek.trim() : "")).trim();
                        }
                        String nas = getPropertyStringSafe(s, "NASLOV");
                        if (nas != null) it.naslov = nas.trim();
                        result.add(it);
                    }
                }
            }
        }
        return result;
    }

    public static class CrmInfoResult {
        public String ime = "";
        public String priimek = "";
        public String opis = "";
        public BigDecimal stanje = BigDecimal.ZERO;
        public BigDecimal popustProc = BigDecimal.ZERO;
        public String fault = "";
    }

    public static CrmInfoResult crmInfo(String serverUrl, String token, Long gostId, String stKartice) throws Exception {
        String methodName = "crmInfo";
        String soapAction = NAMESPACE + "/" + methodName;
        SoapObject request = new SoapObject(NAMESPACE, methodName);
        SoapObject rq = new SoapObject(NAMESPACE, "CrmInfoRqTp");
        // WSDL sequence: GOST_ID, STKARTICE, BAREA, STR_MESTO_ID
        if (gostId != null && gostId > 0) {
            rq.addProperty("GOST_ID", gostId);
        }
        if (stKartice != null && !stKartice.trim().isEmpty()) {
            rq.addProperty("STKARTICE", stKartice.trim());
        }
        rq.addProperty("BAREA", 2);
        rq.addProperty("STR_MESTO_ID", 0);
        request.addProperty("rq", rq);
        if (token != null && !token.isEmpty()) request.addProperty("token", token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
        CrmInfoResult res = new CrmInfoResult();
        callSoapTransport(transport, soapAction, envelope, methodName, null);

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("crmInfoResult")) {
                Object r = response.getProperty("crmInfoResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            }
            String f = getPropertyStringSafe(response, "fault");
            if (f != null) res.fault = f.trim();
            String ime = getPropertyStringSafe(response, "IME");
            if (ime != null) res.ime = ime.trim();
            String pri = getPropertyStringSafe(response, "PRIIMEK");
            if (pri != null) res.priimek = pri.trim();
            String opis = getPropertyStringSafe(response, "OPIS");
            if (opis != null) res.opis = opis.trim();
            String st = getPropertyStringSafe(response, "STANJE");
            if (st != null) { try { res.stanje = new BigDecimal(st.replace(",", ".").trim()); } catch (Exception ignored) {} }
            String pp = getPropertyStringSafe(response, "POPUST_PROC");
            if (pp != null) { try { res.popustProc = new BigDecimal(pp.replace(",", ".").trim()); } catch (Exception ignored) {} }
        }
        return res;
    }

    public static void gdprLog(String serverUrl, String token, String entiteta, long id, String aplikacija, String opis) {
        try {
            String methodName = "gdprLog";
            String soapAction = NAMESPACE + "/" + methodName;
            SoapObject request = new SoapObject(NAMESPACE, methodName);
            // WSDL: imeLoga, idji (ArrayOfLong), izvor, opis, token
            request.addProperty("imeLoga", entiteta);
            SoapObject ids = new SoapObject(NAMESPACE, "idji");
            ids.addProperty("long", id);
            request.addProperty("idji", ids);
            request.addProperty("izvor", aplikacija);
            request.addProperty("opis", opis);
            if (token != null && !token.isEmpty()) request.addProperty("token", token);

            SoapSerializationEnvelope envelope = createEnvelope(request);
            HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
            callSoapTransport(transport, soapAction, envelope, methodName, null);
        } catch (Exception e) {
            Log.w(TAG, "gdprLog opozorilo: " + e.getMessage());
        }
    }

    public static BigDecimal crmGetStTock(String serverUrl, String token, int racunId) throws Exception {
        String methodName = "crmGetStTock";
        String soapAction = NAMESPACE + "/" + methodName;
        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("racunId", racunId);
        if (token != null && !token.isEmpty()) request.addProperty("token", token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
        callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("crmGetStTockResult")) {
                Object r = response.getProperty("crmGetStTockResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            }
            String kap = getPropertyStringSafe(response, "KAPLJICE");
            if (kap != null && !kap.trim().isEmpty()) {
                try { return new BigDecimal(kap.replace(",", ".").trim()); } catch (Exception ignored) {}
            }
        }
        return BigDecimal.ZERO;
    }

    public static String crmTocke(String serverUrl, String token, int racunId) throws Exception {
        String methodName = "crmTocke";
        String soapAction = NAMESPACE + "/" + methodName;
        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("racunId", racunId);
        if (token != null && !token.isEmpty()) request.addProperty("token", token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
        callSoapTransport(transport, soapAction, envelope, methodName, "R:" + racunId);

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("crmTockeResult")) {
                Object r = response.getProperty("crmTockeResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            }
            String f = getPropertyStringSafe(response, "fault");
            return f != null ? f.trim() : "";
        }
        return "";
    }

    public static List<String> getReceptura(String serverUrl, String token, int nivo4Id) throws Exception {
        String methodName = "getReceptura";
        String soapAction = NAMESPACE + "/" + methodName;
        SoapObject request = new SoapObject(NAMESPACE, methodName);
        request.addProperty("nivo4Id", nivo4Id);
        if (token != null && !token.isEmpty()) request.addProperty("token", token);

        SoapSerializationEnvelope envelope = createEnvelope(request);
        HttpTransportSE transport = new HttpTransportSE(formatEndpoint(serverUrl), TIMEOUT_MS);
        List<String> result = new ArrayList<>();
        callSoapTransport(transport, soapAction, envelope, methodName, "nivo4Id=" + nivo4Id);
        checkResponseFault(envelope, methodName);

        if (envelope.bodyIn instanceof SoapObject) {
            SoapObject response = (SoapObject) envelope.bodyIn;
            if (response.hasProperty("getRecepturaResult")) {
                Object r = response.getProperty("getRecepturaResult");
                if (r instanceof SoapObject) response = (SoapObject) r;
            }
            Object arrObj = getPropertyObjSafe(response, "Receptura");
            if (arrObj instanceof SoapObject) {
                SoapObject arr = (SoapObject) arrObj;
                for (int i = 0; i < arr.getPropertyCount(); i++) {
                    Object o = arr.getProperty(i);
                    if (o instanceof SoapObject) {
                        SoapObject s = (SoapObject) o;
                        String naz = getPropertyStringSafe(s, "NAZIV_ZA_RAC");
                        String kol = getPropertyStringSafe(s, "KOLICINA");
                        if (naz != null && !naz.trim().isEmpty()) {
                            result.add(naz.trim() + (kol != null && !kol.trim().isEmpty() ? " — " + kol.trim() : ""));
                        }
                    }
                }
            }
        }
        return result;
    }
}
