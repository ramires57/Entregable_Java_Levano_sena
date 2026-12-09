package streamflix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class BaselinePopularidad {
    private final Map<Integer, String> generoMasVistoPorUsuario;
    private final Map<Integer, Double> popularidadPelicula;
    private final Map<Integer, Double> calificacionPromedioPelicula;
    private final Map<Integer, Double> finalizacionPromedioPelicula;

    public BaselinePopularidad(List<Interaccion> entrenamiento,
                               List<Usuario> usuarios,
                               List<Pelicula> peliculas) {
        Map<Integer, Pelicula> peliculasPorId = crearIndicePeliculas(peliculas);
        this.generoMasVistoPorUsuario =
            calcularGeneroMasVisto(entrenamiento, usuarios, peliculasPorId);
        this.popularidadPelicula =
            calcularConteo(entrenamiento);
        this.calificacionPromedioPelicula =
            calcularPromedioCalificaciones(entrenamiento);
        this.finalizacionPromedioPelicula =
            calcularPromedioFinalizacion(entrenamiento);
    }

    public List<PeliculaRecomendada> recomendar(
            Usuario usuario,
            List<Pelicula> catalogo,
            Set<Integer> yaVistas,
            int topN) {

        String generoPreferido =
            generoMasVistoPorUsuario.getOrDefault(usuario.getId(), "");

        List<PeliculaRecomendada> candidatos = new ArrayList<>();
        for (Pelicula pelicula : catalogo) {
            if (yaVistas.contains(pelicula.getId())) {
                continue;
            }

            double popularidad =
                popularidadPelicula.getOrDefault(pelicula.getId(), 0.0);
            double coincidenciaGenero =
                generoPreferido.equals(pelicula.getGenero()) ? 1.0 : 0.0;
            double puntaje = popularidad * 0.70 + coincidenciaGenero * 100.0;
            candidatos.add(new PeliculaRecomendada(pelicula, puntaje));
        }

        candidatos.sort(Comparator.comparingDouble(
            PeliculaRecomendada::getPuntaje).reversed());
        if (candidatos.size() > topN) {
            return new ArrayList<>(candidatos.subList(0, topN));
        }
        return candidatos;
    }

    public double predecirCalificacion(int peliculaId) {
        return calificacionPromedioPelicula.getOrDefault(peliculaId, 3.0);
    }

    public double getFinalizacionPromedio(int peliculaId) {
        return finalizacionPromedioPelicula.getOrDefault(peliculaId, 0.50);
    }

    private Map<Integer, String> calcularGeneroMasVisto(
            List<Interaccion> interacciones,
            List<Usuario> usuarios,
            Map<Integer, Pelicula> peliculasPorId) {

        Map<Integer, Map<String, Integer>> conteosPorUsuario =
            new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            Pelicula pelicula =
                peliculasPorId.get(interaccion.getPeliculaId());
            if (pelicula == null) {
                continue;
            }
            conteosPorUsuario
                .computeIfAbsent(interaccion.getUsuarioId(), id -> new HashMap<>());
            Map<String, Integer> conteos =
                conteosPorUsuario.get(interaccion.getUsuarioId());
            conteos.merge(pelicula.getGenero(), 1, Integer::sum);
        }

        Map<Integer, String> resultado = new HashMap<>();
        for (Usuario usuario : usuarios) {
            Map<String, Integer> conteos =
                conteosPorUsuario.get(usuario.getId());
            if (conteos == null || conteos.isEmpty()) {
                resultado.put(usuario.getId(), "");
                continue;
            }
            String genero = conteos.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("");
            resultado.put(usuario.getId(), genero);
        }
        return resultado;
    }

    private Map<Integer, Double> calcularConteo(
            List<Interaccion> interacciones) {
        Map<Integer, Double> conteos = new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            conteos.merge(interaccion.getPeliculaId(), 1.0, Double::sum);
        }
        return conteos;
    }

    private Map<Integer, Double> calcularPromedioCalificaciones(
            List<Interaccion> interacciones) {
        Map<Integer, SumaContador> acumulados = new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            acumulados.computeIfAbsent(
                interaccion.getPeliculaId(), id -> new SumaContador());
            acumulados.get(interaccion.getPeliculaId())
                .agregar(interaccion.getCalificacion());
        }

        Map<Integer, Double> resultado = new HashMap<>();
        for (Map.Entry<Integer, SumaContador> entrada : acumulados.entrySet()) {
            resultado.put(
                entrada.getKey(),
                entrada.getValue().promedio()
            );
        }
        return resultado;
    }

    private Map<Integer, Double> calcularPromedioFinalizacion(
            List<Interaccion> interacciones) {
        Map<Integer, SumaContador> acumulados = new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            acumulados.computeIfAbsent(
                interaccion.getPeliculaId(), id -> new SumaContador());
            acumulados.get(interaccion.getPeliculaId())
                .agregar(interaccion.getFinalizacion());
        }

        Map<Integer, Double> resultado = new HashMap<>();
        for (Map.Entry<Integer, SumaContador> entrada : acumulados.entrySet()) {
            resultado.put(
                entrada.getKey(),
                entrada.getValue().promedio()
            );
        }
        return resultado;
    }

    private Map<Integer, Pelicula> crearIndicePeliculas(
            List<Pelicula> peliculas) {
        Map<Integer, Pelicula> indice = new HashMap<>();
        for (Pelicula pelicula : peliculas) {
            indice.put(pelicula.getId(), pelicula);
        }
        return indice;
    }

    private static class SumaContador {
        private double suma;
        private int contador;

        void agregar(double valor) {
            suma += valor;
            contador++;
        }

        double promedio() {
            return contador == 0 ? 3.0 : suma / contador;
        }
    }
}
