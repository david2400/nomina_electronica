package com.essenza.nomina_electronica.observacion;

import java.util.List;

/** Lista de observaciones: cada falla o diferencia encontrada en cualquier etapa. */
public interface Observaciones {

    void registrar(NuevaObservacion observacion);

    List<Observacion> deSolicitud(long solicitudId);
}
