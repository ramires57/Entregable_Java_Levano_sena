package streamflix;

import java.io.IOException;
import java.io.PushbackReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

public final class CsvCatalogImporter {
    private static final int BATCH_SIZE = 2_000;
    private static final long PROGRESS_INTERVAL = 100_000;
    private static final Map<String, Integer> GENRE_IDS = Map.ofEntries(
        Map.entry("action", 28),
        Map.entry("adventure", 12),
        Map.entry("animation", 16),
        Map.entry("comedy", 35),
        Map.entry("crime", 80),
        Map.entry("documentary", 99),
        Map.entry("drama", 18),
        Map.entry("family", 10751),
        Map.entry("fantasy", 14),
        Map.entry("history", 36),
        Map.entry("horror", 27),
        Map.entry("music", 10402),
        Map.entry("mystery", 9648),
        Map.entry("romance", 10749),
        Map.entry("science fiction", 878),
        Map.entry("tv movie", 10770),
        Map.entry("thriller", 53),
        Map.entry("war", 10752),
        Map.entry("western", 37)
    );

    private final MovieDatabase database;

    public CsvCatalogImporter(MovieDatabase database) {
        this.database = database;
    }

    public ImportResult importIfNeeded(Path csvPath)
            throws IOException, SQLException {
        if (!Files.isRegularFile(csvPath)) {
            throw new IOException(
                "No se encontró el dataset TMDB: "
                    + csvPath.toAbsolutePath());
        }

        long fileSize = Files.size(csvPath);
        FileTime lastModified = Files.getLastModifiedTime(csvPath);
        long modifiedMillis = lastModified.toMillis();
        if (database.isCsvImportCurrent(fileSize, modifiedMillis)) {
            return new ImportResult(
                true,
                database.importedCsvRows(),
                database.countMovies()
            );
        }

        System.out.println(
            "Importando dataset TMDB CSV (" + fileSize + " bytes)...");
        long totalRows = 0;
        long importedMovies = 0;
        List<MovieDatabase.Movie> batch = new ArrayList<>(BATCH_SIZE);
        CSVFormat format = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true)
            .build();

        try (PushbackReader reader = openCsvReader(csvPath);
             CSVParser parser = CSVParser.parse(reader, format)) {
            for (CSVRecord record : parser) {
                totalRows++;
                MovieDatabase.Movie movie = parseMovie(record);
                if (movie != null) {
                    batch.add(movie);
                    importedMovies++;
                }
                if (batch.size() >= BATCH_SIZE) {
                    database.saveMovies(batch);
                    batch.clear();
                }
                if (totalRows % PROGRESS_INTERVAL == 0) {
                    System.out.printf(
                        "CSV TMDB: %,d filas revisadas, %,d películas válidas.%n",
                        totalRows,
                        importedMovies
                    );
                }
            }
        }

        if (!batch.isEmpty()) {
            database.saveMovies(batch);
        }
        if (importedMovies == 0) {
            throw new IOException(
                "El CSV no contiene películas válidas con póster y género.");
        }
        database.removeNonCsvMovies();
        database.markCsvImportComplete(
            fileSize,
            modifiedMillis,
            totalRows,
            importedMovies
        );
        System.out.printf(
            "Importación TMDB lista: %,d filas, %,d películas con póster y género.%n",
            totalRows,
            importedMovies
        );
        return new ImportResult(false, totalRows, importedMovies);
    }

    static List<Integer> parseGenres(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        Set<Integer> ids = new LinkedHashSet<>();
        for (String genre : value.split(",")) {
            Integer id = GENRE_IDS.get(genre.trim().toLowerCase(Locale.ROOT));
            if (id != null) {
                ids.add(id);
            }
        }
        return List.copyOf(ids);
    }

    private static PushbackReader openCsvReader(Path csvPath)
            throws IOException {
        PushbackReader reader = new PushbackReader(
            Files.newBufferedReader(csvPath, StandardCharsets.UTF_8), 1);
        int firstCharacter = reader.read();
        if (firstCharacter != '\uFEFF' && firstCharacter != -1) {
            reader.unread(firstCharacter);
        }
        return reader;
    }

    private static MovieDatabase.Movie parseMovie(CSVRecord record) {
        String idValue = record.get("id").trim();
        String title = record.get("title").trim();
        String posterPath = record.get("poster_path").trim();
        List<Integer> genreIds = parseGenres(record.get("genres"));
        if (idValue.isEmpty() || title.isEmpty()
                || !posterPath.startsWith("/") || genreIds.isEmpty()) {
            return null;
        }

        int id = parseInt(record, "id");
        if (id <= 0) {
            return null;
        }
        return new MovieDatabase.Movie(
            id,
            title,
            record.get("overview").trim(),
            posterPath,
            null,
            record.get("release_date").trim(),
            genreIds,
            record.get("original_language").trim(),
            parseDouble(record, "popularity"),
            parseDouble(record, "vote_average"),
            parseLong(record, "vote_count"),
            (int) Math.round(parseDouble(record, "runtime")),
            Boolean.parseBoolean(record.get("adult").trim()),
            record.get("tagline").trim(),
            0,
            "csv"
        );
    }

    private static int parseInt(CSVRecord record, String column) {
        return (int) parseLong(record, column);
    }

    private static long parseLong(CSVRecord record, String column) {
        String value = record.get(column).trim();
        if (value.isEmpty()) {
            return 0;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw invalidNumber(record, column, value, exception);
        }
    }

    private static double parseDouble(CSVRecord record, String column) {
        String value = record.get(column).trim();
        if (value.isEmpty()) {
            return 0.0;
        }
        try {
            double number = Double.parseDouble(value);
            if (Double.isFinite(number)) {
                return number;
            }
        } catch (NumberFormatException exception) {
            throw invalidNumber(record, column, value, exception);
        }
        throw invalidNumber(record, column, value, null);
    }

    private static IllegalArgumentException invalidNumber(CSVRecord record,
                                                          String column,
                                                          String value,
                                                          Exception cause) {
        String message = "Valor numérico inválido en fila "
            + record.getRecordNumber() + ", columna " + column + ": " + value;
        return cause == null
            ? new IllegalArgumentException(message)
            : new IllegalArgumentException(message, cause);
    }

    public record ImportResult(boolean skipped,
                               long totalRows,
                               long importedMovies) {
    }
}
