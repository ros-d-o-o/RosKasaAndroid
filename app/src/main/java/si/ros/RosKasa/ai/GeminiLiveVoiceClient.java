package si.ros.RosKasa.ai;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;
import si.ros.RosKasa.Globals;
import si.ros.RosKasa.models.DodatekTp;
import si.ros.RosKasa.models.MizaTp;
import si.ros.RosKasa.ui.CenikListAdapter;

/**
 * Dvosmerni WebSocket klient za Google Gemini Live API (BidiGenerateContent, privzeto gemini-4-live).
 * Pretaka 16 kHz / 16-bit PCM mono neposredno v model, prejema toolCall za sprotno knjiženje
 * v aktivno naročilo ter opcijsko 24 kHz PCM glasovni odgovor (AI_LIVE_AUDIO_OUTPUT).
 */
public class GeminiLiveVoiceClient {

    public interface Listener {
        void onSetupComplete();
        void onInputTranscript(String text);
        void onOutputText(String text);
        void onAudioOutput(byte[] pcm24kBytes);
        void onInterrupted();
        void onToolCall(ToolCallRequest call);
        void onConnectionError(String message, boolean beforeSetupComplete);
        void onClosed(int code, String reason);
    }

    public static class ToolCallRequest {
        public final String id;
        public final String name;
        public final JSONObject args;

        public ToolCallRequest(String id, String name, JSONObject args) {
            this.id = id != null ? id : "";
            this.name = name != null ? name : "";
            this.args = args != null ? args : new JSONObject();
        }
    }

    private static final String TAG = "GeminiLiveClient";
    private static final String LIVE_WS_URL_V1BETA =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent";
    private static final String LIVE_WS_URL_V1ALPHA =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent";
    private static final int MAX_CENIK_ITEMS_IN_PROMPT = 450;

