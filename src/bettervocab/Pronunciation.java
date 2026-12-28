package bettervocab;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/** Reuse one offline voice until the game exits and closes the pipe. */
final class Pronunciation {
    private static final String SCRIPT = String.join("\n",
            "$ErrorActionPreference = 'Stop'",
            "Add-Type -AssemblyName System.Speech",
            "$speaker = New-Object System.Speech.Synthesis.SpeechSynthesizer",
            "$english = $speaker.GetInstalledVoices() | Where-Object {",
            "    $_.Enabled -and $_.VoiceInfo.Culture.TwoLetterISOLanguageName -eq 'en'",
            "} | Select-Object -First 1",
            "if (!$english) { throw 'No English speech voice installed' }",
            "$speaker.SelectVoice($english.VoiceInfo.Name)",
            "$reader = [IO.StreamReader]::new([Console]::OpenStandardInput(), [Text.Encoding]::UTF8)",
            "[Console]::Write('.')",
            "while ($null -ne ($word = $reader.ReadLine())) {",
            "    $speaker.SpeakAsyncCancelAll()",
            "    [void]$speaker.SpeakAsync($word)",
            "}",
            "$speaker.Dispose()");

    private static final BlockingQueue<String> pending = new ArrayBlockingQueue<>(1);
    private static volatile boolean available = System.getProperty("os.name").startsWith("Windows");
    private static boolean started;

    static boolean available() { return available; }

    static void speak(String word) {
        if (!available) return;
        // Keep only the latest click while Windows loads the voice.
        pending.poll();
        pending.offer(word);
        if (started) return;
        Thread worker = new Thread(Pronunciation::run, "BetterVocab speech");
        worker.setDaemon(true);
        worker.start();
        started = true;
    }

    private static void run() {
        try {
            Process voice = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-WindowStyle", "Hidden", "-Command", SCRIPT)
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            try (OutputStream input = voice.getOutputStream()) {
                if (voice.getInputStream().read() < 0) throw new IOException("无法初始化英语语音");
                while (true) {
                    input.write((pending.take() + "\n").getBytes(StandardCharsets.UTF_8));
                    input.flush();
                }
            } finally {
                voice.destroy();
            }
        } catch (IOException failure) {
            failure.printStackTrace();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            available = false;
        }
    }
}
