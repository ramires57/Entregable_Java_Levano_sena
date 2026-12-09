package streamflix;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Fase5Main {
    public static void main(String[] args) {
        Locale.setDefault(Locale.US);

        GeneradorSintetico generador =
            new GeneradorSintetico(Config.RANDOM_SEED);
        List<Usuario> usuarios = generador.generarUsuarios();
        List<Pelicula> peliculas = generador.generarPeliculas();

        GrafoPeliculas grafo = new GrafoPeliculas(peliculas);

        int origen = peliculas.get(0).getId();
        double puntajeOrigen = 1.0;
        int corridas = 5;

        long sumaSin = 0L;
        long sumaCon = 0L;
        Map<Integer, Double> resultadoSin = null;
        Map<Integer, Double> resultadoCon = null;

        for (int i = 0; i < corridas; i++) {
            long inicioSin = System.nanoTime();
            resultadoSin = grafo.expandirSinMemoizacion(
                origen,
                puntajeOrigen,
                Config.MAX_GRAPH_DEPTH
            );
            sumaSin += System.nanoTime() - inicioSin;

            long inicioCon = System.nanoTime();
            resultadoCon = grafo.expandirConMemoizacion(
                origen,
                puntajeOrigen,
                Config.MAX_GRAPH_DEPTH
            );
            sumaCon += System.nanoTime() - inicioCon;
        }

        double promedioSinMs =
            sumaSin / 1_000_000.0 / corridas;
        double promedioConMs =
            sumaCon / 1_000_000.0 / corridas;

        System.out.println("Grafo construido:");
        System.out.println("- Peliculas: " + peliculas.size());
        System.out.println("- Aristas: " + grafo.cantidadAristas());
        System.out.println("- Nodo origen: " + origen);
        System.out.println("- Profundidad maxima: " + Config.MAX_GRAPH_DEPTH);
        System.out.println("- Factor de decaimiento: " + Config.DECAY_FACTOR);
        System.out.println("- Corridas: " + corridas);
        System.out.printf(
            "- Promedio sin memoizacion: %.6f ms%n",
            promedioSinMs
        );
        System.out.printf(
            "- Promedio con memoizacion: %.6f ms%n",
            promedioConMs
        );

        double mejora = promedioSinMs == 0.0
            ? 0.0
            : (promedioSinMs - promedioConMs) * 100.0 / promedioSinMs;
        System.out.printf(
            "- Mejora medida: %.2f%%%n",
            mejora
        );
        System.out.println(
            "- Vecinos encontrados sin memoizacion: "
            + (resultadoSin == null ? 0 : resultadoSin.size())
        );
        System.out.println(
            "- Vecinos encontrados con memoizacion: "
            + (resultadoCon == null ? 0 : resultadoCon.size())
        );

        imprimirMayores("Sin memoizacion", resultadoSin);
        imprimirMayores("Con memoizacion", resultadoCon);
    }

    private static void imprimirMayores(
            String nombre,
            Map<Integer, Double> resultado) {
        System.out.println(nombre + " - mayores puntajes:");
        if (resultado == null) {
            return;
        }

        resultado.entrySet().stream()
            .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed())
            .limit(10)
            .forEach(entrada ->
                System.out.printf(
                    "  Pelicula %d: %.8f%n",
                    entrada.getKey(),
                    entrada.getValue()
                )
            );
    }
}
