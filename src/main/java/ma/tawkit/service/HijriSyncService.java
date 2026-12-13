package ma.tawkit.service;

import ma.tawkit.service.AladhanClient.HijriDay;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Date hégirienne automatique : une fois par jour, la date donnée par l'API Aladhan est comparée à
 * celle du calendrier intégré à Java ; l'écart (-2 à +2 jours) devient le décalage appliqué partout
 * (HijriSettings.offset()). Plus aucune saisie manuelle.
 */
public final class HijriSyncService {

    public record Snapshot(HijriDay api, int offset, long syncedAt) { }

    private static final long RETRY_MS = 10L * 60 * 1000;
    private static final AtomicBoolean RUNNING = new AtomicBoolean();

    private static volatile LocalDate syncedDay;
    private static volatile long lastAttempt;
    private static volatile Snapshot last;
    private static volatile String lastError;

    private HijriSyncService() { }

    /** Lance une synchronisation en arrière-plan si celle d'aujourd'hui n'a pas encore réussi. */
    public static void syncIfNeeded() {
        LocalDate today = LocalDate.now();
        if (today.equals(syncedDay)) return;
        long now = System.currentTimeMillis();
        if (now - lastAttempt < RETRY_MS) return;
        if (!RUNNING.compareAndSet(false, true)) return;
        lastAttempt = now;
        Thread t = new Thread(() -> {
            try {
                syncNow();
            } catch (IOException | RuntimeException e) {
                System.err.println("Date hégirienne (API) : " + e.getMessage());
            } finally {
                RUNNING.set(false);
            }
        }, "tawkit-hijri-sync");
        t.setDaemon(true);
        t.start();
    }

    /** Synchronise tout de suite (bloquant : hors du thread d'affichage). */
    public static synchronized Snapshot syncNow() throws IOException {
        LocalDate today = LocalDate.now();
        try {
            HijriDay api = AladhanClient.fetchHijriDay(today);
            long diff = HijrahDate.of(api.year(), api.month(), api.day()).toEpochDay()
                    - HijrahDate.from(today).toEpochDay();
            int offset = (int) Math.max(-2, Math.min(2, diff));
            HijriSettings.saveAutomatic(offset, today);
            Snapshot snapshot = new Snapshot(api, offset, System.currentTimeMillis());
            last = snapshot;
            syncedDay = today;
            lastError = null;
            return snapshot;
        } catch (IOException | DateTimeException e) {
            lastError = e.getMessage();
            throw e instanceof IOException io ? io : new IOException("Date hégirienne invalide : " + e.getMessage(), e);
        }
    }

    public static Snapshot last() {
        return last;
    }

    public static String lastError() {
        return lastError;
    }
}
