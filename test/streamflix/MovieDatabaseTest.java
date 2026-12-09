package streamflix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MovieDatabaseTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void buildsPosterUrlsAndFiltersRecommendationsByGenreAndFamilySafety()
            throws Exception {
        MovieDatabase database = createDatabase();
        database.saveMovies(List.of(
            movie(10, "Familiar", "/family.jpg", List.of(10751), false, 12.5),
            movie(20, "Solo animación", "/animation.jpg", List.of(16), false, 18),
            movie(30, "Contenido adulto", "/adult.jpg", List.of(10751), true, 20)
        ));

        List<MovieDatabase.Movie> familyMovies = database.findRecommendations(
            List.of(10751), "es", 10, true);

        assertEquals(1, familyMovies.size());
        MovieDatabase.Movie saved = familyMovies.get(0);
        assertEquals(10, saved.id());
        assertEquals(List.of(10751), saved.genreIds());
        assertEquals(
            "https://image.tmdb.org/t/p/w500/family.jpg",
            saved.posterUrl()
        );
        assertFalse(saved.adult());
        assertEquals("csv", saved.source());
    }

    @Test
    void recordsPersistentViewsAndSortsTheTopTen() throws Exception {
        MovieDatabase database = createDatabase();
        database.saveMovies(List.of(
            movie(10, "Una vista", "/one.jpg", List.of(18), false, 10),
            movie(20, "Dos vistas", "/two.jpg", List.of(28), false, 20)
        ));
        database.recordView(10);
        database.recordView(20);
        database.recordView(20);

        List<MovieDatabase.Movie> topViewed = database.findTopViewed(10);

        assertEquals(3, database.countViews());
        assertEquals(20, topViewed.get(0).id());
        assertEquals(2, topViewed.get(0).viewCount());
        assertEquals(10, topViewed.get(1).id());
        assertTrue(topViewed.get(1).viewCount() < topViewed.get(0).viewCount());
    }

    @Test
    void importsQuotedCsvFieldsAndSkipsTheSameDatasetOnNextRun()
            throws Exception {
        MovieDatabase database = createDatabase();
        Path csv = temporaryDirectory.resolve("movies.csv");
        Files.writeString(csv, """
            id,title,vote_average,vote_count,release_date,runtime,adult,original_language,overview,popularity,poster_path,tagline,genres
            10,"Una película, familiar",8.2,125,2020-01-02,95,false,es,"Sinopsis, con coma",12.5,/family.jpg,Una aventura,"Family, Fantasy"
            20,Animación,7.0,10,2021-02-03,80,true,en,Sinopsis,4.0,/animation.jpg,,Animation
            """);

        CsvCatalogImporter importer = new CsvCatalogImporter(database);
        CsvCatalogImporter.ImportResult firstImport =
            importer.importIfNeeded(csv);
        CsvCatalogImporter.ImportResult secondImport =
            importer.importIfNeeded(csv);

        List<MovieDatabase.Movie> familyMovies = database.findRecommendations(
            List.of(10751), "es", 10, true);

        assertFalse(firstImport.skipped());
        assertEquals(2, firstImport.totalRows());
        assertEquals(2, firstImport.importedMovies());
        assertTrue(secondImport.skipped());
        assertEquals(2, database.importedCsvRows());
        assertEquals(1, familyMovies.size());
        assertEquals("Una película, familiar", familyMovies.get(0).title());
        assertEquals("Una aventura", familyMovies.get(0).tagline());
        assertEquals(8.2, familyMovies.get(0).voteAverage());
        assertEquals(125, familyMovies.get(0).voteCount());
    }

    private MovieDatabase createDatabase() throws Exception {
        MovieDatabase database = new MovieDatabase(
            temporaryDirectory.resolve("streamflix.db"));
        database.initialize();
        return database;
    }

    private static MovieDatabase.Movie movie(int id,
                                              String title,
                                              String posterPath,
                                              List<Integer> genres,
                                              boolean adult,
                                              double popularity) {
        return new MovieDatabase.Movie(
            id,
            title,
            "Sinopsis de prueba",
            posterPath,
            null,
            "2024-01-01",
            genres,
            "es",
            popularity,
            8.0,
            25,
            100,
            adult,
            "",
            0,
            "csv"
        );
    }
}
