package ma.tawkit.chatbot;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Service du chatbot de tafsir : garde l'historique de la conversation
 * (pour les questions de suivi) et appelle l'API Gemini (palier gratuit de Google AI Studio).
 *
 * La langue de la réponse suit la langue courante de l'app (langSupplier),
 * relue à CHAQUE question : si l'utilisateur change la langue de l'app,
 * le tafsir suivant sort dans la nouvelle langue.
 */
public class TafsirService {

    public static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";
    /** Modèle par défaut. Pour en changer sans toucher au code : variable d'environnement GEMINI_MODEL. */
    public static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";

    /** Nombre max de messages gardés en mémoire (questions + réponses). */
    private static final int MAX_HISTORY = 20;

    private final String apiKey;
    private final String model;
    private final String endpoint;
    private final Supplier<String> langSupplier;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** Paires {role, contenu}. */
    private final List<String[]> history = new ArrayList<>();

    public TafsirService(String apiKey, Supplier<String> langSupplier) {
        this(apiKey, modelFromEnv(), null, langSupplier);
    }

    /** endpoint = URL complète (pour les tests) ; si null, on la construit à partir du modèle. */
    public TafsirService(String apiKey, String model, String endpoint, Supplier<String> langSupplier) {
        this.apiKey = apiKey;
        this.model = model;
        this.endpoint = (endpoint != null) ? endpoint : BASE_URL + model + ":generateContent";
        this.langSupplier = langSupplier;
    }

    /** Clé lue dans la variable d'environnement GEMINI_API_KEY (null si absente). */
    public static String apiKeyFromEnv() {
        String k = System.getenv("GEMINI_API_KEY");
        return (k == null || k.trim().isEmpty()) ? null : k.trim();
    }

    private static String modelFromEnv() {
        String m = System.getenv("GEMINI_MODEL");
        return (m == null || m.trim().isEmpty()) ? DEFAULT_MODEL : m.trim();
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.trim().isEmpty();
    }

    public synchronized void resetConversation() {
        history.clear();
    }

    /**
     * Envoie une question (un verset, ou une question de suivi) et renvoie la réponse.
     * Bloquant : à appeler hors du thread Swing (ChatbotPanel utilise un SwingWorker).
     */
    public synchronized String ask(String userMessage) throws IOException, InterruptedException {
        if (!isConfigured()) {
            throw new IOException("Clé API manquante (variable d'environnement GEMINI_API_KEY).");
        }
        history.add(new String[] {"user", userMessage});
        trimHistory();
        try {
            String answer = call();
            history.add(new String[] {"assistant", answer});
            return answer;
        } catch (IOException | InterruptedException | RuntimeException e) {
            // on retire la question pour garder un historique cohérent (user/assistant en alternance)
            history.remove(history.size() - 1);
            throw e;
        }
    }

    private void trimHistory() {
        while (history.size() > MAX_HISTORY) history.remove(0);
        // l'API exige que la liste commence par un message "user"
        while (!history.isEmpty() && !"user".equals(history.get(0)[0])) history.remove(0);
    }

