package si.ros.RosKasa.ai;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import si.ros.RosKasa.Globals;

import static org.junit.Assert.*;

public class GeminiLiveVoiceClientTest {

    @Test
    public void testMobIniLiveParametersToggleOldAndNewMode() {
        Globals g = Globals.getInstance();

        // Preklop na novi Live WebSocket način (tihi način privzeto N)
        g.mobIniRead("{"
                + "\"AI_LIVE_AUDIO_MODE\":\"live_ws\","
                + "\"AI_GEMINI_MODEL\":\"gemini-3.8-flash\","
                + "\"AI_GEMINI_LIVE_MODEL\":\"gemini-4-live\","
                + "\"AI_LIVE_AUDIO_OUTPUT\":\"N\","
                + "\"AI_LIVE_PROACTIVE_AUDIO\":\"D\""
                + "}");

        assertTrue(g.isAiLiveWsMode());
        assertEquals("live_ws", g.getAiLiveAudioMode());
        assertEquals("gemini-3.8-flash", g.getAiGeminiModel());
        assertEquals("gemini-4-live", g.getAiGeminiLiveModel());
        assertFalse(g.isAiLiveAudioOutput());
        assertTrue(g.isAiLiveProactiveAudio());

        // Preklop nazaj na stari REST VAD način (model za stari način ostane nedotaknjen)
        g.mobIniRead("{\"AI_LIVE_AUDIO_MODE\":\"vad\",\"AI_LIVE_AUDIO_OUTPUT\":\"D\"}");
        assertFalse(g.isAiLiveWsMode());
        assertEquals("vad", g.getAiLiveAudioMode());
        assertEquals("gemini-3.8-flash", g.getAiGeminiModel());
        assertTrue(g.isAiLiveAudioOutput());
    }

    @Test
    public void testBuildSetupMessageSilentVsAudioMode() throws Exception {
        JSONObject silentRoot = GeminiLiveVoiceClient.buildSetupMessage(
                "gemini-4-live",
                false,
                true,
                "handle-123",
                "Miza 7",
                VoiceOrderModels.VoiceOrderMode.CONTINUE,
                false,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                "sl",
                true
        );

        JSONObject setup = silentRoot.getJSONObject("setup");
        assertEquals("models/gemini-4-live", setup.getString("model"));
        assertEquals("AUDIO", setup.getJSONObject("generationConfig").getJSONArray("responseModalities").getString(0));
        assertTrue(setup.has("inputAudioTranscription"));
        assertTrue(setup.has("outputAudioTranscription"));
        assertTrue(setup.getJSONObject("proactivity").getBoolean("proactiveAudio"));
        assertEquals("handle-123", setup.getJSONObject("sessionResumption").getString("handle"));
        assertTrue(setup.has("contextWindowCompression"));

        String v1betaUrl = GeminiLiveVoiceClient.buildWebSocketUrl("AIzaTestKey", false);
        assertTrue(v1betaUrl.contains("v1beta.GenerativeService.BidiGenerateContent?key=AIzaTestKey"));
        String v1alphaUrl = GeminiLiveVoiceClient.buildWebSocketUrl("AIzaTestKey", true);
        assertTrue(v1alphaUrl.contains("v1alpha.GenerativeService.BidiGenerateContent?key=AIzaTestKey"));

        JSONArray tools = setup.getJSONArray("tools");
        JSONArray decls = tools.getJSONObject(0).getJSONArray("functionDeclarations");
        assertEquals(4, decls.length());

        // Audio izhod vklopljen
        JSONObject audioRoot = GeminiLiveVoiceClient.buildSetupMessage(
                "models/gemini-4-live",
                true,
                false,
                null,
                "Miza 7",
                VoiceOrderModels.VoiceOrderMode.NEW,
                true,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                "en",
                false
        );
        JSONObject audioSetup = audioRoot.getJSONObject("setup");
        assertEquals("models/gemini-4-live", audioSetup.getString("model"));
        assertEquals("AUDIO", audioSetup.getJSONObject("generationConfig").getJSONArray("responseModalities").getString(0));
        assertTrue(audioSetup.has("outputAudioTranscription"));
        assertFalse(audioSetup.has("proactivity"));
    }

    @Test
    public void testBuildRealtimeAudioAndToolResponseMessages() throws Exception {
        byte[] pcm = new byte[]{1, 2, 3, 4};
        JSONObject audioMsg = GeminiLiveVoiceClient.buildRealtimeAudioMessage(pcm);
        JSONObject audio = audioMsg.getJSONObject("realtimeInput").getJSONObject("audio");
        assertEquals("audio/pcm;rate=16000", audio.getString("mimeType"));
        assertFalse(audio.getString("data").isEmpty());

        JSONObject respMsg = GeminiLiveVoiceClient.buildToolResponseMessage(
                "call-42", "add_items", new JSONObject().put("booked", 2)
        );
        JSONObject fr = respMsg.getJSONObject("toolResponse").getJSONArray("functionResponses").getJSONObject(0);
        assertEquals("call-42", fr.getString("id"));
        assertEquals("add_items", fr.getString("name"));
        assertEquals(2, fr.getJSONObject("response").getInt("booked"));
    }

