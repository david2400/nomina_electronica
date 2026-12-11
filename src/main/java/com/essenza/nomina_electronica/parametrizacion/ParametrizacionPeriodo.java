package com.essenza.nomina_electronica.parametrizacion;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** La parametrización vigente en un periodo: una regla por concepto y un valor por parámetro. */
public record ParametrizacionPeriodo(int anio, int mes, List<ReglaConcepto> reglas, Map<Parametro, String> parametros) {

    public ParametrizacionPeriodo {
        reglas = reglas.stream().sorted(Comparator.comparingInt(ReglaConcepto::concepto)).toList();
        parametros = parametros.isEmpty() ? Map.of() : Map.copyOf(new EnumMap<>(parametros));
    }

    /** Conceptos que van a la sección, en orden. */
    public List<Integer> conceptos(Destino destino) {
        return reglas.stream().filter(r -> r.destino() == destino).map(ReglaConcepto::concepto).toList();
    }

    /** Conceptos de la sección con ese subtipo, en orden. */
    public List<Integer> conceptos(Destino destino, String subtipo) {
        return reglas.stream().filter(r -> r.destino() == destino && Objects.equals(r.subtipo(), subtipo))
                .map(ReglaConcepto::concepto).toList();
    }

    public List<ReglaConcepto> reglas(Destino destino) {
        return reglas.stream().filter(r -> r.destino() == destino).toList();
    }

    public Optional<ReglaConcepto> regla(int concepto) {
        return reglas.stream().filter(r -> r.concepto() == concepto).findFirst();
    }

    /** Valor vigente del parámetro. Falla si no tiene: el cálculo no puede inventarlo. */
    public String parametro(Parametro parametro) {
        String valor = parametros.get(parametro);
        if (valor == null) {
            throw new IllegalStateException("El parámetro " + parametro + " no tiene valor vigente en " + anio + "-" + mes + ".");
        }
        return valor;
    }
}
