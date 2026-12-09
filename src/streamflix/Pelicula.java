package streamflix;

import java.util.Collections;
import java.util.List;

public class Pelicula {
    private final int id;
    private final String titulo;
    private final String genero;
    private final String director;
    private final String idioma;
    private final int anio;
    private final int duracionMinutos;
    private final int perfilPrincipal;
    private final int grupoSecuela;
    private final List<String> actores;
    private final List<String> palabrasClave;

    public Pelicula(int id, String titulo, String genero, String director,
                    String idioma, int anio, int duracionMinutos,
                    int perfilPrincipal, int grupoSecuela,
                    List<String> actores, List<String> palabrasClave) {
        this.id = id;
        this.titulo = titulo;
        this.genero = genero;
        this.director = director;
        this.idioma = idioma;
        this.anio = anio;
        this.duracionMinutos = duracionMinutos;
        this.perfilPrincipal = perfilPrincipal;
        this.grupoSecuela = grupoSecuela;
        this.actores = Collections.unmodifiableList(actores);
        this.palabrasClave = Collections.unmodifiableList(palabrasClave);
    }

    public int getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getGenero() {
        return genero;
    }

    public String getDirector() {
        return director;
    }

    public String getIdioma() {
        return idioma;
    }

    public int getAnio() {
        return anio;
    }

    public int getDuracionMinutos() {
        return duracionMinutos;
    }

    public int getPerfilPrincipal() {
        return perfilPrincipal;
    }

    public int getGrupoSecuela() {
        return grupoSecuela;
    }

    public List<String> getActores() {
        return actores;
    }

    public List<String> getPalabrasClave() {
        return palabrasClave;
    }
}
