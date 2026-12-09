package streamflix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ModeloHibrido {
    private final ModeloColaborativo colaborativo;
    private final ModeloContenido contenido;
    private final BaselinePopularidad popularidad;
    private final int k;

    public ModeloHibrido(ModeloColaborativo colaborativo,
                         ModeloContenido contenido,
                         BaselinePopularidad popularidad,
                         int k) {
        this.colaborativo = colaborativo;
        this.contenido = contenido;
        this.popularidad = popularidad;
        this.k = k;
    }

    public List<PeliculaRecomendada> recomendar(
            Usuario usuario,
            List<Pelicula> catalogo,
            Set<Integer> yaVistas,
            int topN,
            int numeroInteracciones) {

        if (numeroInteracciones == 0) {
            return recomendarSinHistorial(usuario, catalogo, yaVistas, topN);
        }

        double alpha =
            numeroInteracciones / (double) (numeroInteracciones + k);

        Map<Integer, Double> puntajesColaborativos =
            colaborativo.predecirCatalogo(usuario.getId(), yaVistas);

        List<PeliculaRecomendada> resultado = new ArrayList<>();
        for (Pelicula pelicula : catalogo) {
            if (yaVistas.contains(pelicula.getId())) {
                continue;
            }

            double colaborativoNormalizado =
                normalizar5(puntajesColaborativos
                    .getOrDefault(pelicula.getId(), 3.0));

            double contenidoNormalizado =
                normalizarContenido(
                    contenido.puntajePelicula(pelicula, usuario, Map.of())
                );

            double puntaje =
                alpha * colaborativoNormalizado
                + (1.0 - alpha) * contenidoNormalizado;

            resultado.add(new PeliculaRecomendada(pelicula, puntaje));
        }

        resultado.sort(Comparator.comparingDouble(
            PeliculaRecomendada::getPuntaje).reversed());
        if (resultado.size() > topN) {
            return new ArrayList<>(resultado.subList(0, topN));
        }
        return resultado;
    }

    public double getAlpha(int numeroInteracciones) {
        return numeroInteracciones == 0
            ? 0.0
            : numeroInteracciones / (double) (numeroInteracciones + k);
    }

    private List<PeliculaRecomendada> recomendarSinHistorial(
            Usuario usuario,
            List<Pelicula> catalogo,
            Set<Integer> yaVistas,
            int topN) {

        List<PeliculaRecomendada> popularesSegmentadas =
            new ArrayList<>();

        for (Pelicula pelicula : catalogo) {
            if (yaVistas.contains(pelicula.getId())) {
                continue;
            }

            double coincidenciaOnboarding =
                usuario.getPerfilLatente()
                    == pelicula.getPerfilPrincipal()
                    ? 100.0
                    : 0.0;
            double coincidenciaIdioma =
                usuario.getIdiomaPreferido().equals(pelicula.getIdioma())
                    ? 20.0
                    : 0.0;
            double puntaje =
                coincidenciaOnboarding
                + coincidenciaIdioma
                + popularidad.getFinalizacionPromedio(pelicula.getId()) * 10.0;

            popularesSegmentadas.add(
                new PeliculaRecomendada(pelicula, puntaje)
            );
        }

        popularesSegmentadas.sort(Comparator.comparingDouble(
            PeliculaRecomendada::getPuntaje).reversed());
        if (popularesSegmentadas.size() > topN) {
            return new ArrayList<>(
                popularesSegmentadas.subList(0, topN)
            );
        }
        return popularesSegmentadas;
    }

    private double normalizar5(double valor) {
        return Math.max(0.0, Math.min(1.0, valor / 5.0));
    }

    private double normalizarContenido(double valor) {
        return 1.0 - Math.exp(-valor / 5.0);
    }
}