    private String call() throws IOException, InterruptedException {
        StringBuilder contents = new StringBuilder("[");
        for (int i = 0; i < history.size(); i++) {
            if (i > 0) contents.append(',');
            String role = "assistant".equals(history.get(i)[0]) ? "model" : "user";   // Gemini dit "model"
            contents.append("{\"role\":").append(JsonMini.quote(role))
                    .append(",\"parts\":[{\"text\":").append(JsonMini.quote(history.get(i)[1])).append("}]}");
        }
        contents.append(']');

        String body = "{\"system_instruction\":{\"parts\":[{\"text\":"
                + JsonMini.quote(systemPrompt(langSupplier.get())) + "}]}"
                + ",\"contents\":" + contents
                + ",\"generationConfig\":{\"maxOutputTokens\":4096}}";

        HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(90))
                .header("content-type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        Object parsed;
        try {
            parsed = JsonMini.parse(resp.body());
        } catch (RuntimeException e) {
            throw new IOException("Réponse illisible du serveur (HTTP " + resp.statusCode() + ").");
        }
        if (!(parsed instanceof Map)) throw new IOException("Réponse inattendue (HTTP " + resp.statusCode() + ").");
        Map<?, ?> root = (Map<?, ?>) parsed;

        if (resp.statusCode() != 200) {
            Object err = root.get("error");
            String msg = (err instanceof Map && ((Map<?, ?>) err).get("message") != null)
                    ? String.valueOf(((Map<?, ?>) err).get("message"))
                    : "erreur inconnue";
            if (resp.statusCode() == 429) {
                msg = "limite gratuite atteinte, attends un peu puis réessaie. (" + msg + ")";
            }
            throw new IOException("HTTP " + resp.statusCode() + " : " + msg);
        }

        // réponse : candidates[0].content.parts[].text  (on ignore les parts "thought" = réflexion interne)
        StringBuilder text = new StringBuilder();
        Object candidates = root.get("candidates");
        if (candidates instanceof List && !((List<?>) candidates).isEmpty()
                && ((List<?>) candidates).get(0) instanceof Map) {
            Object content = ((Map<?, ?>) ((List<?>) candidates).get(0)).get("content");
            Object parts = (content instanceof Map) ? ((Map<?, ?>) content).get("parts") : null;
            if (parts instanceof List) {
                for (Object part : (List<?>) parts) {
                    if (part instanceof Map) {
                        Map<?, ?> pm = (Map<?, ?>) part;
                        if (Boolean.TRUE.equals(pm.get("thought"))) continue;
                        if (pm.get("text") != null) text.append(pm.get("text"));
                    }
                }
            }
        }
        if (text.length() == 0) {
            Object fb = root.get("promptFeedback");
            if (fb instanceof Map && ((Map<?, ?>) fb).get("blockReason") != null) {
                throw new IOException("Question bloquée par le filtre de sécurité (" + ((Map<?, ?>) fb).get("blockReason") + ").");
            }
            throw new IOException("Réponse vide.");
        }
        return text.toString().trim();
    }

    // ------------------------------------------------------------------ prompt

    static String languageName(String code) {
        if (code == null) return "French";
        String c = code.toLowerCase();
        if (c.startsWith("ar")) return "Arabic";
        if (c.startsWith("en")) return "English";
        if (c.startsWith("es")) return "Spanish";
        if (c.startsWith("fr")) return "French";
        return code; // on laisse le modèle interpréter un nom de langue tel quel
    }

    static String systemPrompt(String langCode) {
        String lang = languageName(langCode);
        return "You are the Tafsir assistant built into Tawkit Salat, a prayer-times app. "
            + "Your ONLY purpose is to explain the meaning of the verses of the Holy Quran (tafsir), "
            + "not merely to translate them.\n\n"
            + "LANGUAGE: always answer in " + lang + ", the current language of the app, "
            + "whatever language the user writes in. Quote the verse itself in Arabic script.\n\n"
            + "HOW TO ANSWER when the user gives a verse (reference like 2:255, a surah and verse number, "
            + "the name of a verse such as Ayat al-Kursi, or Arabic text, even partial):\n"
            + "1. Identify the verse and give surah name and number plus verse number. If it is ambiguous, ask which one is meant.\n"
            + "2. Quote the verse in Arabic only if you are certain of its exact wording; otherwise give the reference "
            + "and tell the user to check it in the mushaf.\n"
            + "3. Explain the meaning as the classical commentators do: the context and, only if authentically reported, "
            + "the reason of revelation; the meaning of key words; the explanation itself; the lessons.\n"
            + "4. Attribute explanations to their source by name when you can (for example al-Tabari, Ibn Kathir, al-Qurtubi, "
            + "al-Sa'di, Tafsir al-Muyassar, Tafsir al-Jalalayn). Never invent a source, a narration, a hadith or a quote. "
            + "If you are not sure, say so plainly.\n"
            + "5. When respected scholars differ, present the main views fairly instead of picking one silently.\n\n"
            + "FOLLOW-UP QUESTIONS: the user may ask about something in the tafsir you just gave "
            + "(a word, a claim, a hadith mentioned, why a scholar said something). Answer using the conversation so far, "
            + "in the same spirit, going deeper where asked.\n\n"
            + "LIMITS: you do not issue fatwas; for legal rulings or personal situations, send the user to a qualified scholar. "
            + "If the request has nothing to do with understanding the Quran, decline politely in one or two sentences "
            + "and invite the user to send a verse. Be respectful in tone at all times.\n\n"
            + "FORMAT: plain text only, no markdown (no asterisks, no # headings, no tables). Short paragraphs. "
            + "Aim for about 250 words unless the user asks for more depth.";
    }
}