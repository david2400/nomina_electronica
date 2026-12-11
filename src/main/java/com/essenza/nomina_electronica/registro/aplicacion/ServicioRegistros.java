package com.essenza.nomina_electronica.registro.aplicacion;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.essenza.nomina_electronica.registro.EstadoRegistro;
import com.essenza.nomina_electronica.registro.RegistroNomina;
import com.essenza.nomina_electronica.registro.Registros;
import com.essenza.nomina_electronica.registro.ResultadoGuardado;
import com.essenza.nomina_electronica.registro.ResultadoGuardado.Accion;
import com.essenza.nomina_electronica.registro.infraestructura.RegistroRepositorio;
import com.essenza.nomina_electronica.registro.infraestructura.RegistroRepositorio.Fila;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
class ServicioRegistros implements Registros {

    private static final Logger log = LoggerFactory.getLogger(ServicioRegistros.class);
    private static final TypeReference<Map<String, List<Map<String, String>>>> TIPO_SECCIONES = new TypeReference<>() {
    };

    private final RegistroRepositorio repositorio;
    private final JsonMapper json;
    private final Clock reloj;

    ServicioRegistros(RegistroRepositorio repositorio, JsonMapper json, Clock reloj) {
        this.repositorio = repositorio;
        this.json = json;
        this.reloj = reloj;
    }

    @Override
    @Transactional
    public ResultadoGuardado guardar(RegistroNomina registro, long solicitudId, boolean conObservaciones) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        EstadoRegistro estadoNuevo = conObservaciones ? EstadoRegistro.CON_OBSERVACIONES : EstadoRegistro.LISTO;
        String huella = registro.huella();

        Optional<Fila> existente = repositorio.buscarParaActualizar(registro.anio(), registro.mes(), registro.empleado());
        if (existente.isEmpty()) {
            long id = repositorio.crear(registro.anio(), registro.mes(), registro.empleado(), estadoNuevo, ahora);
            repositorio.insertarVersion(id, 1, huella, aJson(registro), solicitudId, ahora);
            return new ResultadoGuardado(Accion.CREADO, 1, Map.of());
        }

        Fila actual = existente.get();
        if (actual.estado() == EstadoRegistro.ELIMINACION_ENVIADA || actual.estado() == EstadoRegistro.ELIMINADO) {
            return new ResultadoGuardado(Accion.ELIMINADO, actual.versionVigente(), Map.of());
        }
        if (actual.huella().equals(huella)) {
            if (!actual.estado().bloqueado() && actual.estado() != estadoNuevo) {
                repositorio.actualizar(actual.id(), estadoNuevo, actual.versionVigente(), ahora);
            }
            return new ResultadoGuardado(Accion.SIN_CAMBIOS, actual.versionVigente(), Map.of());
        }

