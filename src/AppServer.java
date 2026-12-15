import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;

public class AppServer {
    private static final DataStore STORE = new DataStore();
    private static final Path WEB_ROOT = Paths.get("web");
    private static final String ADMIN_USER = "Mallory";
    private static final String ADMIN_PASS = "mallory.me08";
    private static final String ADMIN_TOKEN = "da_session_mallory_2026";

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/api/animals", AppServer::handleAnimals);
        server.createContext("/api/survey", AppServer::handleSurvey);
        server.createContext("/api/commercial", AppServer::handleCommercial);
        server.createContext("/api/submissions", AppServer::handleSubmissions);
        server.createContext("/api/admin/login", AppServer::handleAdminLogin);
        server.createContext("/api/admin/animals", AppServer::handleAdminAnimals);
        server.createContext("/api/admin/submissions/delete", AppServer::handleAdminDeleteSubmission);
        server.createContext("/api/site-config", AppServer::handleSiteConfig);
        server.createContext("/", AppServer::handleStatic);

        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Добрая лапка server started on http://localhost:" + port);
    }

    private static boolean isAuthorized(HttpExchange ex) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        return ("Bearer " + ADMIN_TOKEN).equals(auth) || ADMIN_TOKEN.equals(auth);
    }

    private static void handleAdminLogin(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
        String username = extractJsonString(body, "username").trim();
        String password = extractJsonString(body, "password").trim();

        if ("Mallory".equals(username) && "mallory.me08".equals(password)) {
            sendJson(ex, 200, "{\"ok\":true,\"admin\":\"Mallory\",\"token\":\"da_session_mallory_2026\"}");
        } else {
            sendJson(ex, 401, "{\"ok\":false,\"error\":\"Invalid credentials\"}");
        }
    }

    private static String extractJsonString(String json, String key) {
        if (json == null || key == null) return "";
        String target = "\"" + key + "\"";
        int kPos = json.indexOf(target);
        if (kPos < 0) return "";
        int colon = json.indexOf(':', kPos + target.length());
        if (colon < 0) return "";
        int qStart = json.indexOf('"', colon + 1);
        if (qStart < 0) return "";
        StringBuilder out = new StringBuilder();
        boolean esc = false;
        for (int i = qStart + 1; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (esc) {
                out.append(ch);
                esc = false;
            } else if (ch == '\\') {
                esc = true;
            } else if (ch == '"') {
                return out.toString();
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }

    private static void handleAdminAnimals(HttpExchange ex) throws IOException {
        if (!isAuthorized(ex)) {
            sendJson(ex, 401, "{\"error\":\"Unauthorized\"}");
            return;
        }
        String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);
        if ("POST".equals(method)) {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
            String cat = extractJsonString(body, "category");
            String name = extractJsonString(body, "name");
            String age = extractJsonString(body, "age");
            boolean hypo = body.contains("\"hypoallergenic\":true");
            String trait = extractJsonString(body, "trait");
            String story = extractJsonString(body, "story");
            String photo = extractJsonString(body, "photoUrl");
            DataStore.Animal created = STORE.addAnimal(cat, name, age, hypo, trait, story, photo);
            sendJson(ex, 201, "{\"ok\":true,\"animal\":" + created.toJson() + "}");
            return;
        }
        if ("DELETE".equals(method)) {
            Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
            int id = Integer.parseInt(q.getOrDefault("id", "-1"));
            boolean ok = STORE.deleteAnimal(id);
            sendJson(ex, ok ? 200 : 404, "{\"ok\":" + ok + "}");
            return;
        }
        if ("PUT".equals(method)) {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
            Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
            String idRaw = !extractJsonString(body, "id").isEmpty() ? extractJsonString(body, "id") : q.getOrDefault("id", "-1");
            int id = Integer.parseInt(idRaw);
            String cat = extractJsonString(body, "category");
            String name = extractJsonString(body, "name");
            String age = extractJsonString(body, "age");
            boolean hypo = body.contains("\"hypoallergenic\":true");
            String trait = extractJsonString(body, "trait");
            String story = extractJsonString(body, "story");
            String photo = extractJsonString(body, "photoUrl");
            DataStore.Animal updated = STORE.updateAnimal(id, cat, name, age, hypo, trait, story, photo);
            if (updated == null) {
                sendJson(ex, 404, "{\"ok\":false,\"error\":\"Not found\"}");
                return;
            }
            sendJson(ex, 200, "{\"ok\":true,\"animal\":" + updated.toJson() + "}");
            return;
        }
        sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
    }

    private static void handleAdminDeleteSubmission(HttpExchange ex) throws IOException {
        if (!isAuthorized(ex)) {
            sendJson(ex, 401, "{\"error\":\"Unauthorized\"}");
            return;
        }
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod()) && !"DELETE".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        String kind = !extractJsonString(body, "kind").isEmpty() ? extractJsonString(body, "kind") : q.getOrDefault("kind", "");
        String idRaw = !extractJsonString(body, "id").isEmpty() ? extractJsonString(body, "id") : q.getOrDefault("id", "-1");
        int id = Integer.parseInt(idRaw);
        boolean ok = STORE.deleteSubmission(kind, id);
        sendJson(ex, ok ? 200 : 404, "{\"ok\":" + ok + "}");
    }
    private static void handleSiteConfig(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);
        if ("GET".equals(method)) {
            sendJson(ex, 200, STORE.getSiteConfigJson());
            return;
        }
        if ("POST".equals(method)) {
            if (!isAuthorized(ex)) {
                sendJson(ex, 401, "{\"error\":\"Unauthorized\"}");
                return;
            }
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (!body.startsWith("{")) {
                sendJson(ex, 400, "{\"error\":\"Invalid JSON\"}");
                return;
            }
            STORE.saveSiteConfigJson(body);
            sendJson(ex, 200, "{\"ok\":true}");
            return;
        }
        sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
    }

    private static void handleAnimals(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> query = parseQuery(ex.getRequestURI().getRawQuery());
        String category = query.getOrDefault("category", "all");
        Boolean hypo = "true".equalsIgnoreCase(query.get("hypoallergenic")) ? Boolean.TRUE : null;

        List<DataStore.Animal> list = STORE.getAnimals(category, hypo);
        StringBuilder sb = new StringBuilder("{\"animals\":[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(list.get(i).toJson());
        }
        sb.append("]}");
        sendJson(ex, 200, sb.toString());
    }

    private static void handleSurvey(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (body.isEmpty() || !body.startsWith("{")) {
            sendJson(ex, 400, "{\"error\":\"Invalid JSON payload\"}");
            return;
        }
        DataStore.Submission saved = STORE.addSurvey(body);
        sendJson(ex, 201, "{\"ok\":true,\"submission\":" + saved.toJson() + "}");
    }

    private static void handleCommercial(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (body.isEmpty() || !body.startsWith("{")) {
            sendJson(ex, 400, "{\"error\":\"Invalid JSON payload\"}");
            return;
        }
        DataStore.Submission saved = STORE.addCommercialRequest(body);
        sendJson(ex, 201, "{\"ok\":true,\"request\":" + saved.toJson() + "}");
    }

    private static void handleSubmissions(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        List<DataStore.Submission> surveys = STORE.getSurveys();
        List<DataStore.Submission> commercial = STORE.getCommercialRequests();

        StringBuilder sb = new StringBuilder("{\"surveys\":[");
        for (int i = 0; i < surveys.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(surveys.get(i).toJson());
        }
        sb.append("],\"commercial\":[");
        for (int i = 0; i < commercial.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(commercial.get(i).toJson());
        }
        sb.append("]}");
        sendJson(ex, 200, sb.toString());
    }

        private static void handleStatic(HttpExchange ex) throws IOException {
        String rawPath = ex.getRequestURI().getPath();
        if (rawPath == null || rawPath.equals("/")) {
            rawPath = "/index.html";
        }
        Path resolved = WEB_ROOT.resolve(rawPath.substring(1)).normalize();
        if (!resolved.startsWith(WEB_ROOT) || !Files.exists(resolved) || Files.isDirectory(resolved)) {
            resolved = WEB_ROOT.resolve("index.html");
        }
        byte[] bytes = Files.readAllBytes(resolved);
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", contentType(resolved.getFileName().toString()));
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String contentType(String name) {
        if (name.endsWith(".html")) return "text/html; charset=UTF-8";
        if (name.endsWith(".css")) return "text/css; charset=UTF-8";
        if (name.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isBlank()) return map;
        for (String pair : raw.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
