package streamflix;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Fase3Main {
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

        ModeloColaborativo colaborativo =
            new ModeloColaborativo(division.getEntrenamiento());
        ModeloContenido contenido =
            new ModeloContenido(division.getEntrenamiento(), peliculas);
        BaselinePopularidad popularidad =
            new BaselinePopularidad(
                division.getEntrenamiento(),
                usuarios,
                peliculas
            );
        ModeloHibrido hibrido =
            new ModeloHibrido(
                colaborativo,
                contenido,
                popularidad,
                Config.ALPHA_K
            );

        Usuario usuarioEjemplo = usuarios.get(0);
        Set<Integer> yaVistas = new HashSet<>();
        for (Interaccion interaccion : division.getEntrenamiento()) {
            if (interaccion.getUsuarioId() == usuarioEjemplo.getId()) {
                yaVistas.add(interaccion.getPeliculaId());
            }
        }

        int n = yaVistas.size();
        List<PeliculaRecomendada> rankingColaborativo =
            colaborativo.recomendar(
                usuarioEjemplo,
                peliculas,
                yaVistas,
                Config.TOP_N
            );
        List<PeliculaRecomendada> rankingContenido =
            contenido.recomendar(
                usuarioEjemplo,
                peliculas,
                yaVistas,
                Config.TOP_N
            );
        List<PeliculaRecomendada> rankingHibrido =
            hibrido.recomendar(
                usuarioEjemplo,
                peliculas,
                yaVistas,
                Config.TOP_N,
                n
            );

        Usuario nuevoUsuario = new Usuario(
            9001,
            0,
            "Fan de accion",
            "Espanol",
            25
        );
        List<PeliculaRecomendada> rankingNuevo =
            hibrido.recomendar(
                nuevoUsuario,
                peliculas,
                Set.of(),
                Config.TOP_N,
                0
            );

        System.out.println("k de alpha: " + Config.ALPHA_K);
        System.out.printf(
            "Usuario ejemplo %d: %d interacciones; alpha=%.6f%n",
            usuarioEjemplo.getId(),
            n,
            hibrido.getAlpha(n)
        );
        imprimirRanking("Colaborativo", rankingColaborativo);
        imprimirRanking("Contenido", rankingContenido);
        imprimirRanking("Hibrido", rankingHibrido);
        imprimirRanking("Hibrido sin historial", rankingNuevo);
    }

    private static void imprimirRanking(
            String nombre,
            List<PeliculaRecomendada> ranking) {
        System.out.println(nombre + ":");
        for (PeliculaRecomendada recomendacion : ranking) {
            System.out.printf(
                "  %d - %s (%.6f)%n",
                recomendacion.getPelicula().getId(),
                recomendacion.getPelicula().getTitulo(),
                recomendacion.getPuntaje()
            );
        }
    }
}
