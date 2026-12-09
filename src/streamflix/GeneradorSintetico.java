package streamflix;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class GeneradorSintetico {
    private static final String[] NOMBRES_PERFIL = {
        "Fan de accion",
        "Cinefilo de drama",
        "Familiar",
        "Comedia/Romance",
        "Ciencia ficcion/Terror"
    };

    private static final String[] GENEROS_POR_PERFIL = {
        "Accion", "Drama", "Familiar", "Comedia", "Ciencia ficcion"
    };

    private final Random random;

    public GeneradorSintetico(long semilla) {
        this.random = new Random(semilla);
    }

    public List<Usuario> generarUsuarios() {
        List<Usuario> usuarios = new ArrayList<>();
        String[] idiomas = {"Espanol", "Ingles", "Portugues"};

        for (int i = 1; i <= Config.USER_COUNT; i++) {
            int perfil = i % Config.LATENT_PROFILES;
            String idioma = idiomas[random.nextInt(idiomas.length)];
            int edad = 14 + random.nextInt(53);
            usuarios.add(new Usuario(i, perfil, NOMBRES_PERFIL[perfil], idioma, edad));
        }
        return usuarios;
    }

    public List<Pelicula> generarPeliculas() {
        List<Pelicula> peliculas = new ArrayList<>();
        String[] idiomas = {"Espanol", "Ingles", "Portugues"};
        String[] directores = {
            "Ana Torres", "Luis Ramirez", "Marta Silva",
            "Carlos Vega", "Elena Paredes"
        };

        for (int i = 1; i <= Config.MOVIE_COUNT; i++) {
            int perfil = (i - 1) % Config.LATENT_PROFILES;
            String genero = GENEROS_POR_PERFIL[perfil];
            int directorIndex = (i - 1) / 10 % directores.length;
            String director = directores[directorIndex];
            String idioma = idiomas[random.nextInt(idiomas.length)];
            int anio = 1998 + random.nextInt(29);
            int duracion = 78 + random.nextInt(80);
            int grupoSecuela = i % 25 == 0 ? i / 25 : -1;

            List<String> actores = List.of(
                "Actor " + (1 + random.nextInt(40)),
                "Actor " + (1 + random.nextInt(40))
            );

            List<String> palabrasClave = List.of(
                genero,
                "trama " + (1 + random.nextInt(10)),
                "emocion " + (1 + random.nextInt(5))
            );

            peliculas.add(new Pelicula(
                i,
                "Pelicula " + i,
                genero,
                director,
                idioma,
                anio,
                duracion,
                perfil,
                grupoSecuela,
                actores,
                palabrasClave
            ));
        }
        return peliculas;
    }

    public List<Interaccion> generarInteracciones(List<Usuario> usuarios,
                                                   List<Pelicula> peliculas) {
        List<Interaccion> interacciones = new ArrayList<>();
        Set<String> paresUnicos = new HashSet<>();
        int intentos = 0;

        while (interacciones.size() < Config.TARGET_INTERACTION_COUNT) {
            intentos++;
            Usuario usuario = usuarios.get(random.nextInt(usuarios.size()));
            Pelicula pelicula;

            // Regla inducida: 70 % de las peliculas corresponden al perfil
            // latente del usuario; el 30 % introduce variacion y ruido.
            if (random.nextDouble() < 0.70) {
                List<Pelicula> candidatas = peliculas.stream()
                    .filter(p -> p.getPerfilPrincipal() == usuario.getPerfilLatente())
                    .toList();
                pelicula = candidatas.get(random.nextInt(candidatas.size()));
            } else {
                pelicula = peliculas.get(random.nextInt(peliculas.size()));
            }

            String clave = usuario.getId() + "-" + pelicula.getId();
            if (!paresUnicos.add(clave)) {
                continue;
            }

            double afinidadPerfil = usuario.getPerfilLatente()
                == pelicula.getPerfilPrincipal() ? 1.25 : 0.15;
            double afinidadIdioma = usuario.getIdiomaPreferido()
                .equals(pelicula.getIdioma()) ? 0.35 : -0.10;
            double ruido = random.nextGaussian()
                * Config.RATING_NOISE_STD_DEV;
            double calificacion = 2.70 + afinidadPerfil + afinidadIdioma + ruido;
            calificacion = clamp(calificacion, 1.0, 5.0);

            double baseFinalizacion;
            if (calificacion >= 4.0) {
                baseFinalizacion = 0.82 + random.nextDouble() * 0.18;
            } else if (calificacion >= 3.0) {
                baseFinalizacion = 0.40 + random.nextDouble() * 0.45;
            } else {
                baseFinalizacion = 0.10 + random.nextDouble() * 0.55;
            }

            double finalizacion = clamp(baseFinalizacion, 0.05, 1.0);
            double tiempoVisto = pelicula.getDuracionMinutos()
                * finalizacion;

            interacciones.add(new Interaccion(
                usuario.getId(),
                pelicula.getId(),
                round(calificacion),
                round(tiempoVisto),
                round(finalizacion)
            ));

            // Salvaguarda tecnica frente a datos de gran cardinalidad.
            if (intentos > Config.TARGET_INTERACTION_COUNT * 20) {
                throw new IllegalStateException(
                    "No fue posible generar pares usuario-pelicula unicos");
            }
        }

        return interacciones;
    }

    public void exportarUsuarios(Path archivo,
                                 List<Usuario> usuarios) throws IOException {
        Files.createDirectories(archivo.getParent());
        try (PrintWriter writer = new PrintWriter(
                Files.newBufferedWriter(archivo, StandardCharsets.UTF_8))) {
            writer.println("usuario_id;perfil_latente;nombre_perfil;idioma;edad");
            for (Usuario usuario : usuarios) {
                writer.printf(
                    "%d;%d;%s;%s;%d%n",
                    usuario.getId(),
                    usuario.getPerfilLatente(),
                    usuario.getNombrePerfil(),
                    usuario.getIdiomaPreferido(),
                    usuario.getEdad()
                );
            }
        }
    }

    public void exportarPeliculas(Path archivo,
                                  List<Pelicula> peliculas) throws IOException {
        Files.createDirectories(archivo.getParent());
        try (PrintWriter writer = new PrintWriter(
                Files.newBufferedWriter(archivo, StandardCharsets.UTF_8))) {
            writer.println("pelicula_id;titulo;genero;director;idioma;anio;"
                + "duracion;perfil_principal;grupo_secuela");
            for (Pelicula pelicula : peliculas) {
                writer.printf(
                    "%d;%s;%s;%s;%s;%d;%d;%d;%d%n",
                    pelicula.getId(),
                    pelicula.getTitulo(),
                    pelicula.getGenero(),
                    pelicula.getDirector(),
                    pelicula.getIdioma(),
                    pelicula.getAnio(),
                    pelicula.getDuracionMinutos(),
                    pelicula.getPerfilPrincipal(),
                    pelicula.getGrupoSecuela()
                );
            }
        }
    }

    public void exportarInteracciones(Path archivo,
                                      List<Interaccion> interacciones) throws IOException {
        Files.createDirectories(archivo.getParent());
        try (PrintWriter writer = new PrintWriter(
                Files.newBufferedWriter(archivo, StandardCharsets.UTF_8))) {
            writer.println("usuario_id;pelicula_id;calificacion;"
                + "tiempo_visto_min;finalizacion;gusto");
            for (Interaccion interaccion : interacciones) {
                writer.printf(
                    "%d;%d;%.2f;%.2f;%.4f;%s%n",
                    interaccion.getUsuarioId(),
                    interaccion.getPeliculaId(),
                    interaccion.getCalificacion(),
                    interaccion.getTiempoVisto(),
                    interaccion.getFinalizacion(),
                    interaccion.isGusto()
                );
            }
        }
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
