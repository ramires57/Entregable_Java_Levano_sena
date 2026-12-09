package streamflix;

import java.util.List;
import java.util.Locale;

public class Fase2Main {
    public static void main(String[] args) throws Exception {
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

        BaselinePopularidad baseline = new BaselinePopularidad(
            division.getEntrenamiento(),
            usuarios,
            peliculas
        );

        Evaluador evaluador = new Evaluador(usuarios, peliculas);
        ResultadoEvaluacion resultado = evaluador.evaluar(
            division.getEntrenamiento(),
            division.getPrueba(),
            baseline
        );

        System.out.printf(
            "Entrenamiento: %d interacciones (%.1f%%)%n",
            division.getEntrenamiento().size(),
            division.getEntrenamiento().size() * 100.0
                / interacciones.size()
        );
        System.out.printf(
            "Prueba: %d interacciones (%.1f%%)%n",
            division.getPrueba().size(),
            division.getPrueba().size() * 100.0
                / interacciones.size()
        );
        System.out.println();
        System.out.println("Baseline Popularidad + genero mas visto");
        System.out.printf("Precision@10: %.6f%n",
            resultado.getPrecisionAt10());
        System.out.printf("Recall@10: %.6f%n",
            resultado.getRecallAt10());
        System.out.printf("NDCG@10: %.6f%n",
            resultado.getNdcgAt10());
        System.out.printf("RMSE: %.6f%n",
            resultado.getRmse());
        System.out.printf("MAE: %.6f%n",
            resultado.getMae());
        System.out.printf("Diversidad: %.6f%n",
            resultado.getDiversidad());
        System.out.printf("Cobertura de catalogo: %.6f%%%n",
            resultado.getCobertura());
        System.out.printf("Tiempo promedio de visualizacion: %.6f minutos%n",
            resultado.getTiempoVisualizacionPromedio());
        System.out.printf("Finalizacion promedio simulada: %.6f%%%n",
            resultado.getFinalizacionPromedio() * 100.0);
        System.out.printf("Tasa de reproduccion simulada: %.6f%%%n",
            resultado.getTasaReproduccion());
    }
}
