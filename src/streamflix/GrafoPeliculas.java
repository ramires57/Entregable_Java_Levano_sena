package streamflix;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GrafoPeliculas {
    private final Map<Integer, List<AristaPelicula>> adyacencias;
    private final Map<String, Map<Integer, Double>> cacheExpansion;

    public GrafoPeliculas(List<Pelicula> peliculas) {
        this.adyacencias = construirGrafo(peliculas);
        this.cacheExpansion = new HashMap<>();
    }

    public Map<Integer, Double> expandirSinMemoizacion(
            int origen,
            double puntajeOrigen,
            int profundidadMaxima) {
        Map<Integer, Double> resultado = new HashMap<>();
        recorrerSinMemoizacion(
            origen,
            puntajeOrigen,
            0,
            profundidadMaxima,
            new HashSet<>(),
            resultado
        );
        resultado.remove(origen);
        return resultado;
    }

    public Map<Integer, Double> expandirConMemoizacion(
            int origen,
            double puntajeOrigen,
            int profundidadMaxima) {
        String clave = origen + "-" + profundidadMaxima
            + "-" + String.format(java.util.Locale.US, "%.6f", puntajeOrigen);
        Map<Integer, Double> cacheado = cacheExpansion.get(clave);
        if (cacheado != null) {
            return cacheado;
        }

        Map<Integer, Double> resultado = new HashMap<>();
        Map<String, Double> memo = new HashMap<>();
        Set<Integer> visitados = new HashSet<>();

        recorrerConMemoizacion(
            origen,
            puntajeOrigen,
            0,
            profundidadMaxima,
            visitados,
            memo,
            resultado
        );
        resultado.remove(origen);
        Map<Integer, Double> resultadoCacheable =
            new HashMap<>(resultado);
        cacheExpansion.put(clave, resultadoCacheable);
        return resultadoCacheable;
    }

    public int cantidadAristas() {
        int cantidad = 0;
        for (List<AristaPelicula> aristas : adyacencias.values()) {
            cantidad += aristas.size();
        }
        return cantidad;
    }

    public List<AristaPelicula> getVecinos(int peliculaId) {
        return adyacencias.getOrDefault(peliculaId, List.of());
    }

    private Map<Integer, List<AristaPelicula>> construirGrafo(
            List<Pelicula> peliculas) {
        Map<Integer, List<AristaPelicula>> grafo = new HashMap<>();
        for (Pelicula pelicula : peliculas) {
            grafo.put(pelicula.getId(), new ArrayList<>());
        }

        for (Pelicula origen : peliculas) {
            List<AristaPelicula> aristas = grafo.get(origen.getId());
            for (Pelicula candidato : peliculas) {
                if (origen.getId() == candidato.getId()) {
                    continue;
                }

                double peso = 0.0;
                if (origen.getGrupoSecuela() >= 0
                        && origen.getGrupoSecuela()
                            == candidato.getGrupoSecuela()) {
                    peso += 1.0;
                }
                if (origen.getDirector().equals(candidato.getDirector())) {
                    peso += 0.8;
                }
                if (origen.getGenero().equals(candidato.getGenero())) {
                    peso += 0.5;
                }

                Set<String> palabrasOrigen =
                    new HashSet<>(origen.getPalabrasClave());
                Set<String> palabrasCandidato =
                    new HashSet<>(candidato.getPalabrasClave());
                Set<String> comunes = new HashSet<>(palabrasOrigen);
                comunes.retainAll(palabrasCandidato);
                peso += comunes.size() * 0.2;

                if (peso >= 0.7) {
                    aristas.add(new AristaPelicula(
                        candidato.getId(),
                        peso
                    ));
                }
            }
        }
        return grafo;
    }

    private void recorrerSinMemoizacion(
            int nodo,
            double puntaje,
            int profundidad,
            int profundidadMaxima,
            Set<Integer> visitados,
            Map<Integer, Double> resultado) {

        if (visitados.contains(nodo)
                || profundidad > profundidadMaxima) {
            return;
        }

        Set<Integer> nuevosVisitados = new HashSet<>(visitados);
        nuevosVisitados.add(nodo);

        resultado.merge(nodo, puntaje, Math::max);

        if (profundidad == profundidadMaxima) {
            return;
        }

        for (AristaPelicula arista : adyacencias.getOrDefault(nodo, List.of())) {
            double puntajeVecino =
                puntaje * arista.getPeso()
                    * Math.pow(
                        Config.DECAY_FACTOR,
                        profundidad + 1
                    );
            recorrerSinMemoizacion(
                arista.getDestino(),
                puntajeVecino,
                profundidad + 1,
                profundidadMaxima,
                nuevosVisitados,
                resultado
            );
        }
    }

    private void recorrerConMemoizacion(
            int nodo,
            double puntaje,
            int profundidad,
            int profundidadMaxima,
            Set<Integer> visitados,
            Map<String, Double> memo,
            Map<Integer, Double> resultado) {

        if (visitados.contains(nodo)
                || profundidad > profundidadMaxima) {
            return;
        }

        String clave = nodo + "-" + profundidad;
        double mejorMemo = memo.getOrDefault(clave, Double.NEGATIVE_INFINITY);
        if (puntaje <= mejorMemo) {
            return;
        }
        memo.put(clave, puntaje);

        Set<Integer> nuevosVisitados = new HashSet<>(visitados);
        nuevosVisitados.add(nodo);
        resultado.merge(nodo, puntaje, Math::max);

        if (profundidad == profundidadMaxima) {
            return;
        }

        for (AristaPelicula arista : adyacencias.getOrDefault(nodo, List.of())) {
            double puntajeVecino =
                puntaje * arista.getPeso()
                    * Math.pow(
                        Config.DECAY_FACTOR,
                        profundidad + 1
                    );
            recorrerConMemoizacion(
                arista.getDestino(),
                puntajeVecino,
                profundidad + 1,
                profundidadMaxima,
                nuevosVisitados,
                memo,
                resultado
            );
        }
    }

    public static class AristaPelicula {
        private final int destino;
        private final double peso;

        public AristaPelicula(int destino, double peso) {
            this.destino = destino;
            this.peso = peso;
        }

        public int getDestino() {
            return destino;
        }

        public double getPeso() {
            return peso;
        }
    }
}