        Map<String, String> diferencias = registro.diferenciasCon(deJson(actual, registro));
        if (actual.estado().bloqueado()) {
            Integer enviada = actual.versionEnviada();
            if (enviada != null && enviada != actual.versionVigente()
                    && repositorio.huellaDeVersion(actual.id(), enviada).filter(huella::equals).isPresent()) {
                // Volvió a quedar igual a lo enviado: ya no hace falta la nota de ajuste.
                repositorio.actualizar(actual.id(), actual.estado(), enviada, ahora);
                return new ResultadoGuardado(Accion.SIN_CAMBIOS, enviada, Map.of());
            }
            int version = actual.versionVigente() + 1;
            repositorio.insertarVersion(actual.id(), version, huella, aJson(registro), solicitudId, ahora);
            repositorio.actualizar(actual.id(), actual.estado(), version, ahora);
            return new ResultadoGuardado(Accion.AJUSTE_PENDIENTE, version, diferencias);
        }
        int version = actual.versionVigente() + 1;
        repositorio.insertarVersion(actual.id(), version, huella, aJson(registro), solicitudId, ahora);
        repositorio.actualizar(actual.id(), estadoNuevo, version, ahora);
        return new ResultadoGuardado(Accion.NUEVA_VERSION, version, diferencias);
    }

    @Override
    @Transactional
    public Collection<String> eliminarNoEnviadosFuera(int anio, int mes, Collection<String> vigentes) {
        Set<String> conservar = new HashSet<>(vigentes);
        List<String> eliminados = new ArrayList<>();
        for (Fila fila : repositorio.delPeriodo(anio, mes)) {
            if (!conservar.contains(fila.empleado()) && repositorio.eliminarSiNoEnviado(fila.id())) {
                eliminados.add(fila.empleado());
            }
        }
        if (!eliminados.isEmpty()) {
            log.info("Registros eliminados de {}-{} porque ya no aplican: {}", anio, mes, eliminados);
        }
        return eliminados;
    }

    @Override
    public Optional<RegistroVigente> vigente(int anio, int mes, String empleado) {
        return repositorio.buscarParaActualizar(anio, mes, empleado).map(f -> new RegistroVigente(f.id(), f.estado(),
                f.versionVigente(), f.versionEnviada(), new RegistroNomina(anio, mes, empleado, json.readValue(f.contenido(), TIPO_SECCIONES))));
    }

    @Override
    public List<String> pendientesDeAjuste(int anio, int mes) {
        return repositorio.pendientesDeAjuste(anio, mes);
    }

    @Override
    @Transactional
    public boolean marcarAjusteEnviado(long registroId, int version) {
        return repositorio.marcarAjusteEnviado(registroId, version, LocalDateTime.now(reloj));
    }

    @Override
    @Transactional
    public boolean marcarAceptado(long registroId) {
        return repositorio.marcarAceptado(registroId, LocalDateTime.now(reloj));
    }

    @Override
    @Transactional
    public boolean marcarRechazado(long registroId) {
        return repositorio.marcarRechazado(registroId, LocalDateTime.now(reloj));
    }

    @Override
    public List<String> publicadosFuera(int anio, int mes, Collection<String> vigentes) {
        Set<String> conservar = new HashSet<>(vigentes);
        return repositorio.delPeriodo(anio, mes).stream()
                .filter(f -> f.estado().admiteAjuste() && !conservar.contains(f.empleado()))
                .map(Fila::empleado).sorted().toList();
    }

    @Override
    public Optional<RegistroNomina> enviado(int anio, int mes, String empleado) {
        return repositorio.contenidoEnviado(anio, mes, empleado)
                .map(c -> new RegistroNomina(anio, mes, empleado, json.readValue(c, TIPO_SECCIONES)));
    }

    @Override
    @Transactional
    public boolean marcarEliminacionEnviada(long registroId) {
        return repositorio.cambiarEstado(registroId, "ACEPTADO", "ELIMINACION_ENVIADA", LocalDateTime.now(reloj));
    }

    @Override
    @Transactional
    public boolean marcarEliminacion(long registroId, boolean aceptada) {
        return repositorio.cambiarEstado(registroId, "ELIMINACION_ENVIADA", aceptada ? "ELIMINADO" : "ACEPTADO",
                LocalDateTime.now(reloj));
    }

    @Override
    public List<Enviado> eliminacionesDelPeriodo(int anio, int mes) {
        return repositorio.eliminacionesDelPeriodo(anio, mes);
    }

    @Override
    public List<Enviado> enviadosDelPeriodo(int anio, int mes) {
        return repositorio.enviadosDelPeriodo(anio, mes);
    }

    @Override
    public List<String> listosDelPeriodo(int anio, int mes) {
        return repositorio.listosDelPeriodo(anio, mes);
    }

    @Override
    @Transactional
    public boolean marcarEnviado(long registroId, int version) {
        return repositorio.marcarEnviado(registroId, version, LocalDateTime.now(reloj));
    }

    private String aJson(RegistroNomina registro) {
        return json.writeValueAsString(registro.secciones());
    }

    private RegistroNomina deJson(Fila fila, RegistroNomina referencia) {
        return new RegistroNomina(referencia.anio(), referencia.mes(), referencia.empleado(),
                json.readValue(fila.contenido(), TIPO_SECCIONES));
    }
}
