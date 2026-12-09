package streamflix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ModeloColaborativo {
    private final List<Interaccion> entrenamiento;
    private final Map<Integer, Map<Integer, Double>> vectoresUsuario;

    public ModeloColaborativo(List<Interaccion> entrenamiento) {
        this.entrenamiento = entrenamiento;
        this.vectoresUsuario = construirVectores();
    }

    public double similitudCoseno(int usuarioA, int usuarioB) {
        Map<Integer, Double> vectorA =
            vectoresUsuario.getOrDefault(usuarioA, Map.of());
        Map<Integer, Double> vectorB =
            vectoresUsuario.getOrDefault(usuarioB, Map.of());

        double producto = 0.0;
        double normaA = 0.0;
        double normaB = 0.0;

        for (double valor : vectorA.values()) {
            normaA += valor * valor;
        }
        for (double valor : vectorB.values()) {
            normaB += valor * valor;
        }

        Set<Integer> peliculasComunes = new HashSet<>(vectorA.keySet());
        peliculasComunes.retainAll(vectorB.keySet());
        for (int peliculaId : peliculasComunes) {
            producto += vectorA.get(peliculaId) * vectorB.get(peliculaId);
        }

        double denominador = Math.sqrt(normaA) * Math.sqrt(normaB);
        return denominador == 0.0 ? 0.0 : producto / denominador;
    }

    public List<PeliculaRecomendada> recomendar(
            Usuario usuario,
            List<Pelicula> catalogo,
            Set<Integer> yaVistas,
            int topN) {

        Map<Integer, Double> predicciones =
            predecirCatalogo(usuario.getId(), yaVistas);
        List<PeliculaRecomendada> ranking = new ArrayList<>();

        for (Pelicula pelicula : catalogo) {
            if (!yaVistas.contains(pelicula.getId())) {
                ranking.add(new PeliculaRecomendada(
                    pelicula,
                    predicciones.getOrDefault(pelicula.getId(), 0.0)
                ));
            }
        }

        ranking.sort(Comparator.comparingDouble(
            PeliculaRecomendada::getPuntaje).reversed());
        if (ranking.size() > topN) {
            return new ArrayList<>(ranking.subList(0, topN));
        }
        return ranking;
    }

    public Map<Integer, Double> predecirCatalogo(
            int usuarioId,
            Set<Integer> peliculasExcluidas) {

        Map<Integer, Double> resultado = new HashMap<>();
        Map<Integer, Map<Integer, Double>> usuariosPorVecino =
            new HashMap<>(vectoresUsuario);
        usuariosPorVecino.remove(usuarioId);

        Map<Integer, Double> promedioVecinos = new HashMap<>();
        Map<Integer, Double> sumaPesos = new HashMap<>();

        for (Map.Entry<Integer, Map<Integer, Double>> entrada :
                usuariosPorVecino.entrySet()) {
            int vecinoId = entrada.getKey();
            double similitud = similitudCoseno(usuarioId, vecinoId);
            if (similitud <= 0.0) {
                continue;
            }

            for (Map.Entry<Integer, Double> calificacion :
                    entrada.getValue().entrySet()) {
                int peliculaId = calificacion.getKey();
                if (peliculasExcluidas.contains(peliculaId)) {
                    continue;
                }
                promedioVecinos.merge(
                    peliculaId,
                    similitud * calificacion.getValue(),
                    Double::sum
                );
                sumaPesos.merge(peliculaId, similitud, Double::sum);
            }
        }

        for (Map.Entry<Integer, Double> entrada : promedioVecinos.entrySet()) {
            double peso = sumaPesos.getOrDefault(entrada.getKey(), 0.0);
            if (peso > 0.0) {
                resultado.put(entrada.getKey(), entrada.getValue() / peso);
            }
        }
        return resultado;
    }

    private Map<Integer, Map<Integer, Double>> construirVectores() {
        Map<Integer, Map<Integer, Double>> vectores = new HashMap<>();
        for (Interaccion interaccion : entrenamiento) {
            vectores
                .computeIfAbsent(interaccion.getUsuarioId(), id -> new HashMap<>());
            vectores.get(interaccion.getUsuarioId()).put(
                interaccion.getPeliculaId(),
                interaccion.getCalificacion()
            );
        }
        return vectores;
    }
}
