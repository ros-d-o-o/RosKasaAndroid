package si.ros.RosKasa.ai;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.util.Log;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Predvajalnik surovega 24 kHz / 16-bit mono PCM zvoka iz Gemini Live API.
 * Uporablja USAGE_VOICE_COMMUNICATION za združljivost z Android AcousticEchoCanceler (barge-in).
 */
public class LiveAudioPlayer {

    private static final String TAG = "LiveAudioPlayer";
    public static final int OUTPUT_SAMPLE_RATE = 24000;

    private final BlockingQueue<byte[]> queue = new LinkedBlockingQueue<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile AudioTrack audioTrack;
    private Thread playbackThread;

    public synchronized void start() {
        if (running.get()) return;
        int minBuf = AudioTrack.getMinBufferSize(
                OUTPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        if (minBuf <= 0) {
            Log.w(TAG, "AudioTrack ni podprt na tej napravi.");
            return;
        }
        int bufSize = Math.max(minBuf * 2, OUTPUT_SAMPLE_RATE / 2);

        try {
            audioTrack = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(OUTPUT_SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bufSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            audioTrack.play();
            running.set(true);
            playbackThread = new Thread(this::playbackLoop, "RosKasa-LiveAudioOut");
            playbackThread.start();
        } catch (Exception e) {
            Log.e(TAG, "Napaka pri zagonu AudioTrack", e);
            stop();
        }
    }

    public void enqueuePcm(byte[] pcm24kBytes) {
        if (!running.get() || pcm24kBytes == null || pcm24kBytes.length == 0) return;
        queue.offer(pcm24kBytes);
    }

    /**
     * Takoj prekine predvajanje in izprazni medpomnilnik (ob barge-in prekinitvi uporabnika).
     */
    public void interruptAndClear() {
        queue.clear();
        AudioTrack track = audioTrack;
        if (track != null) {
            try {
                track.pause();
                track.flush();
                track.play();
            } catch (Exception ignored) {}
        }
    }

    private void playbackLoop() {
        while (running.get()) {
            try {
                byte[] data = queue.take();
                AudioTrack track = audioTrack;
                if (track != null && running.get()) {
                    track.write(data, 0, data.length);
                }
            } catch (InterruptedException ie) {
                break;
            } catch (Exception e) {
                Log.w(TAG, "Napaka pri predvajanju PCM: " + e.getMessage());
            }
        }
    }

    public synchronized void stop() {
        running.set(false);
        queue.clear();
        if (playbackThread != null) {
            playbackThread.interrupt();
            playbackThread = null;
        }
        if (audioTrack != null) {
            try {
                audioTrack.stop();
            } catch (Exception ignored) {}
            try {
                audioTrack.release();
            } catch (Exception ignored) {}
            audioTrack = null;
        }
    }
}
