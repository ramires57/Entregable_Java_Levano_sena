package streamflix;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class Fase6Main {
    private static final String[] MODELOS = {
        "Baseline",
        "Solo colaborativo",
        "Solo contenido",
        "Hibrido",
        "Hibrido + arbol + recursion"
    };

    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.US);

        GeneradorSintetico generador =
            new GeneradorSintetico(Config.RANDOM_SEED);
        List<Usuario> usuarios = generador.generarUsuarios();
        List<Pelicula> peliculas = generador.generarPeliculas();
        List<Interaccion> interacciones =
            generador.generarInteracciones(usuarios, peliculas);

        Map<Integer, ResultadoEvaluacion> resultadoK =
            validarK(interacciones, usuarios, peliculas);
        int kSeleccionado = seleccionarMejorK(resultadoK);

        DivisionDatos finalDivision = new DivisionDatos(
            interacciones,
            Config.RANDOM_SEED,
            Config.TRAIN_RATIO
        );

        Map<String, ResultadoEvaluacion> ablacion = ejecutarAblacion(
            finalDivision.getEntrenamiento(),
            finalDivision.getPrueba(),
            usuarios,
            peliculas,
            kSeleccionado
        );

        imprimirResultados(kSeleccionado, resultadoK, ablacion);
        exportarTabla(kSeleccionado, resultadoK, ablacion);
    }

    private static Map<Integer, ResultadoEvaluacion> validarK(
            List<Interaccion> interacciones,
            List<Usuario> usuarios,
            List<Pelicula> peliculas) {

        Map<Integer, ResultadoEvaluacion> resultados = new LinkedHashMap<>();
        int[] candidatos = {10, 20, 30};

        List<Interaccion> copia = new ArrayList<>(interacciones);
        Collections.shuffle(copia, new Random(Config.RANDOM_SEED));
        int tamanoParticion =
            copia.size() / Config.CROSS_VALIDATION_FOLDS;

        for (int k : candidatos) {
            double sumaNdcg = 0.0;
            double sumaRmse = 0.0;
            int realizadas = 0;

            for (int fold = 0;
                    fold < Config.CROSS_VALIDATION_FOLDS;
                    fold++) {
                int inicio = fold * tamanoParticion;
                int fin = fold == Config.CROSS_VALIDATION_FOLDS - 1
                    ? copia.size()
                    : (fold + 1) * tamanoParticion;

                List<Interaccion> pruebaFold =
                    new ArrayList<>(copia.subList(inicio, fin));
                List<Interaccion> entrenamientoFold =
                    new ArrayList<>();
                entrenamientoFold.addAll(copia.subList(0, inicio));
                entrenamientoFold.addAll(copia.subList(fin, copia.size()));

                BaselinePopularidad baseline =
                    new BaselinePopularidad(
                        entrenamientoFold,
                        usuarios,
                        peliculas
                    );
                ModeloColaborativo colaborativo =
                    new ModeloColaborativo(entrenamientoFold);
                ModeloContenido contenido =
                    new ModeloContenido(entrenamientoFold, peliculas);
                ModeloHibrido hibrido =
                    new ModeloHibrido(
                        colaborativo,
                        contenido,
                        baseline,
                        k
                    );
                ArbolDecision arbol =
                    new ArbolDecision(
                        entrenamientoFold,
                        usuarios,
                        peliculas,
                        Config.MAX_TREE_DEPTH
                    );
                GrafoPeliculas grafo =
                    new GrafoPeliculas(peliculas);

                EvaluadorAblacion evaluador =
                    new EvaluadorAblacion(usuarios, peliculas);
                ResultadoEvaluacion resultado =
                    evaluador.evaluar(
                        entrenamientoFold,
                        pruebaFold,
                        "Hibrido",
                        baseline,
                        colaborativo,
                        contenido,
                        hibrido,
                        arbol,
                        grafo
                    );
                sumaNdcg += resultado.getNdcgAt10();
                sumaRmse += resultado.getRmse();
                realizadas++;
            }

            resultados.put(
                k,
                new ResultadoEvaluacion(
                    0.0,
                    0.0,
                    sumaNdcg / realizadas,
                    sumaRmse / realizadas,
                    0.0,
                    0.0,
                    0.0,
                    0.0,
                    0.0,
                    0.0
                )
            );
        }
        return resultados;
    }

    private static int seleccionarMejorK(
            Map<Integer, ResultadoEvaluacion> resultados) {
        int mejor = Config.ALPHA_K;
        double mejorNdcg = Double.NEGATIVE_INFINITY;
        for (Map.Entry<Integer, ResultadoEvaluacion> entrada :
                resultados.entrySet()) {
            if (entrada.getValue().getNdcgAt10() > mejorNdcg) {
                mejorNdcg = entrada.getValue().getNdcgAt10();
                mejor = entrada.getKey();
            }
        }
        return mejor;
    }

    private static Map<String, ResultadoEvaluacion> ejecutarAblacion(
            List<Interaccion> entrenamiento,
            List<Interaccion> prueba,
            List<Usuario> usuarios,
            List<Pelicula> peliculas,
            int k) {

        BaselinePopularidad baseline =
            new BaselinePopularidad(
                entrenamiento,
                usuarios,
                peliculas
            );
        ModeloColaborativo colaborativo =
            new ModeloColaborativo(entrenamiento);
        ModeloContenido contenido =
            new ModeloContenido(entrenamiento, peliculas);
        ModeloHibrido hibrido =
            new ModeloHibrido(
                colaborativo,
                contenido,
                baseline,
                k
            );
        ArbolDecision arbol =
            new ArbolDecision(
                entrenamiento,
                usuarios,
                peliculas,
                Config.MAX_TREE_DEPTH
            );
        GrafoPeliculas grafo =
            new GrafoPeliculas(peliculas);
        EvaluadorAblacion evaluador =
            new EvaluadorAblacion(usuarios, peliculas);

        Map<String, ResultadoEvaluacion> resultados =
            new LinkedHashMap<>();

        for (String modelo : MODELOS) {
            ResultadoEvaluacion resultado = evaluador.evaluar(
                entrenamiento,
                prueba,
                modelo,
                baseline,
                colaborativo,
                contenido,
                hibrido,
                arbol,
                grafo
            );
            resultados.put(modelo, resultado);
        }
        return resultados;
    }

    private static void imprimirResultados(
            int kSeleccionado,
            Map<Integer, ResultadoEvaluacion> resultadoK,
            Map<String, ResultadoEvaluacion> ablacion) {

        System.out.println("Validacion cruzada 5-fold para k:");
        for (Map.Entry<Integer, ResultadoEvaluacion> entrada :
                resultadoK.entrySet()) {
            System.out.printf(
                "k=%d: NDCG@10=%.6f, RMSE=%.6f%n",
                entrada.getKey(),
                entrada.getValue().getNdcgAt10(),
                entrada.getValue().getRmse()
            );
        }
        System.out.println("k seleccionado: " + kSeleccionado);
        System.out.println("maxDepth fijado: "
            + Config.MAX_GRAPH_DEPTH);

        System.out.println();
        System.out.println("Tabla de ablacion final 80/20:");
        System.out.println(
            "|Modelo|Precision@10|Recall@10|NDCG@10|RMSE|MAE|"
            + "Diversidad|Cobertura|Tiempo min|Finalizacion|Reproduccion|"
        );
        System.out.println(
            "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|"
        );
        for (Map.Entry<String, ResultadoEvaluacion> entrada :
                ablacion.entrySet()) {
            imprimirFila(entrada.getKey(), entrada.getValue());
        }
    }

    private static void imprimirFila(
            String modelo,
            ResultadoEvaluacion resultado) {
        System.out.printf(
            Locale.US,
            "|%s|%.6f|%.6f|%.6f|%.6f|%.6f|%.6f|%.6f%%|%.6f|%.6f%%|%.6f%%|%n",
            modelo,
            resultado.getPrecisionAt10(),
            resultado.getRecallAt10(),
            resultado.getNdcgAt10(),
            resultado.getRmse(),
            resultado.getMae(),
            resultado.getDiversidad(),
            resultado.getCobertura(),
            resultado.getTiempoVisualizacionPromedio(),
            resultado.getFinalizacionPromedio() * 100.0,
            resultado.getTasaReproduccion()
        );
    }

    private static void exportarTabla(
            int kSeleccionado,
            Map<Integer, ResultadoEvaluacion> resultadoK,
            Map<String, ResultadoEvaluacion> ablacion)
            throws IOException {

        Path archivo = Path.of("output", "fase6", "ablacion.md");
        Files.createDirectories(archivo.getParent());
        try (PrintWriter writer = new PrintWriter(
                Files.newBufferedWriter(archivo, StandardCharsets.UTF_8))) {
            writer.println("# Validacion cruzada 5-fold");
            writer.println();
            writer.println("|k|NDCG@10|RMSE|");
            writer.println("|---:|---:|---:|");
            for (Map.Entry<Integer, ResultadoEvaluacion> entrada :
                    resultadoK.entrySet()) {
                writer.printf(
                    Locale.US,
                    "|%d|%.6f|%.6f|%n",
                    entrada.getKey(),
                    entrada.getValue().getNdcgAt10(),
                    entrada.getValue().getRmse()
                );
            }
            writer.printf(Locale.US,
                "%nK seleccionado: %d. Profundidad fija: %d%n",
                kSeleccionado,
                Config.MAX_GRAPH_DEPTH
            );
            writer.println();
            writer.println("# Ablacion final 80/20");
            writer.println();
            writer.println(
                "|Modelo|Precision@10|Recall@10|NDCG@10|RMSE|MAE|"
                + "Diversidad|Cobertura|Tiempo min|Finalizacion|Reproduccion|"
            );
            writer.println(
                "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|"
            );
            for (Map.Entry<String, ResultadoEvaluacion> entrada :
                    ablacion.entrySet()) {
                ResultadoEvaluacion r = entrada.getValue();
                writer.printf(
                    Locale.US,
                    "|%s|%.6f|%.6f|%.6f|%.6f|%.6f|%.6f|%.6f%%|%.6f|%.6f%%|%.6f%%|%n",
                    entrada.getKey(),
                    r.getPrecisionAt10(),
                    r.getRecallAt10(),
                    r.getNdcgAt10(),
                    r.getRmse(),
                    r.getMae(),
                    r.getDiversidad(),
                    r.getCobertura(),
                    r.getTiempoVisualizacionPromedio(),
                    r.getFinalizacionPromedio() * 100.0,
                    r.getTasaReproduccion()
                );
            }
        }
        System.out.println("Tabla exportada: " + archivo);
    }
}
