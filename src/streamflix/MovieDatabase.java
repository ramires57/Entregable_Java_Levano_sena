package streamflix;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class MovieDatabase {
    private static final String IMAGE_BASE_URL =
        "https://image.tmdb.org/t/p/w500";

    private final String jdbcUrl;

    public MovieDatabase(Path databasePath) throws IOException {
        Path absolutePath = databasePath.toAbsolutePath();
        Files.createDirectories(absolutePath.getParent());
        this.jdbcUrl = "jdbc:sqlite:" + absolutePath;
    }

    public void initialize() throws SQLException {
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE TABLE IF NOT EXISTS movies (
                    tmdb_id INTEGER PRIMARY KEY,
                    title TEXT NOT NULL,
                    overview TEXT NOT NULL,
                    poster_path TEXT,
                    release_date TEXT,
                    genre_ids TEXT NOT NULL,
                    original_language TEXT NOT NULL,
                    popularity REAL NOT NULL DEFAULT 0,
                    source TEXT NOT NULL DEFAULT 'csv',
                    vote_average REAL NOT NULL DEFAULT 0,
                    vote_count INTEGER NOT NULL DEFAULT 0,
                    runtime_minutes INTEGER NOT NULL DEFAULT 0,
                    adult INTEGER NOT NULL DEFAULT 0,
                    tagline TEXT NOT NULL DEFAULT '',
                    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """);
            statement.execute("""
                CREATE TABLE IF NOT EXISTS movie_views (
                    tmdb_id INTEGER PRIMARY KEY
                        REFERENCES movies(tmdb_id) ON DELETE CASCADE,
                    view_count INTEGER NOT NULL DEFAULT 0,
                    last_viewed_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """);
            statement.execute("""
                CREATE TABLE IF NOT EXISTS csv_import_state (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    dataset_size INTEGER NOT NULL,
                    modified_millis INTEGER NOT NULL,
                    total_rows INTEGER NOT NULL,
                    imported_movies INTEGER NOT NULL,
                    completed_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """);
            ensureMovieColumns(statement);
        }
    }

    public boolean isCsvImportCurrent(long size, long modifiedMillis)
            throws SQLException {
        String sql = """
            SELECT dataset_size, modified_millis
            FROM csv_import_state
            WHERE id = 1
            """;
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            return result.next()
                && result.getLong("dataset_size") == size
                && result.getLong("modified_millis") == modifiedMillis;
        }
    }

    public void markCsvImportComplete(long size,
                                      long modifiedMillis,
                                      long totalRows,
                                      long importedMovies) throws SQLException {
        String sql = """
            INSERT INTO csv_import_state (
                id, dataset_size, modified_millis, total_rows,
                imported_movies, completed_at
            ) VALUES (1, ?, ?, ?, ?, CURRENT_TIMESTAMP)
            ON CONFLICT(id) DO UPDATE SET
                dataset_size = excluded.dataset_size,
                modified_millis = excluded.modified_millis,
                total_rows = excluded.total_rows,
                imported_movies = excluded.imported_movies,
                completed_at = CURRENT_TIMESTAMP
            """;
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, size);
            statement.setLong(2, modifiedMillis);
            statement.setLong(3, totalRows);
            statement.setLong(4, importedMovies);
            statement.executeUpdate();
        }
    }

    public long importedCsvRows() throws SQLException {
        return readImportCount("total_rows");
    }

    public void saveMovies(List<Movie> movies) throws SQLException {
        String sql = """
            INSERT INTO movies (
                tmdb_id, title, overview, poster_path, release_date,
                genre_ids, original_language, popularity, source,
                vote_average, vote_count, runtime_minutes, adult, tagline,
                updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
            ON CONFLICT(tmdb_id) DO UPDATE SET
                title = excluded.title,
                overview = excluded.overview,
                poster_path = excluded.poster_path,
                release_date = excluded.release_date,
                genre_ids = excluded.genre_ids,
                original_language = excluded.original_language,
                popularity = excluded.popularity,
                source = excluded.source,
                vote_average = excluded.vote_average,
                vote_count = excluded.vote_count,
                runtime_minutes = excluded.runtime_minutes,
                adult = excluded.adult,
                tagline = excluded.tagline,
                updated_at = CURRENT_TIMESTAMP
            """;

        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            connection.setAutoCommit(false);
            for (Movie movie : movies) {
                statement.setInt(1, movie.id());
                statement.setString(2, movie.title());
                statement.setString(3, movie.overview());
                statement.setString(4, movie.posterPath());
                statement.setString(5, movie.releaseDate());
                statement.setString(6, joinIds(movie.genreIds()));
                statement.setString(7, movie.originalLanguage());
                statement.setDouble(8, movie.popularity());
                statement.setString(9, movie.source());
                statement.setDouble(10, movie.voteAverage());
                statement.setLong(11, movie.voteCount());
                statement.setInt(12, movie.runtimeMinutes());
                statement.setInt(13, movie.adult() ? 1 : 0);
                statement.setString(14, movie.tagline());
                statement.addBatch();
            }
            statement.executeBatch();
            connection.commit();
        }
    }

    public void removeNonCsvMovies() throws SQLException {
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM movies WHERE source <> 'csv'");
        }
    }

    public List<Movie> findRecommendations(List<Integer> genreIds,
                                           String language,
                                           int limit,
                                           boolean familyOnly)
            throws SQLException {
        if (genreIds.isEmpty()) {
            throw new IllegalArgumentException(
                "Se requiere al menos un género para recomendar.");
        }
        if (genreIds.stream().anyMatch(id -> id <= 0)) {
            throw new IllegalArgumentException("Los géneros deben ser válidos.");
        }

        String genreConditions = genreIds.stream()
            .map(id -> "instr(',' || m.genre_ids || ',', ?) > 0")
            .collect(Collectors.joining(" OR "));
        String adultCondition = familyOnly ? " AND m.adult = 0" : "";
        String sql = """
            SELECT m.tmdb_id, m.title, m.overview, m.poster_path,
                   m.release_date, m.genre_ids, m.original_language,
                   m.popularity, m.source, m.vote_average, m.vote_count,
                   m.runtime_minutes, m.adult, m.tagline,
                   COALESCE(v.view_count, 0) AS view_count
            FROM movies m
            LEFT JOIN movie_views v ON v.tmdb_id = m.tmdb_id
            WHERE (%s)
              AND m.poster_path IS NOT NULL
              AND m.poster_path <> ''
              %s
            ORDER BY CASE WHEN m.original_language = ? THEN 0 ELSE 1 END,
                     m.popularity DESC, m.vote_count DESC,
                     m.vote_average DESC, m.title COLLATE NOCASE
            LIMIT ?
            """.formatted(genreConditions, adultCondition);
        List<Movie> movies = new ArrayList<>();

        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int parameterIndex = 1;
            for (int genreId : genreIds) {
                statement.setString(parameterIndex++, "," + genreId + ",");
            }
            statement.setString(parameterIndex++, language);
            statement.setInt(parameterIndex, limit);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    movies.add(readMovie(results));
                }
            }
        }
        return movies;
    }

    public List<Movie> findTopViewed(int limit) throws SQLException {
        String sql = """
            SELECT m.tmdb_id, m.title, m.overview, m.poster_path,
                   m.release_date, m.genre_ids, m.original_language,
                   m.popularity, m.source, m.vote_average, m.vote_count,
                   m.runtime_minutes, m.adult, m.tagline, v.view_count
            FROM movie_views v
            JOIN movies m ON m.tmdb_id = v.tmdb_id
            WHERE v.view_count > 0
            ORDER BY v.view_count DESC, v.last_viewed_at DESC,
                     m.title COLLATE NOCASE
            LIMIT ?
            """;
        List<Movie> movies = new ArrayList<>();

        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    movies.add(readMovie(results));
                }
            }
        }
        return movies;
    }

    public int countMovies() throws SQLException {
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(
                 "SELECT COUNT(*) FROM movies")) {
            return results.next() ? results.getInt(1) : 0;
        }
    }

    public long countViews() throws SQLException {
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(
                 "SELECT COALESCE(SUM(view_count), 0) FROM movie_views")) {
            return results.next() ? results.getLong(1) : 0;
        }
    }

    public void recordView(int movieId) throws SQLException {
        String sql = """
            INSERT INTO movie_views (tmdb_id, view_count)
            SELECT tmdb_id, 1 FROM movies WHERE tmdb_id = ?
            ON CONFLICT(tmdb_id) DO UPDATE SET
                view_count = view_count + 1,
                last_viewed_at = CURRENT_TIMESTAMP
            """;
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, movieId);
            if (statement.executeUpdate() == 0) {
                throw new IllegalArgumentException(
                    "La película solicitada no existe en el catálogo.");
            }
        }
    }

    private long readImportCount(String column) throws SQLException {
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(
                 "SELECT " + column + " FROM csv_import_state WHERE id = 1")) {
            return results.next() ? results.getLong(1) : 0;
        }
    }

    private Connection openConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            return connection;
        } catch (SQLException exception) {
            connection.close();
            throw exception;
        }
    }

    private static void ensureMovieColumns(Statement statement)
            throws SQLException {
        Set<String> existingColumns = new HashSet<>();
        try (ResultSet columns = statement.executeQuery(
                "PRAGMA table_info(movies)")) {
            while (columns.next()) {
                existingColumns.add(columns.getString("name"));
            }
        }
        String[][] migrations = {
            {"source", "TEXT NOT NULL DEFAULT 'csv'"},
            {"vote_average", "REAL NOT NULL DEFAULT 0"},
            {"vote_count", "INTEGER NOT NULL DEFAULT 0"},
            {"runtime_minutes", "INTEGER NOT NULL DEFAULT 0"},
            {"adult", "INTEGER NOT NULL DEFAULT 0"},
            {"tagline", "TEXT NOT NULL DEFAULT ''"}
        };
        for (String[] migration : migrations) {
            if (!existingColumns.contains(migration[0])) {
                statement.execute(
                    "ALTER TABLE movies ADD COLUMN "
                        + migration[0] + " " + migration[1]);
            }
        }
    }

    private static Movie readMovie(ResultSet results) throws SQLException {
        String posterPath = results.getString("poster_path");
        return new Movie(
            results.getInt("tmdb_id"),
            results.getString("title"),
            results.getString("overview"),
            posterPath,
            posterPath == null ? null : IMAGE_BASE_URL + posterPath,
            results.getString("release_date"),
            parseIds(results.getString("genre_ids")),
            results.getString("original_language"),
            results.getDouble("popularity"),
            results.getDouble("vote_average"),
            results.getLong("vote_count"),
            results.getInt("runtime_minutes"),
            results.getInt("adult") != 0,
            results.getString("tagline"),
            results.getInt("view_count"),
            results.getString("source")
        );
    }

    private static String joinIds(List<Integer> ids) {
        return ids.stream()
            .map(String::valueOf)
            .collect(Collectors.joining(","));
    }

    private static List<Integer> parseIds(String ids) {
        if (ids == null || ids.isBlank()) {
            return List.of();
        }
        List<Integer> parsed = new ArrayList<>();
        for (String id : ids.split(",")) {
            parsed.add(Integer.parseInt(id));
        }
        return List.copyOf(parsed);
    }

    public record Movie(
        int id,
        String title,
        String overview,
        String posterPath,
        String posterUrl,
        String releaseDate,
        List<Integer> genreIds,
        String originalLanguage,
        double popularity,
        double voteAverage,
        long voteCount,
        int runtimeMinutes,
        boolean adult,
        String tagline,
        int viewCount,
        String source
    ) {
        public Movie {
            genreIds = List.copyOf(genreIds);
        }
    }
}