    private static final OkHttpClient WS_HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS) // WebSocket mora imeti readTimeout=0
            .pingInterval(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build();

    private final Listener listener;
    private final AtomicBoolean setupDone = new AtomicBoolean(false);
    private final AtomicBoolean closedByUser = new AtomicBoolean(false);
    private volatile WebSocket webSocket;
    private volatile String resumptionHandle = null;
    private int sentPcmChunkCount = 0;

    // Zadnji parametri za samodejni reconnect ob GoAway
    private String lastActiveMiza;
    private VoiceOrderModels.VoiceOrderMode lastMode;
    private boolean lastInTableSelection;
    private List<VoiceOrderModels.CurrentOrderLine> lastCurrentLines;

    public GeminiLiveVoiceClient(Listener listener) {
        this.listener = listener;
    }

    public boolean isConnectedAndReady() {
        return webSocket != null && setupDone.get() && !closedByUser.get();
    }

    public synchronized void connect(
            String activeMiza,
            VoiceOrderModels.VoiceOrderMode mode,
            boolean inTableSelectionScreen,
            List<VoiceOrderModels.CurrentOrderLine> currentLines
    ) {
        closeInternal(false);
        closedByUser.set(false);
        setupDone.set(false);

        this.lastActiveMiza = activeMiza;
        this.lastMode = mode;
        this.lastInTableSelection = inTableSelectionScreen;
        this.lastCurrentLines = currentLines;

        Globals g = Globals.getInstance();
        String apiKey = g.getAiGeminiApiKey();
        if (apiKey == null || apiKey.trim().isEmpty()) {
            if (listener != null) listener.onConnectionError("AI_GEMINI_API_KEY ni nastavljen v MOBINI.", true);
            return;
        }

        final String setupPayloadJson;
        try {
            JSONObject setupObj = buildSetupMessage(
                    g.getAiGeminiLiveModel(),
                    g.isAiLiveAudioOutput(),
                    g.isAiLiveProactiveAudio(),
                    resumptionHandle,
                    activeMiza,
                    mode,
                    inTableSelectionScreen,
                    currentLines,
                    g.getCachedCenik(),
                    g.getCachedMize(),
                    g.getCachedDodatki(),
                    g.getAiLang(),
                    g.isHodNarocila()
            );
            setupPayloadJson = setupObj.toString();
        } catch (Exception e) {
            if (listener != null) listener.onConnectionError("Napaka pri pripravi Live setup: " + e.getMessage(), true);
            return;
        }

        String wsUrl = buildWebSocketUrl(apiKey, g.isAiLiveProactiveAudio());
        Request request = new Request.Builder()
                .url(wsUrl)
                .addHeader("x-goog-api-key", apiKey)
                .build();

        webSocket = WS_HTTP_CLIENT.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket ws, Response response) {
                sentPcmChunkCount = 0;
                logD("WebSocket OPEN (HTTP " + response.code() + "), sending setup (" + setupPayloadJson.length() + " chars)");
                ws.send(setupPayloadJson);
            }

            @Override
            public void onMessage(WebSocket ws, String text) {
                handleServerMessage(text);
            }

            @Override
            public void onMessage(WebSocket ws, ByteString bytes) {
                handleServerMessage(bytes.utf8());
            }

            @Override
            public void onClosing(WebSocket ws, int code, String reason) {
                logW("WebSocket onClosing: " + code + " / " + reason);
                ws.close(1000, null);
            }

            @Override
            public void onClosed(WebSocket ws, int code, String reason) {
                logW("WebSocket onClosed: " + code + " / " + reason);
                boolean wasSetup = setupDone.getAndSet(false);
                if (!closedByUser.get() && listener != null) {
                    if (!wasSetup) {
                        listener.onConnectionError("WebSocket zaprt pred vzpostavitvijo (" + code + ": " + reason + ")", true);
                    } else {
                        listener.onClosed(code, reason);
                    }
                }
            }

            @Override
            public void onFailure(WebSocket ws, Throwable t, Response response) {
                boolean wasSetup = setupDone.getAndSet(false);
                if (closedByUser.get()) return;
                String msg = t != null && t.getMessage() != null ? t.getMessage() : "WebSocket napaka";
                if (response != null) {
                    msg = "HTTP " + response.code() + " – " + msg;
                }
                logW("WebSocket onFailure (wasSetup=" + wasSetup + "): " + msg);
                if (listener != null) {
                    listener.onConnectionError(msg, !wasSetup);
                }
            }
        });
    }

    /**
     * Pošlje 16 kHz / 16-bit LE PCM zvočni paket v aktivno Live sejo.
     */
    public void sendPcmChunk(byte[] pcm16kLeBytes) {
        WebSocket ws = webSocket;
        if (ws == null || !setupDone.get() || closedByUser.get() || pcm16kLeBytes == null || pcm16kLeBytes.length == 0) {
            return;
        }
        try {
            JSONObject msg = buildRealtimeAudioMessage(pcm16kLeBytes);
            ws.send(msg.toString());
            sentPcmChunkCount++;
            if (sentPcmChunkCount == 1 || sentPcmChunkCount % 20 == 0) {
                logD("Poslanih PCM paketov v Live API: " + sentPcmChunkCount + " (" + pcm16kLeBytes.length + " B)");
            }
        } catch (Exception e) {
            logW("Napaka pri pošiljanju PCM paketa: " + e.getMessage());
        }
    }

    /**
     * Pošlje rezultat izvedenega orodja nazaj v Live sejo (toolResponse).
     */
    public void sendToolResponse(String callId, String funcName, JSONObject responsePayload) {
        WebSocket ws = webSocket;
        if (ws == null || !setupDone.get() || closedByUser.get()) return;
        try {
            JSONObject msg = buildToolResponseMessage(callId, funcName, responsePayload);
            ws.send(msg.toString());
        } catch (Exception e) {
            Log.w(TAG, "Napaka pri pošiljanju toolResponse: " + e.getMessage());
        }
    }

    /**
     * Pošlje kratko tekstovno posodobitev stanja (npr. ko natakar ročno tapne predlog ali zamenja mizo).
     */
    public void sendContextUpdate(String text) {
        WebSocket ws = webSocket;
        if (ws == null || !setupDone.get() || closedByUser.get() || text == null || text.trim().isEmpty()) return;
        try {
            JSONObject msg = new JSONObject();
            JSONObject clientContent = new JSONObject();
            JSONArray turns = new JSONArray();
            JSONObject turn = new JSONObject();
            turn.put("role", "user");
            JSONArray parts = new JSONArray();
            parts.put(new JSONObject().put("text", text.trim()));
            turn.put("parts", parts);
            turns.put(turn);
            clientContent.put("turns", turns);
            clientContent.put("turnComplete", false);
            msg.put("clientContent", clientContent);
            ws.send(msg.toString());
        } catch (Exception e) {
            Log.w(TAG, "Napaka pri pošiljanju contextUpdate: " + e.getMessage());
        }
    }

    public synchronized void close() {
        resumptionHandle = null;
        closeInternal(true);
    }

    private void closeInternal(boolean byUser) {
        if (byUser) {
            closedByUser.set(true);
        }
        setupDone.set(false);
        WebSocket ws = webSocket;
        webSocket = null;
        if (ws != null) {
            try {
                ws.close(1000, "Client closed");
            } catch (Exception ignored) {}
        }
    }

    void handleServerMessage(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) return;
        try {
            JSONObject msg = new JSONObject(rawJson);

            if (msg.has("setupComplete")) {
                logD("setupComplete prejet!");
                setupDone.set(true);
                if (listener != null) listener.onSetupComplete();
                return;
            }

            if (msg.has("sessionResumptionUpdate")) {
                JSONObject sru = msg.optJSONObject("sessionResumptionUpdate");
                if (sru != null && sru.optBoolean("resumable", false)) {
                    String handle = sru.optString("newHandle", "");
                    if (!handle.isEmpty()) {
                        resumptionHandle = handle;
                    }
                }
            }

            if (msg.has("goAway")) {
                // Strežnik bo kmalu prekinil povezavo – če imamo resumptionHandle, se tiho ponovno povežemo
                if (resumptionHandle != null && !closedByUser.get()) {
                    connect(lastActiveMiza, lastMode, lastInTableSelection, lastCurrentLines);
                }
                return;
            }

            if (msg.has("toolCall")) {
                List<ToolCallRequest> calls = parseToolCalls(msg);
                logD("Prejet toolCall (" + calls.size() + " klicev): " + msg.optJSONObject("toolCall"));
                if (listener != null) {
                    for (ToolCallRequest call : calls) {
                        listener.onToolCall(call);
                    }
                }
                return;
            }

            if (msg.has("serverContent")) {
                JSONObject sc = msg.optJSONObject("serverContent");
                if (sc == null) return;

                if (sc.optBoolean("interrupted", false)) {
                    if (listener != null) listener.onInterrupted();
                }

                JSONObject inTrans = sc.optJSONObject("inputTranscription");
                if (inTrans != null) {
                    String txt = inTrans.optString("text", "");
                    if (!txt.isEmpty() && listener != null) {
                        logD("inputTranscription: " + txt);
                        listener.onInputTranscript(txt);
                    }
                }

                JSONObject outTrans = sc.optJSONObject("outputTranscription");
                if (outTrans != null) {
                    String txt = outTrans.optString("text", "");
                    if (!txt.isEmpty() && listener != null) {
                        logD("outputTranscription: " + txt);
                        listener.onOutputText(txt);
                    }
                }

                JSONObject modelTurn = sc.optJSONObject("modelTurn");
                if (modelTurn != null) {
                    JSONArray parts = modelTurn.optJSONArray("parts");
                    if (parts != null) {
                        for (int i = 0; i < parts.length(); i++) {
                            JSONObject part = parts.optJSONObject(i);
                            if (part == null) continue;
                            String txt = part.optString("text", "").trim();
                            if (!txt.isEmpty() && listener != null) {
                                listener.onOutputText(txt);
                            }
                            JSONObject inlineData = part.optJSONObject("inlineData");
                            if (inlineData != null) {
                                String mime = inlineData.optString("mimeType", "");
                                String b64 = inlineData.optString("data", "");
                                if (mime.startsWith("audio/") && !b64.isEmpty() && listener != null) {
                                    byte[] pcm = Base64.getDecoder().decode(b64);
                                    listener.onAudioOutput(pcm);
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Napaka pri parsiranju Live sporočila: " + e.getMessage());
        }
    }

    private static void logD(String msg) {
        try { Log.d(TAG, msg); } catch (Throwable ignored) {}
    }

    private static void logW(String msg) {
        try { Log.w(TAG, msg); } catch (Throwable ignored) {}
    }

    // ==================== Statični gradniki in parserji (enostavno testljivi) ====================

    static String buildWebSocketUrl(String apiKey, boolean useV1Alpha) {
        String base = useV1Alpha ? LIVE_WS_URL_V1ALPHA : LIVE_WS_URL_V1BETA;
        String encodedKey = "";
        try {
            encodedKey = java.net.URLEncoder.encode(apiKey != null ? apiKey.trim() : "", "UTF-8");
        } catch (Exception e) {
            encodedKey = apiKey != null ? apiKey.trim() : "";
        }
        return base + "?key=" + encodedKey;
    }

    static JSONObject buildSetupMessage(
            String liveModel,
            boolean audioOutputEnabled,
            boolean proactiveAudioEnabled,
            String resumptionHandle,
            String activeMiza,
            VoiceOrderModels.VoiceOrderMode mode,
            boolean inTableSelectionScreen,
            List<VoiceOrderModels.CurrentOrderLine> currentLines,
            List<CenikListAdapter.CenikItem> cenik,
            List<MizaTp> mize,
            List<DodatekTp> dodatki,
            String preferredLang,
            boolean hodEnabled
    ) throws Exception {
        String modelPath = (liveModel != null && !liveModel.trim().isEmpty()) ? liveModel.trim() : "gemini-4-live";
        if (!modelPath.startsWith("models/")) {
            modelPath = "models/" + modelPath;
        }

        JSONObject setup = new JSONObject();
        setup.put("model", modelPath);

        // Generation config: native-audio Live modeli (npr. gemini-4-live) zahtevajo responseModalities=["AUDIO"];
        // v tihem načinu (AI_LIVE_AUDIO_OUTPUT=N) prihajajoči PCM zvok preprosto ne predvajamo, prikažemo pa outputAudioTranscription in toolCall.
        JSONObject genConfig = new JSONObject();
        JSONArray modalities = new JSONArray();
        modalities.put("AUDIO");
        genConfig.put("responseModalities", modalities);
        genConfig.put("temperature", 0.1);
        setup.put("generationConfig", genConfig);

        // System instruction (enkrat na začetku seje)
        String sysPrompt = buildLiveSystemInstruction(
                activeMiza, mode, inTableSelectionScreen, currentLines, cenik, mize, dodatki, preferredLang, hodEnabled, audioOutputEnabled
        );
        JSONObject sysObj = new JSONObject();
        sysObj.put("parts", new JSONArray().put(new JSONObject().put("text", sysPrompt)));
        setup.put("systemInstruction", sysObj);

        // Tool declarations za sprotno knjiženje
        setup.put("tools", buildToolDeclarations());

        // Sprotni prepis govora uporabnika in modela (v tihem načinu se prikaže kot besedilo na zaslonu)
        setup.put("inputAudioTranscription", new JSONObject());
        setup.put("outputAudioTranscription", new JSONObject());

        // Drseče okno konteksta (brez 15-min omejitve)
        setup.put("contextWindowCompression", new JSONObject().put("slidingWindow", new JSONObject()));

        // Session resumption za odpornost na kratke prekinitve Wi-Fi
        JSONObject sr = new JSONObject();
        if (resumptionHandle != null && !resumptionHandle.isEmpty()) {
            sr.put("handle", resumptionHandle);
        }
        setup.put("sessionResumption", sr);

        // Proactive audio (ignoriranje ozadja/šuma sosednjih miz)
        if (proactiveAudioEnabled) {
            setup.put("proactivity", new JSONObject().put("proactiveAudio", true));
        }

        return new JSONObject().put("setup", setup);
    }

    static JSONArray buildToolDeclarations() throws Exception {
        JSONArray decls = new JSONArray();

        // 1. select_table
        JSONObject selectTableProps = new JSONObject();
        selectTableProps.put("target_miza", new JSONObject().put("type", "STRING").put("description", "Ime ali številka mize, npr. 'Miza 12'"));
        selectTableProps.put("mode", new JSONObject().put("type", "STRING").put("description", "'new' za novo naročilo ali 'continue' za nadaljevanje"));
        decls.put(new JSONObject()
                .put("name", "select_table")
                .put("description", "Odpre ali preklopi na izbrano mizo.")
                .put("parameters", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", selectTableProps)
                        .put("required", new JSONArray().put("target_miza"))));

        // 2. add_items
        JSONObject addItemProps = new JSONObject();
        addItemProps.put("nivo4Id", new JSONObject().put("type", "INTEGER").put("description", "Točen nivo4Id artikla iz CENIK-a"));
        addItemProps.put("naziv", new JSONObject().put("type", "STRING").put("description", "Točen naziv artikla iz CENIK-a"));
        addItemProps.put("kolicina", new JSONObject().put("type", "NUMBER").put("description", "Količina (privzeto 1)"));
        addItemProps.put("ep", new JSONObject().put("type", "NUMBER").put("description", "Mera/polnjenje za lestvične artikle (npr. 0.03, 0.05), sicer 0"));
        addItemProps.put("hod", new JSONObject().put("type", "STRING").put("description", "Hod ('1', '2', '3') ali prazen niz"));
        addItemProps.put("opomba", new JSONObject().put("type", "STRING").put("description", "Kratka opomba, npr. 'brez ledu', 'medium'"));
        addItemProps.put("gostSt", new JSONObject().put("type", "INTEGER").put("description", "Zaporedna številka gosta (0 če ni pomembno)"));
        decls.put(new JSONObject()
                .put("name", "add_items")
                .put("description", "Takoj doda artikle iz CENIK-a v osnutek aktivnega naročila (brez shranjevanja v kuhinjo).")
                .put("parameters", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", new JSONObject().put("items", new JSONObject()
                                .put("type", "ARRAY")
                                .put("items", new JSONObject()
                                        .put("type", "OBJECT")
                                        .put("properties", addItemProps)
                                        .put("required", new JSONArray().put("nivo4Id").put("naziv").put("kolicina")))))
                        .put("required", new JSONArray().put("items"))));

        // 3. modify_items
        JSONObject modItemProps = new JSONObject();
        modItemProps.put("matchNivo4Id", new JSONObject().put("type", "INTEGER").put("description", "nivo4Id obstoječe vrstice za popravek/brisanje"));
        modItemProps.put("matchNaziv", new JSONObject().put("type", "STRING").put("description", "Naziv obstoječe vrstice"));
        modItemProps.put("novaKolicina", new JSONObject().put("type", "NUMBER").put("description", "Nova količina (-1 če se ne spreminja)"));
        modItemProps.put("novNivo4Id", new JSONObject().put("type", "INTEGER").put("description", "Nov nivo4Id ob zamenjavi artikla (0 če se ne menja)"));
        modItemProps.put("novNaziv", new JSONObject().put("type", "STRING").put("description", "Nov naziv ob zamenjavi artikla"));
        modItemProps.put("novaOpomba", new JSONObject().put("type", "STRING").put("description", "Nova opomba"));
        modItemProps.put("remove", new JSONObject().put("type", "BOOLEAN").put("description", "true za brisanje/storno vrstice"));
        decls.put(new JSONObject()
                .put("name", "modify_items")
                .put("description", "Popravi, zamenja ali izbriše obstoječo neposlano vrstico v aktivnem naročilu.")
                .put("parameters", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", new JSONObject().put("items", new JSONObject()
                                .put("type", "ARRAY")
                                .put("items", new JSONObject()
                                        .put("type", "OBJECT")
                                        .put("properties", modItemProps)
                                        .put("required", new JSONArray().put("matchNaziv")))))
                        .put("required", new JSONArray().put("items"))));

        // 4. show_suggestions
        JSONObject sugProps = new JSONObject();
        sugProps.put("nivo4Id", new JSONObject().put("type", "INTEGER"));
        sugProps.put("naziv", new JSONObject().put("type", "STRING"));
        sugProps.put("cena", new JSONObject().put("type", "STRING"));
        sugProps.put("kolicina", new JSONObject().put("type", "NUMBER"));
        sugProps.put("ep", new JSONObject().put("type", "NUMBER"));
        sugProps.put("hod", new JSONObject().put("type", "STRING"));
        sugProps.put("opomba", new JSONObject().put("type", "STRING"));
        JSONObject showSugParams = new JSONObject();
        showSugParams.put("reply_text", new JSONObject().put("type", "STRING").put("description", "Kratko vprašanje za natakarja (npr. za mero lestvičnega artikla ali alternativo)"));
        showSugParams.put("suggestions", new JSONObject()
                .put("type", "ARRAY")
                .put("items", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", sugProps)
                        .put("required", new JSONArray().put("nivo4Id").put("naziv"))));
        decls.put(new JSONObject()
                .put("name", "show_suggestions")
                .put("description", "Prikaže predloge gumbov natakarju, ko artikel nima podane mere (LESTVICA) ali ga ni v ceniku.")
                .put("parameters", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", showSugParams)
                        .put("required", new JSONArray().put("reply_text").put("suggestions"))));

        return new JSONArray().put(new JSONObject().put("functionDeclarations", decls));
    }

    static String buildLiveSystemInstruction(
            String activeMiza,
            VoiceOrderModels.VoiceOrderMode mode,
            boolean inTableSelectionScreen,
            List<VoiceOrderModels.CurrentOrderLine> currentLines,
            List<CenikListAdapter.CenikItem> cenik,
            List<MizaTp> mize,
            List<DodatekTp> dodatki,
            String preferredLang,
            boolean hodEnabled,
            boolean audioOutputEnabled
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Si glasovni gostinski POS asistent v živo za aplikacijo RosKasa.\n");
        sb.append("Razumeš slovenščino (sl), angleščino (en) in druge jezike gostov, vključno z gostinskimi okrajšavami.\n");
        if ("en".equalsIgnoreCase(preferredLang)) {
            sb.append("ALWAYS RESPOND IN ENGLISH.\n");
        } else if ("sl".equalsIgnoreCase(preferredLang)) {
            sb.append("VEDNO ODGOVARJAJ V SLOVENŠČINI.\n");
        } else {
            sb.append("Odgovarjaj v slovenščini (ali v jeziku govorca, če govori angleško).\n");
        }
        if (!audioOutputEnabled) {
            sb.append("Deluješ v TIHEM načinu: bodi skrajno jedrnat, za vsako naročilo pokliči ustrezno orodje (add_items / modify_items / select_table / show_suggestions).\n");
        }

        sb.append("\nKONTEKST ZASLONA:\n");
        sb.append("- Zaslon: ").append(inTableSelectionScreen ? "MIZE (izbira mize)" : "NAROČILO (aktivna miza)").append("\n");
        sb.append("- Aktivna miza: ").append((activeMiza != null && !activeMiza.isEmpty()) ? activeMiza : "(ni izbrana)").append("\n");
        sb.append("- Način: ").append(mode == VoiceOrderModels.VoiceOrderMode.NEW ? "NEW (novo naročilo)" : "CONTINUE (nadaljuj naročilo)").append("\n");
        sb.append("- Hodi aktivni (HOD): ").append(hodEnabled ? "DA (1=predjed, 2=glavna jed, 3=sladica)" : "NE").append("\n");

        if (currentLines != null && !currentLines.isEmpty()) {
            sb.append("\nTRENUTNE VRSTICE NA NAROČILU:\n");
            for (VoiceOrderModels.CurrentOrderLine line : currentLines) {
                sb.append("- nivo4Id=").append(line.nivo4Id)
                        .append(" | ").append(line.naziv)
                        .append(" | kol=").append(line.kolicina);
                if (!line.hod.isEmpty()) sb.append(" | hod=").append(line.hod);
                if (!line.dodatniOpis.isEmpty()) sb.append(" | opomba=").append(line.dodatniOpis);
                sb.append(line.poslano ? " [POSLANO]" : " [NOVO]").append("\n");
            }
        }

        if (mize != null && !mize.isEmpty()) {
            sb.append("\nSEZNAM MIZ: ");
            int count = 0;
            for (MizaTp m : mize) {
                if (count++ > 0) sb.append(", ");
                sb.append(m.getNaziv());
                if (count >= 120) break;
            }
            sb.append("\n");
        }

        if (dodatki != null && !dodatki.isEmpty()) {
            sb.append("\nŠIFRANT DODATKOV/OPOMB: ");
            int count = 0;
            for (DodatekTp d : dodatki) {
                if (count++ > 0) sb.append(", ");
                sb.append(d.getDodatekText());
                if (count >= 80) break;
            }
            sb.append("\n");
        }

        sb.append("\nCENIK (nivo4Id|naziv|cena[|LESTVICA:...]):\n");
        if (cenik != null && !cenik.isEmpty()) {
            boolean cena2Aktivna = Globals.getInstance().isCena2Aktivna();
            int added = 0;
            for (int i = 0; i < cenik.size() && added < MAX_CENIK_ITEMS_IN_PROMPT; i++) {
                CenikListAdapter.CenikItem ci = cenik.get(i);
                if (ci == null || ci.niMoznaIzbira) continue;
                java.math.BigDecimal activeCena = (cena2Aktivna && ci.cena2 != null && ci.cena2.compareTo(java.math.BigDecimal.ZERO) > 0)
                        ? ci.cena2
                        : (ci.cena1 != null && ci.cena1.compareTo(java.math.BigDecimal.ZERO) > 0 ? ci.cena1 : ci.cena);
                if (activeCena == null || activeCena.compareTo(java.math.BigDecimal.ZERO) <= 0) continue;

                sb.append(ci.nivo4Id).append("|").append(ci.naziv).append("|")
                        .append(activeCena.toPlainString());
                String lestvica = GeminiVoiceClient.formatLestvicaHint(ci.nacinProdaje, ci.polnjenje);
                if (!lestvica.isEmpty()) {
                    sb.append("|LESTVICA:").append(lestvica);
                }
                sb.append("\n");
                added++;
            }
        }

        sb.append("\nPRAVILA:\n");
        sb.append("1. Uporabi SAMO točen nivo4Id in naziv iz CENIK-a (cene > 0). Nikoli si ne izmisli nivo4Id.\n");
        sb.append("2. Za najden artikel brez oznake LESTVICA (ali ko govorec izrecno pove mero, npr. 0,03 / 0,05 / 0,5) TAKOJ pokliči add_items.\n");
        sb.append("3. Za LESTVIČNI artikel brez podane mere NE kliči add_items – pokliči show_suggestions z vsemi možnostmi ep iz LESTVICA.\n");
        sb.append("4. Če artikla ni v CENIK-u, pokliči show_suggestions z 1-3 najbližjimi alternativami.\n");
        sb.append("5. Za odpiranje ali menjavo mize pokliči select_table.\n");
        sb.append("6. Za popravke/brisanja vrstic pokliči modify_items.\n");
        sb.append("7. Šum, tišino ali pogovor sosednje mize popolnoma ignoriraj.\n");
        return sb.toString();
    }

    static JSONObject buildRealtimeAudioMessage(byte[] pcm16kLeBytes) throws Exception {
        JSONObject audio = new JSONObject();
        audio.put("mimeType", "audio/pcm;rate=16000");
        audio.put("data", Base64.getEncoder().encodeToString(pcm16kLeBytes));
        JSONObject realtimeInput = new JSONObject();
        realtimeInput.put("audio", audio);
        return new JSONObject().put("realtimeInput", realtimeInput);
    }

    static JSONObject buildToolResponseMessage(String callId, String funcName, JSONObject responsePayload) throws Exception {
        JSONObject fr = new JSONObject();
        fr.put("id", callId != null ? callId : "");
        fr.put("name", funcName != null ? funcName : "");
        fr.put("response", responsePayload != null ? responsePayload : new JSONObject().put("ok", true));
        JSONObject toolResp = new JSONObject();
        toolResp.put("functionResponses", new JSONArray().put(fr));
        return new JSONObject().put("toolResponse", toolResp);
    }

    static List<ToolCallRequest> parseToolCalls(JSONObject serverMessage) {
        List<ToolCallRequest> list = new ArrayList<>();
        if (serverMessage == null) return list;
        JSONObject toolCall = serverMessage.optJSONObject("toolCall");
        if (toolCall == null) return list;
        JSONArray fcs = toolCall.optJSONArray("functionCalls");
        if (fcs == null) return list;
        for (int i = 0; i < fcs.length(); i++) {
            JSONObject fc = fcs.optJSONObject(i);
            if (fc == null) continue;
            list.add(new ToolCallRequest(
                    fc.optString("id", ""),
                    fc.optString("name", ""),
                    fc.optJSONObject("args")
            ));
        }
        return list;
    }

    /**
     * Pretvori posamezen Live toolCall v obstoječi VoiceOrderModels.AiActionResult,
     * da se knjiženje in UI obnašata identično kot pri starem REST načinu.
     */
    public static VoiceOrderModels.AiActionResult toolCallToActionResult(ToolCallRequest call, String lang) {
        VoiceOrderModels.AiActionResult result = new VoiceOrderModels.AiActionResult();
        result.lang = "en".equalsIgnoreCase(lang) ? "en" : "sl";
        if (call == null) return result;
        JSONObject args = call.args != null ? call.args : new JSONObject();

        switch (call.name) {
            case "select_table": {
                result.targetMiza = args.optString("target_miza", "").trim();
                String modeStr = args.optString("mode", "").trim().toLowerCase(Locale.US);
                if ("new".equals(modeStr) || "novo".equals(modeStr)) {
                    result.mode = VoiceOrderModels.VoiceOrderMode.NEW;
                } else if ("continue".equals(modeStr) || "nadaljuj".equals(modeStr)) {
                    result.mode = VoiceOrderModels.VoiceOrderMode.CONTINUE;
                }
                result.status = result.targetMiza.isEmpty() ? "NO_ACTION" : "BOOKED";
                break;
            }
            case "add_items": {
                JSONArray items = args.optJSONArray("items");
                if (items != null) {
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject o = items.optJSONObject(i);
                        if (o == null) continue;
                        int nivo4Id = o.optInt("nivo4Id", 0);
                        String naziv = o.optString("naziv", "").trim();
                        double kol = o.optDouble("kolicina", 1.0);
                        double ep = o.optDouble("ep", 0.0);
                        String hod = o.optString("hod", "").trim();
                        String opomba = o.optString("opomba", "").trim();
                        int gostSt = o.optInt("gostSt", 0);
                        if (nivo4Id > 0 || !naziv.isEmpty()) {
                            result.addItems.add(new VoiceOrderModels.AiOrderItem(nivo4Id, naziv, kol, ep, hod, opomba, gostSt));
                        }
                    }
                }
                result.status = result.addItems.isEmpty() ? "NO_ACTION" : "BOOKED";
                break;
            }
            case "modify_items": {
                JSONArray items = args.optJSONArray("items");
                if (items != null) {
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject o = items.optJSONObject(i);
                        if (o == null) continue;
                        VoiceOrderModels.AiModifyItem m = new VoiceOrderModels.AiModifyItem();
                        m.matchNivo4Id = o.optInt("matchNivo4Id", 0);
                        m.matchNaziv = o.optString("matchNaziv", "").trim();
                        m.novaKolicina = o.optDouble("novaKolicina", -1.0);
                        m.novNivo4Id = o.optInt("novNivo4Id", 0);
                        m.novNaziv = o.optString("novNaziv", "").trim();
                        m.novaOpomba = o.isNull("novaOpomba") ? null : o.optString("novaOpomba", null);
                        m.remove = o.optBoolean("remove", false);
                        if (m.matchNivo4Id > 0 || !m.matchNaziv.isEmpty()) {
                            result.modifyItems.add(m);
                        }
                    }
                }
                result.status = result.modifyItems.isEmpty() ? "NO_ACTION" : "BOOKED";
                break;
            }
            case "show_suggestions": {
                result.replyText = args.optString("reply_text", "").trim();
                JSONArray sugs = args.optJSONArray("suggestions");
                if (sugs != null) {
                    for (int i = 0; i < sugs.length(); i++) {
                        JSONObject o = sugs.optJSONObject(i);
                        if (o == null) continue;
                        int nivo4Id = o.optInt("nivo4Id", 0);
                        String naziv = o.optString("naziv", "").trim();
                        String cena = o.optString("cena", "").trim();
                        double kol = o.optDouble("kolicina", 1.0);
                        double ep = o.optDouble("ep", 0.0);
                        String hod = o.optString("hod", "").trim();
                        String opomba = o.optString("opomba", "").trim();
                        if (nivo4Id > 0 && !naziv.isEmpty()) {
                            result.suggestions.add(new VoiceOrderModels.AiSuggestion(nivo4Id, naziv, cena, kol, ep, hod, opomba));
                        }
                    }
                }
                result.status = "NEEDS_CLARIFICATION";
                break;
            }
            default:
                result.status = "NO_ACTION";
                break;
        }
        return result;
    }
}