    @Test
    public void testParseToolCallsAndConvertToActionResult() throws Exception {
        String raw = "{"
                + "\"toolCall\":{"
                + "  \"functionCalls\":["
                + "    {\"id\":\"fc-1\",\"name\":\"add_items\",\"args\":{\"items\":["
                + "      {\"nivo4Id\":1001,\"naziv\":\"COCA COLA 0.25\",\"kolicina\":2,\"ep\":0,\"hod\":\"\",\"opomba\":\"brez ledu\",\"gostSt\":1}"
                + "    ]}},"
                + "    {\"id\":\"fc-2\",\"name\":\"show_suggestions\",\"args\":{"
                + "      \"reply_text\":\"Katero mero za Gin – 0,03 ali 0,05?\","
                + "      \"suggestions\":[{\"nivo4Id\":3001,\"naziv\":\"GIN\",\"cena\":\"4.50\",\"kolicina\":1,\"ep\":0.03}]"
                + "    }}"
                + "  ]"
                + "}}";

        List<GeminiLiveVoiceClient.ToolCallRequest> calls = GeminiLiveVoiceClient.parseToolCalls(new JSONObject(raw));
        assertEquals(2, calls.size());

        VoiceOrderModels.AiActionResult addRes = GeminiLiveVoiceClient.toolCallToActionResult(calls.get(0), "sl");
        assertEquals("BOOKED", addRes.status);
        assertEquals(1, addRes.addItems.size());
        assertEquals(1001, addRes.addItems.get(0).nivo4Id);
        assertEquals(2.0, addRes.addItems.get(0).kolicina, 0.001);
        assertEquals("brez ledu", addRes.addItems.get(0).opomba);

        VoiceOrderModels.AiActionResult sugRes = GeminiLiveVoiceClient.toolCallToActionResult(calls.get(1), "sl");
        assertEquals("NEEDS_CLARIFICATION", sugRes.status);
        assertEquals(1, sugRes.suggestions.size());
        assertEquals(0.03, sugRes.suggestions.get(0).ep, 0.0001);
        assertTrue(sugRes.replyText.contains("Gin"));
    }

    @Test
    public void testHandleServerMessageEvents() {
        AtomicBoolean setupCalled = new AtomicBoolean(false);
        AtomicBoolean interruptedCalled = new AtomicBoolean(false);
        AtomicReference<String> transcriptRef = new AtomicReference<>("");
        AtomicReference<String> outputTextRef = new AtomicReference<>("");
        AtomicReference<GeminiLiveVoiceClient.ToolCallRequest> toolRef = new AtomicReference<>(null);

        GeminiLiveVoiceClient client = new GeminiLiveVoiceClient(new GeminiLiveVoiceClient.Listener() {
            @Override public void onSetupComplete() { setupCalled.set(true); }
            @Override public void onInputTranscript(String text) { transcriptRef.set(text); }
            @Override public void onOutputText(String text) { outputTextRef.set(text); }
            @Override public void onAudioOutput(byte[] pcm24kBytes) {}
            @Override public void onInterrupted() { interruptedCalled.set(true); }
            @Override public void onToolCall(GeminiLiveVoiceClient.ToolCallRequest call) { toolRef.set(call); }
            @Override public void onConnectionError(String message, boolean beforeSetupComplete) {}
            @Override public void onClosed(int code, String reason) {}
        });

        client.handleServerMessage("{\"setupComplete\":{}}");
        assertTrue(setupCalled.get());

        client.handleServerMessage("{\"serverContent\":{\"inputTranscription\":{\"text\":\"dve kavi\"},\"interrupted\":true}}");
        assertEquals("dve kavi", transcriptRef.get());
        assertTrue(interruptedCalled.get());

        client.handleServerMessage("{\"serverContent\":{\"modelTurn\":{\"parts\":[{\"text\":\"Poknjiženo.\"}]}}}");
        assertEquals("Poknjiženo.", outputTextRef.get());

        client.handleServerMessage("{\"toolCall\":{\"functionCalls\":[{\"id\":\"t1\",\"name\":\"select_table\",\"args\":{\"target_miza\":\"Miza 12\",\"mode\":\"new\"}}]}}");
        assertNotNull(toolRef.get());
        assertEquals("select_table", toolRef.get().name);
        VoiceOrderModels.AiActionResult tblRes = GeminiLiveVoiceClient.toolCallToActionResult(toolRef.get(), "sl");
        assertEquals("Miza 12", tblRes.targetMiza);
        assertEquals(VoiceOrderModels.VoiceOrderMode.NEW, tblRes.mode);
    }
}
