package com.essenza.nomina_electronica.registro;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Registro de nómina electrónica: la nómina de un empleado en un periodo, completa.
 * <p>
 * Cada sección tiene el nombre de la tabla de NOMINAEL donde se publicará (por ejemplo
 * {@code nel_trabajador}) y sus filas usan los mismos nombres de columna. Así se guarda tal cual,
 * se compara con versiones anteriores y después se publica sin traducciones.
 * <p>
 * Los valores se guardan como texto normalizado: números sin ceros sobrantes a la derecha
 * y fechas en formato ISO (ver {@link Valores}). Las secciones, las columnas y las filas de cada
 * sección quedan ordenadas para que la huella no dependa del orden en que se armó el registro.
 */
public record RegistroNomina(int anio, int mes, String empleado, Map<String, List<Map<String, String>>> secciones) {

    public RegistroNomina {
        Objects.requireNonNull(empleado, "empleado");
        Map<String, List<Map<String, String>>> ordenadas = new TreeMap<>();
        secciones.forEach((nombre, filas) -> {
            List<Map<String, String>> copia = new ArrayList<>();
            for (Map<String, String> fila : filas) {
                copia.add(Collections.unmodifiableMap(new TreeMap<>(fila)));
            }
            copia.sort(Comparator.comparing(RegistroNomina::claveDeOrden));
            ordenadas.put(nombre, List.copyOf(copia));
        });
        secciones = Collections.unmodifiableMap(ordenadas);
    }

    /** Orden estable de las filas: por sus columnas y valores (null va primero). */
    private static String claveDeOrden(Map<String, String> fila) {
        StringBuilder clave = new StringBuilder();
        fila.forEach((c, v) -> clave.append(c).append('=').append(v == null ? "" : "\u0001" + v).append('\u0000'));
        return clave.toString();
    }

    public List<Map<String, String>> seccion(String nombre) {
        return secciones.getOrDefault(nombre, List.of());
    }

    /** SHA-256 del contenido en forma canónica. Dos registros con el mismo contenido tienen la misma huella. */
    public String huella() {
        StringBuilder texto = new StringBuilder();
        texto.append(anio).append('|').append(mes).append('|').append(empleado).append('\n');
        secciones.forEach((nombre, filas) -> {
            texto.append('[').append(nombre).append("]\n");
            for (Map<String, String> fila : filas) {
                fila.forEach((columna, valor) -> texto.append(columna).append('=')
                        .append(valor == null ? "␀" : valor.replace("\n", "\\n")).append(';'));
                texto.append('\n');
            }
        });
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(texto.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Secciones que cambiaron frente a otro registro, con una descripción corta de cada una. */
    public Map<String, String> diferenciasCon(RegistroNomina anterior) {
        Map<String, String> diferencias = new LinkedHashMap<>();
        TreeSet<String> nombres = new TreeSet<>(secciones.keySet());
        nombres.addAll(anterior.secciones.keySet());
        for (String nombre : nombres) {
            List<Map<String, String>> nuevas = seccion(nombre);
            List<Map<String, String>> viejas = anterior.seccion(nombre);
            if (nuevas.equals(viejas)) {
                continue;
            }
            if (nuevas.size() != viejas.size()) {
                diferencias.put(nombre, "antes " + viejas.size() + " filas, ahora " + nuevas.size());
            } else {
                diferencias.put(nombre, describirCambios(viejas, nuevas));
            }
        }
        return diferencias;
    }

    private static String describirCambios(List<Map<String, String>> viejas, List<Map<String, String>> nuevas) {
        List<String> cambios = new ArrayList<>();
        for (int i = 0; i < nuevas.size(); i++) {
            Map<String, String> vieja = viejas.get(i);
            Map<String, String> nueva = nuevas.get(i);
            TreeSet<String> columnas = new TreeSet<>(nueva.keySet());
            columnas.addAll(vieja.keySet());
            for (String c : columnas) {
                if (!Objects.equals(vieja.get(c), nueva.get(c))) {
                    cambios.add(c + ": " + vieja.get(c) + " -> " + nueva.get(c));
                }
            }
        }
        return String.join("; ", cambios);
    }
}
