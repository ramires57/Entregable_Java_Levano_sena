package streamflix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DivisionDatos {
    private final List<Interaccion> entrenamiento;
    private final List<Interaccion> prueba;

    public DivisionDatos(List<Interaccion> interacciones, long semilla,
                         double proporcionEntrenamiento) {
        List<Interaccion> copia = new ArrayList<>(interacciones);
        Collections.shuffle(copia, new java.util.Random(semilla));

        int limite = (int) Math.round(copia.size() * proporcionEntrenamiento);
        this.entrenamiento = new ArrayList<>(copia.subList(0, limite));
        this.prueba = new ArrayList<>(copia.subList(limite, copia.size()));
    }

    public List<Interaccion> getEntrenamiento() {
        return entrenamiento;
    }

    public List<Interaccion> getPrueba() {
        return prueba;
    }
}
