package streamflix;

public class Usuario {
    private final int id;
    private final int perfilLatente;
    private final String nombrePerfil;
    private final String idiomaPreferido;
    private final int edad;

    public Usuario(int id, int perfilLatente, String nombrePerfil,
                   String idiomaPreferido, int edad) {
        this.id = id;
        this.perfilLatente = perfilLatente;
        this.nombrePerfil = nombrePerfil;
        this.idiomaPreferido = idiomaPreferido;
        this.edad = edad;
    }

    public int getId() {
        return id;
    }

    public int getPerfilLatente() {
        return perfilLatente;
    }

    public String getNombrePerfil() {
        return nombrePerfil;
    }

    public String getIdiomaPreferido() {
        return idiomaPreferido;
    }

    public int getEdad() {
        return edad;
    }

    @Override
    public String toString() {
        return "Usuario{id=" + id + ", perfil=" + nombrePerfil + ", idioma=" + idiomaPreferido + "}";
    }
}
