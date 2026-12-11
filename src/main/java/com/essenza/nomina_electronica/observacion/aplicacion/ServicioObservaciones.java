package com.essenza.nomina_electronica.observacion.aplicacion;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.essenza.nomina_electronica.observacion.NuevaObservacion;
import com.essenza.nomina_electronica.observacion.Observacion;
import com.essenza.nomina_electronica.observacion.Observaciones;
import com.essenza.nomina_electronica.observacion.infraestructura.ObservacionRepositorio;

@Service
class ServicioObservaciones implements Observaciones {

    private final ObservacionRepositorio repositorio;
    private final Clock reloj;

    ServicioObservaciones(ObservacionRepositorio repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    @Override
    public void registrar(NuevaObservacion observacion) {
        repositorio.insertar(observacion, LocalDateTime.now(reloj));
    }

    @Override
    public List<Observacion> deSolicitud(long solicitudId) {
        return repositorio.deSolicitud(solicitudId);
    }
}
