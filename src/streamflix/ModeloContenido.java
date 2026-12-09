package streamflix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ModeloContenido {
    private final Map<Integer, Map<String, Integer>> perfilesUsuario;

    public ModeloContenido(List<Interaccion> entrenamiento,
                           List<Pelicula> peliculas) {
        Map<Integer, Pelicula> indicePeliculas = new HashMap<>();
        for (Pelicula pelicula : peliculas) {
            indicePeliculas.put(pelicula.getId(), pelicula);
        }

        this.perfilesUsuario = construirPerfiles(
            entrenamiento,
            indicePeliculas
        );
    }

    public List<PeliculaRecomendada> recomendar(
            Usuario usuario,
            List<Pelicula> catalogo,
            Set<Integer> yaVistas,
            int topN) {

        Map<String, Integer> perfil =
            perfilesUsuario.getOrDefault(usuario.getId(), Map.of());
        List<PeliculaRecomendada> ranking = new ArrayList<>();

        for (Pelicula pelicula : catalogo) {
            if (yaVistas.contains(pelicula.getId())) {
                continue;
            }

            double puntaje = puntajePelicula(pelicula, perfil);
            ranking.add(new PeliculaRecomendada(pelicula, puntaje));
        }

        ranking.sort(Comparator.comparingDouble(
            PeliculaRecomendada::getPuntaje).reversed());
        if (ranking.size() > topN) {
            return new ArrayList<>(ranking.subList(0, topN));
        }
        return ranking;
    }

    public double puntajePelicula(Pelicula pelicula,
                                  Usuario usuario,
                                  Map<Integer, Usuario> usuariosPorId) {
        Map<String, Integer> perfil =
            perfilesUsuario.getOrDefault(usuario.getId(), Map.of());
        return puntajePelicula(pelicula, perfil);
    }

    private double puntajePelicula(Pelicula pelicula,
                                   Map<String, Integer> perfil) {
        double puntaje = 0.0;

        puntaje += perfil.getOrDefault("genero:" + pelicula.getGenero(), 0);
        puntaje += perfil.getOrDefault("director:" + pelicula.getDirector(), 0) * 1.5;
        puntaje += perfil.getOrDefault("idioma:" + pelicula.getIdioma(), 0) * 1.2;
        puntaje += perfil.getOrDefault("perfil:" + pelicula.getPerfilPrincipal(), 0) * 2.0;

        for (String actor : pelicula.getActores()) {
            puntaje += perfil.getOrDefault("actor:" + actor, 0) * 1.3;
        }
        for (String palabra : pelicula.getPalabrasClave()) {
            puntaje += perfil.getOrDefault("clave:" + palabra, 0);
        }
        return puntaje;
    }

    private Map<Integer, Map<String, Integer>> construirPerfiles(
            List<Interaccion> interacciones,
            Map<Integer, Pelicula> peliculasPorId) {

        Map<Integer, Map<String, Integer>> perfiles = new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            Pelicula pelicula =
                peliculasPorId.get(interaccion.getPeliculaId());
            if (pelicula == null) {
                continue;
            }

            Map<String, Integer> perfil =
                perfiles.computeIfAbsent(
                    interaccion.getUsuarioId(),
                    id -> new HashMap<>()
                );

            if (interaccion.isGusto()) {
                perfil.merge("genero:" + pelicula.getGenero(), 1, Integer::sum);
                perfil.merge("director:" + pelicula.getDirector(), 1, Integer::sum);
                perfil.merge("idioma:" + pelicula.getIdioma(), 1, Integer::sum);
                perfil.merge("perfil:" + pelicula.getPerfilPrincipal(), 1, Integer::sum);
                for (String actor : pelicula.getActores()) {
                    perfil.merge("actor:" + actor, 1, Integer::sum);
                }
                for (String palabra : pelicula.getPalabrasClave()) {
                    perfil.merge("clave:" + palabra, 1, Integer::sum);
                }
            }
        }
        return perfiles;
    }
}
