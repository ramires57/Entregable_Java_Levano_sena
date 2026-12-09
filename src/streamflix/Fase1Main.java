package streamflix;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class Fase1Main {
    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.US);

        GeneradorSintetico generador =
            new GeneradorSintetico(Config.RANDOM_SEED);

        List<Usuario> usuarios = generador.generarUsuarios();
        List<Pelicula> peliculas = generador.generarPeliculas();
        List<Interaccion> interacciones =
            generador.generarInteracciones(usuarios, peliculas);

        Path salida = Path.of("output", "fase1");
        generador.exportarUsuarios(salida.resolve("usuarios.csv"), usuarios);
        generador.exportarPeliculas(salida.resolve("peliculas.csv"), peliculas);
        generador.exportarInteracciones(
            salida.resolve("interacciones.csv"),
            interacciones
        );

        AnalizadorCorrelaciones analizador =
            new AnalizadorCorrelaciones();
        AnalizadorCorrelaciones.ResultadoCorrelacion resultado =
            analizador.analizar(usuarios, peliculas, interacciones);

        System.out.printf(
            "Semilla: %d%n",
            Config.RANDOM_SEED
        );
        System.out.printf(
            "Usuarios generados: %d%n",
            usuarios.size()
        );
        System.out.printf(
            "Peliculas generadas: %d%n",
            peliculas.size()
        );
        System.out.printf(
            "Interacciones generadas: %d%n",
            interacciones.size()
        );
        System.out.printf(
            "Correlacion Pearson calificacion/finalizacion: %.4f%n",
            resultado.getCalificacionFinalizacion()
        );
        System.out.printf(
            "Calificaciones altas con finalizacion >80%%: %d/%d (%.2f%%)%n",
            resultado.getFinalizadasConCalificacionAlta(),
            resultado.getInteraccionesCalificacionAlta(),
            resultado.getPorcentajeCalificacionAltaFinalizada()
        );
        System.out.printf(
            "Interacciones que coinciden con el perfil latente: %.2f%%%n",
            resultado.getPorcentajeCoincidenciasPerfil()
        );
        System.out.println("Archivos CSV:");
        System.out.println("- " + salida.resolve("usuarios.csv"));
        System.out.println("- " + salida.resolve("peliculas.csv"));
        System.out.println("- " + salida.resolve("interacciones.csv"));
    }
}
