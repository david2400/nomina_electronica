package com.essenza.nomina_electronica.parametrizacion.aplicacion;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.essenza.nomina_electronica.parametrizacion.Destino;
import com.essenza.nomina_electronica.parametrizacion.Parametrizacion;
import com.essenza.nomina_electronica.parametrizacion.ParametrizacionPeriodo;
import com.essenza.nomina_electronica.parametrizacion.Parametro;
import com.essenza.nomina_electronica.parametrizacion.ReglaConcepto;
import com.essenza.nomina_electronica.parametrizacion.dominio.CambioConcepto;
import com.essenza.nomina_electronica.parametrizacion.dominio.CambioInvalidoException;
import com.essenza.nomina_electronica.parametrizacion.dominio.CambioParametro;
import com.essenza.nomina_electronica.parametrizacion.dominio.Periodo;
import com.essenza.nomina_electronica.parametrizacion.infraestructura.ParametrizacionRepositorio;
import com.essenza.nomina_electronica.parametrizacion.infraestructura.ParametrizacionRepositorio.Fila;
import com.essenza.nomina_electronica.solicitud.SolicitudesEnCurso;

/**
 * Lee y cambia la parametrización. Un cambio nunca edita una regla: cierra la vigente el mes anterior y agrega
 * la nueva, con autor y motivo. Solo se cambia hacia adelante de la última regla del concepto, y no mientras
 * corre una solicitud, para que una generación no mezcle reglas.
 */
@Service
public class ServicioParametrizacion implements Parametrizacion {

    private static final Logger log = LoggerFactory.getLogger(ServicioParametrizacion.class);

    private final ParametrizacionRepositorio repositorio;
    private final SolicitudesEnCurso solicitudes;
    private final Clock reloj;

    ServicioParametrizacion(ParametrizacionRepositorio repositorio, SolicitudesEnCurso solicitudes, Clock reloj) {
        this.repositorio = repositorio;
        this.solicitudes = solicitudes;
        this.reloj = reloj;
    }

    @Override
    public ParametrizacionPeriodo vigente(int anio, int mes) {
        int periodo = Periodo.de(anio, mes);
        Set<Integer> vistos = new HashSet<>();
        List<ReglaConcepto> reglas = repositorio.conceptosVigentes(periodo).stream().map(f -> {
            int concepto = Integer.parseInt(f.llave());
            if (!vistos.add(concepto)) {
                throw new IllegalStateException("El concepto " + concepto + " tiene dos reglas vigentes en "
                        + Periodo.texto(periodo) + "; revise parametrizacion_concepto.");
            }
            return new ReglaConcepto(concepto, Destino.valueOf(f.destino()), f.subtipo(), f.porcentaje());
        }).toList();
        Map<Parametro, String> parametros = new EnumMap<>(Parametro.class);
        for (Fila f : repositorio.parametrosVigentes(periodo)) {
            Parametro p;
            try {
                p = Parametro.valueOf(f.llave());
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (parametros.put(p, f.valor()) != null) {
                throw new IllegalStateException("El parámetro " + p + " tiene dos valores vigentes en "
                        + Periodo.texto(periodo) + "; revise parametrizacion_parametro.");
            }
        }
        return new ParametrizacionPeriodo(anio, mes, reglas, parametros);
    }

    public List<Fila> historialConcepto(int concepto) {
        return repositorio.historialConcepto(concepto);
    }

    public List<Fila> historialParametro(Parametro parametro) {
        return repositorio.historialParametro(parametro.name());
    }

    @Transactional
    public void cambiar(CambioConcepto c) {
        noHaySolicitudActiva();
        List<Fila> abiertas = repositorio.conceptoDesdeParaActualizar(c.concepto(), c.desde());
        Optional<Fila> actual = vigenteAlCambiar(abiertas, c.desde(), "concepto " + c.concepto());
        if (actual.isEmpty() && c.destino() == null) {
            throw new CambioInvalidoException("El concepto " + c.concepto() + " no tiene regla vigente en "
                    + Periodo.texto(c.desde()) + ": ya cae en otros.");
        }
        if (actual.isPresent() && c.destino() != null && igual(actual.get(), c)) {
            throw new CambioInvalidoException("La regla vigente del concepto " + c.concepto() + " ya es esa.");
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        actual.ifPresent(f -> {
            if (f.desde() == c.desde()) {
                repositorio.anularConcepto(f.id(), c.autor(), ahora);
            } else {
                repositorio.cerrarConcepto(f.id(), Periodo.anterior(c.desde()), c.autor(), ahora);
            }
        });
        if (c.destino() != null) {
            repositorio.insertarConcepto(c.concepto(), c.destino().name(), c.subtipo(), c.porcentaje(), c.desde(),
                    c.motivo(), c.autor(), ahora);
        }
        log.info("Parametrización: concepto {} desde {} → {} {} {} (por {}: {})", c.concepto(), Periodo.texto(c.desde()),
                c.destino() == null ? "otros" : c.destino(), Objects.toString(c.subtipo(), ""),
                Objects.toString(c.porcentaje(), ""), c.autor(), c.motivo());
    }

    @Transactional
    public void cambiar(CambioParametro c) {
        noHaySolicitudActiva();
        List<Fila> abiertas = repositorio.parametroDesdeParaActualizar(c.parametro().name(), c.desde());
        Optional<Fila> actual = vigenteAlCambiar(abiertas, c.desde(), "parámetro " + c.parametro());
        if (actual.isPresent() && actual.get().valor().equals(c.valor())) {
            throw new CambioInvalidoException("El parámetro " + c.parametro() + " ya tiene ese valor.");
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        actual.ifPresent(f -> {
            if (f.desde() == c.desde()) {
                repositorio.anularParametro(f.id(), c.autor(), ahora);
            } else {
                repositorio.cerrarParametro(f.id(), Periodo.anterior(c.desde()), c.autor(), ahora);
            }
        });
        repositorio.insertarParametro(c.parametro().name(), c.valor(), c.desde(), c.motivo(), c.autor(), ahora);
        log.info("Parametrización: {} desde {} = {} (por {}: {})", c.parametro(), Periodo.texto(c.desde()), c.valor(),
                c.autor(), c.motivo());
    }

    /**
     * La regla vigente en {@code desde}: la que empieza justo ahí (se anula, es una corrección) o la anterior
     * (se cierra). Falla si ya hay una regla que empieza después: los cambios no se meten en medio.
     */
    private static Optional<Fila> vigenteAlCambiar(List<Fila> abiertas, int desde, String que) {
        for (Fila f : abiertas) {
            if (f.desde() > desde) {
                throw new CambioInvalidoException("El " + que + " ya tiene una regla desde " + Periodo.texto(f.desde())
                        + ". Cambie desde ese periodo o uno posterior.");
            }
        }
        return abiertas.stream().filter(f -> f.desde() == desde).findFirst()
                .or(() -> abiertas.stream().filter(f -> f.desde() < desde).findFirst());
    }

    private static boolean igual(Fila f, CambioConcepto c) {
        return f.destino().equals(c.destino().name()) && Objects.equals(f.subtipo(), c.subtipo())
                && mismoNumero(f.porcentaje(), c.porcentaje());
    }

    private static boolean mismoNumero(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private void noHaySolicitudActiva() {
        if (solicitudes.hayActiva()) {
            throw new CambioInvalidoException("Hay una solicitud en proceso; cambie la parametrización cuando termine.");
        }
    }
}
