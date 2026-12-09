package streamflix;

public class PeliculaRecomendada {
    private final Pelicula pelicula;
    private final double puntaje;

    public PeliculaRecomendada(Pelicula pelicula, double puntaje) {
        this.pelicula = pelicula;
        this.puntaje = puntaje;
    }

    public Pelicula getPelicula() {
        return pelicula;
    }

    public double getPuntaje() {
        return puntaje;
    }
}
