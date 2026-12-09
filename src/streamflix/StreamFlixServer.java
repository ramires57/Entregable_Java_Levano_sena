package streamflix;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;

public final class StreamFlixServer {
    private static final int MAX_RECOMMENDATION_CANDIDATES = 500;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final MovieDatabase database;
    private final HttpServer server;
    private final Path portalRoot = Path.of("portal").toAbsolutePath().normalize();
    private final Path datasetPath;

    private StreamFlixServer() throws IOException, SQLException {
        String databasePath = System.getenv().getOrDefault(
            "STREAMFLIX_DB_PATH",
            Path.of("data", "streamflix.db").toString()
        );
        database = new MovieDatabase(Path.of(databasePath));
        database.initialize();

        String csvPath = System.getenv().getOrDefault(
            "STREAMFLIX_CSV_PATH",
            "TMDB_movie_dataset_v11.csv"
        );
        datasetPath = Path.of(csvPath).toAbsolutePath().normalize();
        if (Files.isRegularFile(datasetPath)) {
            CsvCatalogImporter.ImportResult importResult =
                new CsvCatalogImporter(database).importIfNeeded(datasetPath);
            if (importResult.skipped()) {
                System.out.printf(
                    "Dataset TMDB ya importado: %,d películas disponibles.%n",
                    importResult.importedMovies()
                );
            }
        } else {
            System.out.println(
                "CSV TMDB pendiente. Se esperaba el archivo en "
                    + datasetPath);
        }

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "4173"));
        server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/status", this::handleStatus);
        server.createContext("/api/movies", this::handleMovies);
        server.createContext("/api/top-viewed", this::handleTopViewed);
        server.createContext("/api/views", this::handleView);
        server.createContext("/", this::handleStaticFile);
        server.setExecutor(Executors.newCachedThreadPool());
    }

    public static void main(String[] args) throws IOException, SQLException {
        StreamFlixServer application = new StreamFlixServer();
        application.server.start();
        System.out.println(
            "StreamFlix abierto en http://127.0.0.1:"
                + application.server.getAddress().getPort());
    }

    private void handleStatus(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "GET")) {
            return;
        }
        try {
            ObjectNode status = objectMapper.createObjectNode();
            int movieCount = database.countMovies();
            status.put("movieCount", movieCount);
            status.put("catalogReady", movieCount > 0);
            status.put("datasetAvailable", Files.isRegularFile(datasetPath));
            status.put("totalViews", database.countViews());
            status.put("datasetRows", database.importedCsvRows());
            status.put("dataSource", "TMDB_movie_dataset_v11.csv");
            sendJson(exchange, 200, status);
        } catch (SQLException exception) {
            handleFailure(exchange, "No se pudo consultar la base de datos.",
                exception);
        }
    }

    private void handleMovies(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "GET")) {
            return;
        }
        try {
            Map<String, String> query = parseQuery(
                exchange.getRequestURI().getRawQuery());
            List<Integer> genreIds = parseGenreIds(query.get("genreIds"));
            int limit = parseLimit(query.get("limit"));
            String language = query.getOrDefault("language", "");
            boolean familyOnly = parseBoolean(
                query.getOrDefault("familyOnly", "false"), "familyOnly");
            sendJson(exchange, 200, database.findRecommendations(
                genreIds, language, limit, familyOnly));
        } catch (IllegalArgumentException exception) {
            sendError(exchange, 400, exception.getMessage());
        } catch (SQLException exception) {
            handleFailure(exchange, "No se pudieron consultar las películas.",
                exception);
        }
    }

    private void handleTopViewed(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "GET")) {
            return;
        }
        try {
            sendJson(exchange, 200, database.findTopViewed(10));
        } catch (SQLException exception) {
            handleFailure(exchange, "No se pudo leer el ranking de vistas.",
                exception);
        }
    }

    private void handleView(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "POST")) {
            return;
        }
        try {
            JsonNode request;
            try {
                request = objectMapper.readTree(exchange.getRequestBody());
            } catch (IOException exception) {
                sendError(exchange, 400,
                    "El cuerpo de la solicitud no es JSON válido.");
                return;
            }
            if (request == null || !request.isObject()) {
                sendError(exchange, 400, "El cuerpo debe ser un objeto JSON.");
                return;
            }
            JsonNode movieIdNode = request.path("movieId");
            if (!movieIdNode.isIntegralNumber()
                    || !movieIdNode.canConvertToInt()
                    || movieIdNode.asInt() <= 0) {
                sendError(exchange, 400,
                    "movieId debe ser un ID entero válido.");
                return;
            }
            database.recordView(movieIdNode.asInt());
            sendJson(exchange, 200, database.findTopViewed(10));
        } catch (IllegalArgumentException exception) {
            sendError(exchange, 404, exception.getMessage());
        } catch (SQLException exception) {
            handleFailure(exchange, "No se pudo registrar la vista.",
                exception);
        }
    }

    private void handleStaticFile(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Método no permitido.");
            return;
        }

        String requestedPath = exchange.getRequestURI().getPath();
        if (requestedPath.equals("/")) {
            requestedPath = "/index.html";
        }
        Path file = portalRoot.resolve(requestedPath.substring(1))
            .normalize();
        if (!file.startsWith(portalRoot) || !Files.isRegularFile(file)) {
            sendError(exchange, 404, "Archivo no encontrado.");
            return;
        }

        String contentType = Files.probeContentType(file);
        exchange.getResponseHeaders().set(
            "Content-Type",
            contentType == null
                ? "application/octet-stream"
                : contentType + (contentType.startsWith("text/")
                    ? "; charset=utf-8" : "")
        );
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        byte[] content = Files.readAllBytes(file);
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(content);
        }
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> parameters = new HashMap<>();
        if (query == null || query.isBlank()) {
            return parameters;
        }
        for (String part : query.split("&")) {
            String[] pair = part.split("=", 2);
            String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
            String value = pair.length == 1
                ? ""
                : URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            parameters.put(key, value);
        }
        return parameters;
    }

    private static List<Integer> parseGenreIds(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                "Selecciona una categoría de películas.");
        }
        Set<Integer> ids = new LinkedHashSet<>();
        for (String part : value.split(",")) {
            try {
                int id = Integer.parseInt(part.trim());
                if (id <= 0) {
                    throw new NumberFormatException();
                }
                ids.add(id);
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(
                    "Los identificadores de género deben ser enteros positivos.",
                    exception);
            }
        }
        if (ids.isEmpty()) {
            throw new IllegalArgumentException(
                "Selecciona una categoría de películas.");
        }
        return new ArrayList<>(ids);
    }

    private static int parseLimit(String value) {
        if (value == null || value.isBlank()) {
            return 100;
        }
        try {
            int limit = Integer.parseInt(value);
            if (limit < 1 || limit > MAX_RECOMMENDATION_CANDIDATES) {
                throw new NumberFormatException();
            }
            return limit;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                "El límite debe estar entre 1 y "
                    + MAX_RECOMMENDATION_CANDIDATES + ".",
                exception);
        }
    }

    private static boolean parseBoolean(String value, String parameterName) {
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        throw new IllegalArgumentException(
            parameterName + " debe ser true o false.");
    }

    private boolean requireMethod(HttpExchange exchange, String method)
            throws IOException {
        if (method.equals(exchange.getRequestMethod())) {
            return true;
        }
        exchange.getResponseHeaders().set("Allow", method);
        sendError(exchange, 405, "Método no permitido.");
        return false;
    }

    private void handleFailure(HttpExchange exchange,
                               String message,
                               Exception exception) throws IOException {
        System.err.println(message + " " + exception.getMessage());
        sendError(exchange, 500, message);
    }

    private void sendError(HttpExchange exchange, int status, String message)
            throws IOException {
        sendJson(exchange, status, Map.of("error", message));
    }

    private void sendJson(HttpExchange exchange, int status, Object value)
            throws IOException {
        byte[] body = objectMapper.writeValueAsString(value)
            .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(
            "Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
