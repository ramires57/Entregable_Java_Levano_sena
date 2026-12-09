package streamflix;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Fase4Main {
    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.US);

        GeneradorSintetico generador =
            new GeneradorSintetico(Config.RANDOM_SEED);
        List<Usuario> usuarios = generador.generarUsuarios();
        List<Pelicula> peliculas = generador.generarPeliculas();
        List<Interaccion> interacciones =
            generador.generarInteracciones(usuarios, peliculas);

        DivisionDatos division = new DivisionDatos(
            interacciones,
            Config.RANDOM_SEED,
            Config.TRAIN_RATIO
        );

        ArbolDecision arbol = new ArbolDecision(
            division.getEntrenamiento(),
            usuarios,
            peliculas,
            Config.MAX_TREE_DEPTH
        );

        Usuario usuario = usuarios.get(0);
        Pelicula ejemplo = peliculas.get(0);
        Interaccion interaccionEjemplo =
            new Interaccion(
                usuario.getId(),
                ejemplo.getId(),
                4.5,
                ejemplo.getDuracionMinutos() * 0.90,
                0.90
            );
        ArbolDecision.ResultadoClasificacion resultado =
            arbol.clasificar(usuario, ejemplo, interaccionEjemplo);

        System.out.println(arbol.toTextTree());
        System.out.println("Clasificacion ejemplo:");
        System.out.println("- Etiqueta: " + resultado.getEtiqueta());
        System.out.println("- Reglas: " + resultado.getReglasRecorridas());
        System.out.println("- Razon: " + resultado.getRazonLegible());

        List<Map.Entry<ArbolDecision.Atributo, Double>> importancia =
            new ArrayList<>(arbol.getImportancia().entrySet());
        importancia.sort(
            (a, b) -> Double.compare(b.getValue(), a.getValue())
        );
        double total = importancia.stream()
            .mapToDouble(Map.Entry::getValue)
            .sum();

        System.out.println("Importancia Gini:");
        for (Map.Entry<ArbolDecision.Atributo, Double> entrada : importancia) {
            double porcentaje =
                total == 0.0 ? 0.0 : entrada.getValue() * 100.0 / total;
            System.out.printf(
                "- %s: ganancia %.6f (%.2f%%)%n",
                entrada.getKey(),
                entrada.getValue(),
                porcentaje
            );
        }

        exportarArbol(arbol);
    }

    private static void exportarArbol(ArbolDecision arbol)
            throws IOException {
        Path archivo = Path.of("output", "fase4", "arbol.txt");
        Files.createDirectories(archivo.getParent());
        try (PrintWriter writer = new PrintWriter(
                Files.newBufferedWriter(archivo, StandardCharsets.UTF_8))) {
            writer.print(arbol.toTextTree());
        }
        System.out.println("Arbol exportado: " + archivo);
    }
}
