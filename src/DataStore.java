import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class DataStore {
    public static class Animal {
        public final int id;
        public final String category;
        public final String nameRu, nameUz, nameEn;
        public final String ageRu, ageUz, ageEn;
        public final boolean hypoallergenic;
        public final List<String> traitsRu, traitsUz, traitsEn;
        public final String storyRu, storyUz, storyEn;
        public final String photoUrl;

        public Animal(int id, String category,
                      String nameRu, String nameUz, String nameEn,
                      String ageRu, String ageUz, String ageEn,
                      boolean hypoallergenic,
                      List<String> traitsRu, List<String> traitsUz, List<String> traitsEn,
                      String storyRu, String storyUz, String storyEn,
                      String photoUrl) {
            this.id = id;
            this.category = category;
            this.nameRu = nameRu; this.nameUz = nameUz; this.nameEn = nameEn;
            this.ageRu = ageRu; this.ageUz = ageUz; this.ageEn = ageEn;
            this.hypoallergenic = hypoallergenic;
            this.traitsRu = traitsRu; this.traitsUz = traitsUz; this.traitsEn = traitsEn;
            this.storyRu = storyRu; this.storyUz = storyUz; this.storyEn = storyEn;
            this.photoUrl = photoUrl;
        }

        public String toJson() {
            return "{"
                    + "\"id\":" + id + ","
                    + "\"category\":" + jsonStr(category) + ","
                    + "\"name\":{\"ru\":" + jsonStr(nameRu) + ",\"uz\":" + jsonStr(nameUz) + ",\"en\":" + jsonStr(nameEn) + "},"
                    + "\"age\":{\"ru\":" + jsonStr(ageRu) + ",\"uz\":" + jsonStr(ageUz) + ",\"en\":" + jsonStr(ageEn) + "},"
                    + "\"hypoallergenic\":" + hypoallergenic + ","
                    + "\"traits\":{\"ru\":" + jsonList(traitsRu) + ",\"uz\":" + jsonList(traitsUz) + ",\"en\":" + jsonList(traitsEn) + "},"
                    + "\"story\":{\"ru\":" + jsonStr(storyRu) + ",\"uz\":" + jsonStr(storyUz) + ",\"en\":" + jsonStr(storyEn) + "},"
                    + "\"photoUrl\":" + jsonStr(photoUrl)
                    + "}";
        }
    }

    public static class Submission {
        public final int id;
        public final String createdAt;
        public final String payloadJson;

        public Submission(int id, String createdAt, String payloadJson) {
            this.id = id;
            this.createdAt = createdAt;
            this.payloadJson = payloadJson;
        }

        public String toJson() {
            return "{\"id\":" + id + ",\"createdAt\":" + jsonStr(createdAt) + ",\"data\":" + payloadJson + "}";
        }
    }


    private final List<Animal> animals = new CopyOnWriteArrayList<>();
    private final List<Submission> surveys = new CopyOnWriteArrayList<>();
    private final List<Submission> commercialRequests = new CopyOnWriteArrayList<>();
    private final AtomicInteger animalSeq = new AtomicInteger(10);
    private final AtomicInteger surveySeq = new AtomicInteger(10);
    private final AtomicInteger commercialSeq = new AtomicInteger(10);
    private final Path dataDir = Paths.get("data");

    public DataStore() {
        seedAnimals();
        try {
            Files.createDirectories(dataDir);
        } catch (IOException ignored) {
        }
        loadExistingLogs();
    }

    private void loadExistingLogs() {
        loadLogFile("surveys.jsonl", surveys, surveySeq);
        loadLogFile("commercial.jsonl", commercialRequests, commercialSeq);
    }

    private void loadLogFile(String fileName, List<Submission> target, AtomicInteger seq) {
        Path file = dataDir.resolve(fileName);
        if (!Files.exists(file)) return;
        int maxId = 0;
        try (BufferedReader br = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                int id = extractIntField(trimmed, "\"id\":", target.size() + 1);
                String createdAt = extractStringField(trimmed, "\"createdAt\":\"", Instant.now().toString());
                String dataJson = extractDataObject(trimmed);
                target.add(new Submission(id, createdAt, dataJson));
                if (id > maxId) maxId = id;
            }
        } catch (IOException ignored) {
        }
        seq.set(Math.max(maxId + 1, target.size() + 1));
    }

    private int extractIntField(String json, String key, int fallback) {
        int idx = json.indexOf(key);
        if (idx < 0) return fallback;
        int start = idx + key.length();
        int end = start;
        while (end < json.length() && Character.isDigit(json.charAt(end))) {
            end++;
        }
        if (start == end) return fallback;
        try {
            return Integer.parseInt(json.substring(start, end));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private String extractStringField(String json, String key, String fallback) {
        int idx = json.indexOf(key);
        if (idx < 0) return fallback;
        int start = idx + key.length();
        int end = json.indexOf('"', start);
        if (end < 0) return fallback;
        return json.substring(start, end);
    }

    private String extractDataObject(String json) {
        String key = "\"data\":";
        int idx = json.indexOf(key);
        if (idx < 0) return "{}";
        int start = json.indexOf('{', idx + key.length());
        if (start < 0) return "{}";
        int depth = 0;
        boolean inQuotes = false;
        boolean escaped = false;
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\') {
                escaped = true;
                continue;
            }
            if (c == '"') {
                inQuotes = !inQuotes;
                continue;
            }
            if (!inQuotes) {
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        return json.substring(start, i + 1);
                    }
                }
            }
        }
        return "{}";
    }

    private void seedAnimals() {
        animals.add(new Animal(
                1, "other",
                "Пух", "Pux", "Pukh",
                "2 года", "2 yosh", "2 years",
                true,
                List.of("Спокойный", "Тактильный", "Любит детей"),
                List.of("Xotirjam", "Taktil", "Bolalarni yaxshi ko‘radi"),
                List.of("Calm", "Tactile", "Kid-friendly"),
                "Кролик, спасённый после городских праздников. Мягкий и тихий — любимец малышей и спокойных встреч.",
                "Shahar bayramlaridan keyin qutqarilgan quyoncha. Muloyim va sokin — bolalar va osoyishta uchrashuvlar sevimlisi.",
                "A rabbit rescued after city holidays. Gentle and quiet — a favorite for gentle companionship.",
                "https://images.unsplash.com/photo-1585110396000-c9ffd4e4b308?auto=format&fit=crop&w=900&q=80"
        ));
        animals.add(new Animal(
                2, "dogs",
                "Лайма", "Layma", "Layma",
                "3 года", "3 yosh", "3 years",
                false,
                List.of("Дружелюбная", "Игривая", "Социализирована"),
                List.of("Do‘stona", "O‘yinqaroq", "Ijtimoiylashgan"),
                List.of("Friendly", "Playful", "Socialized"),
                "Найдена на улице в Ташкенте, прошла курс социализации и ветеринарный осмотр. Обожает прогулки и командные игры.",
                "Toshkentda ko‘chadan topilgan, ijtimoiylashtirish va veterinariya ko‘rigidan o‘tgan. Sayr va o‘yinlarni yaxshi ko‘radi.",
                "Found in Tashkent, socialized and vet-checked. Loves walks and interactive play.",
                "https://images.unsplash.com/photo-1543466835-00a7907e9de1?auto=format&fit=crop&w=900&q=80"
        ));
        animals.add(new Animal(
                3, "cats",
                "Персик", "Persik", "Persik",
                "1.5 года", "1.5 yosh", "1.5 years",
                false,
                List.of("Ласковый", "Спокойный", "Подходит для дома"),
                List.of("Mehribon", "Xotirjam", "Uy muhitiga mos"),
                List.of("Affectionate", "Calm", "Home-friendly"),
                "Спасён волонтёрами в холодный сезон. Быстро привыкает к людям, мягко мурлычет и отлично подходит для снятия стресса.",
                "Sovuq mavsumda volontyorlar tomonidan qutqarilgan. Odamlarga tez moslashadi, xotirjamlik va iliqlik ulashadi.",
                "Rescued by volunteers in cold weather. Quickly warms up to people and brings calm comfort.",
                "https://images.unsplash.com/photo-1514888286974-6c03e2ca1dba?auto=format&fit=crop&w=900&q=80"
        ));
    }

    public List<Animal> getAnimals(String category, Boolean hypoallergenic) {
        List<Animal> result = new ArrayList<>();
        for (Animal a : animals) {
            if (category != null && !category.isBlank() && !"all".equalsIgnoreCase(category)
                    && !a.category.equalsIgnoreCase(category)) continue;
            if (hypoallergenic != null && hypoallergenic && !a.hypoallergenic) continue;
            result.add(a);
        }
        return result;
    }

    public Submission addSurvey(String rawJson) {
        Submission sub = new Submission(surveySeq.getAndIncrement(), Instant.now().toString(), rawJson);
        surveys.add(sub);
        appendLog("surveys.jsonl", sub.toJson());
        return sub;
    }

    public Submission addCommercialRequest(String rawJson) {
        Submission req = new Submission(commercialSeq.getAndIncrement(), Instant.now().toString(), rawJson);
        commercialRequests.add(req);
        appendLog("commercial.jsonl", req.toJson());
        return req;
    }

    public List<Submission> getSurveys() {
        return new ArrayList<>(surveys);
    }

    public List<Submission> getCommercialRequests() {
        return new ArrayList<>(commercialRequests);
    }

    private void appendLog(String fileName, String line) {
        try {
            Files.writeString(
                    dataDir.resolve(fileName),
                    line + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException ignored) {
        }
    }


    public String getSiteConfigJson() {
        Path cfg = dataDir.resolve("site-config.json");
        if (Files.exists(cfg)) {
            try {
                String raw = Files.readString(cfg, StandardCharsets.UTF_8).trim();
                if (raw.startsWith("{") && raw.endsWith("}")) return raw;
            } catch (IOException ignored) {}
        }
        return "{}";
    }

    public void saveSiteConfigJson(String json) {
        if (json == null || !json.trim().startsWith("{")) return;
        try {
            Files.writeString(dataDir.resolve("site-config.json"), json.trim(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {}
    }

    public static String jsonStr(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append("\"");
        return sb.toString();
    }

    public static String jsonList(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(jsonStr(list.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    public Animal addAnimal(String category, String name, String age, boolean hypoallergenic, String trait, String story, String photoUrl) {
        String cleanCat = ("dogs".equalsIgnoreCase(category) || "cats".equalsIgnoreCase(category) || "other".equalsIgnoreCase(category))
                ? category.toLowerCase(Locale.ROOT) : "other";
        String cleanName = (name == null || name.isBlank()) ? "Друг" : name.trim();
        String cleanAge = (age == null || age.isBlank()) ? "1 год" : age.trim();
        String cleanTrait = (trait == null || trait.isBlank()) ? "Дружелюбный" : trait.trim();
        String cleanStory = (story == null || story.isBlank()) ? "Ищет заботливых гостей и друзей." : story.trim();
        String cleanPhoto = (photoUrl == null || photoUrl.isBlank())
                ? "https://images.unsplash.com/photo-1514888286974-6c03e2ca1dba?auto=format&fit=crop&w=900&q=80"
                : photoUrl.trim();
        Animal created = new Animal(
                animalSeq.getAndIncrement(), cleanCat,
                cleanName, cleanName, cleanName,
                cleanAge, cleanAge, cleanAge,
                hypoallergenic,
                List.of(cleanTrait), List.of(cleanTrait), List.of(cleanTrait),
                cleanStory, cleanStory, cleanStory,
                cleanPhoto
        );
        animals.add(created);
        saveAnimalsFile();
        return created;
    }

    public Animal updateAnimal(int id, String category, String name, String age, boolean hypoallergenic, String trait, String story, String photoUrl) {
        for (int i = 0; i < animals.size(); i++) {
            Animal cur = animals.get(i);
            if (cur.id == id) {
                String cleanCat = ("dogs".equalsIgnoreCase(category) || "cats".equalsIgnoreCase(category) || "other".equalsIgnoreCase(category))
                        ? category.toLowerCase(Locale.ROOT) : cur.category;
                String cleanName = (name == null || name.isBlank()) ? cur.nameRu : name.trim();
                String cleanAge = (age == null || age.isBlank()) ? cur.ageRu : age.trim();
                String cleanTrait = (trait == null || trait.isBlank()) ? (cur.traitsRu.isEmpty() ? "Дружелюбный" : cur.traitsRu.get(0)) : trait.trim();
                String cleanStory = (story == null || story.isBlank()) ? cur.storyRu : story.trim();
                String cleanPhoto = (photoUrl == null || photoUrl.isBlank()) ? cur.photoUrl : photoUrl.trim();
                Animal updated = new Animal(
                        cur.id, cleanCat,
                        cleanName, cleanName, cleanName,
                        cleanAge, cleanAge, cleanAge,
                        hypoallergenic,
                        List.of(cleanTrait), List.of(cleanTrait), List.of(cleanTrait),
                        cleanStory, cleanStory, cleanStory,
                        cleanPhoto
                );
                animals.set(i, updated);
                saveAnimalsFile();
                return updated;
            }
        }
        return null;
    }

    public boolean deleteAnimal(int id) {
        boolean removed = animals.removeIf(a -> a.id == id);
        if (removed) saveAnimalsFile();
        return removed;
    }

    public boolean deleteSubmission(String kind, int id) {
        if ("survey".equalsIgnoreCase(kind)) {
            boolean removed = surveys.removeIf(s -> s.id == id);
            if (removed) rewriteSubmissions("surveys.jsonl", surveys);
            return removed;
        }
        if ("commercial".equalsIgnoreCase(kind)) {
            boolean removed = commercialRequests.removeIf(s -> s.id == id);
            if (removed) rewriteSubmissions("commercial.jsonl", commercialRequests);
            return removed;
        }
        return false;
    }

    private void rewriteSubmissions(String fileName, List<Submission> list) {
        List<String> lines = new ArrayList<>();
        for (Submission s : list) lines.add(s.toJson());
        try { Files.write(dataDir.resolve(fileName), lines, StandardCharsets.UTF_8); }
        catch (IOException ignored) {}
    }

    private void saveAnimalsFile() {
        List<String> lines = new ArrayList<>();
        for (Animal a : animals) lines.add(a.toJson());
        try { Files.write(dataDir.resolve("animals.jsonl"), lines, StandardCharsets.UTF_8); }
        catch (IOException ignored) {}
    }
}
