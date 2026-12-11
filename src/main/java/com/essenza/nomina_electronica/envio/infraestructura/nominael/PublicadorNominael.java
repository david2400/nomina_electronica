package com.essenza.nomina_electronica.envio.infraestructura.nominael;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.essenza.nomina_electronica.envio.PublicacionNominael;
import com.essenza.nomina_electronica.envio.infraestructura.nominael.EsquemaNominael.Padre;
import com.essenza.nomina_electronica.envio.infraestructura.nominael.EsquemaNominael.Seccion;
import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * Escribe un registro en NOMINAEL como lo hacía el procedimiento: primero nel_devengados y
 * nel_deducciones para obtener sus llaves, y las tablas hijas con esas llaves. Todo en una
 * transacción propia de NOMINAEL. Los valores van como texto y SQL Server los convierte al tipo
 * de cada columna, igual que con los INSERT del procedimiento.
 */
@Component
class PublicadorNominael implements PublicacionNominael {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final String ORIGINAL = "";
    static final String REEMPLAZO = "1";
    static final String ELIMINACION = "2";
    /** Tabla → columnas que puede traer el registro (las del esquema y, en las principales, el código). */
    private static final Map<String, Set<String>> COLUMNAS = new LinkedHashMap<>();

    static {
        for (Seccion s : EsquemaNominael.SECCIONES) {
            Set<String> columnas = new HashSet<>(s.columnas());
            if (s.padre() == Padre.NINGUNO) {
                columnas.add("cod_numero_nomina");
            }
            COLUMNAS.put(s.tabla(), columnas);
        }
    }

    private final JdbcClient nominael;
    private final TransactionTemplate transaccion;
    private final LectorNominael lector;
    private final Clock reloj;

    PublicadorNominael(@Qualifier(NominaelDataSourceConfig.NOMINAEL) JdbcClient nominael,
            @Qualifier(NominaelDataSourceConfig.NOMINAEL) DataSource datos, LectorNominael lector, Clock reloj) {
        this.nominael = nominael;
        this.transaccion = new TransactionTemplate(new DataSourceTransactionManager(datos));
        this.lector = lector;
        this.reloj = reloj;
    }

    @Override
    public Publicacion publicar(RegistroNomina registro) {
        validarColumnas(registro);
        String codigo = codigo(registro);
        return transaccion.execute(estado -> {
            Optional<Publicacion> existente = existente(registro, codigo);
            if (existente.isPresent()) {
                return existente.get();
            }
            insertar(registro, ORIGINAL);
            return new Publicacion(Resultado.PUBLICADO, Map.of());
        });
    }

    @Override
    public Publicacion publicarAjuste(RegistroNomina registro) {
        validarColumnas(registro);
        String original = codigo(registro);
        String ajuste = original + REEMPLAZO;
        RegistroNomina nota = conCodigo(registro, ajuste);
        return transaccion.execute(estado -> {
            Optional<Publicacion> existente = existente(nota, ajuste);
            if (existente.isPresent()) {
                return existente.get();
            }
            return insertarAjuste(nota, original, ajuste);
        });
    }

    @Override
    public Publicacion publicarEliminacion(RegistroNomina enviado) {
        validarColumnas(enviado);
        String eliminacion = codigo(enviado) + ELIMINACION;
        RegistroNomina nota = conCodigo(enviado, eliminacion);
        return transaccion.execute(estado -> {
            Optional<Publicacion> existente = existente(nota, eliminacion);
            if (existente.isPresent()) {
                return existente.get();
            }
            insertar(nota, ELIMINACION);
            return new Publicacion(Resultado.PUBLICADO, Map.of());
        });
    }

    @Override
    public Publicacion reemplazarRechazado(RegistroNomina registro) {
        validarColumnas(registro);
        String original = codigo(registro);
        String ajuste = original + REEMPLAZO;
        return transaccion.execute(estado -> {
            boolean esAjuste = nominael.sql("""
                    SELECT COUNT(*) FROM dbo.nel_nominaamodificar WITH (UPDLOCK, HOLDLOCK)
                    WHERE cod_nominaamodificar = :original AND cod_numero_nomina = :ajuste
                    """).param("original", original).param("ajuste", ajuste).query(Integer.class).single() > 0;
            String codigo = esAjuste ? ajuste : original;
            List<Integer> respuestas = nominael.sql("""
                    SELECT codigoRespuesta FROM dbo.nel_respuestaenvio WITH (UPDLOCK, HOLDLOCK)
                    WHERE cod_numero_nomina = :codigo
                    """).param("codigo", codigo).query((rs, n) -> (Integer) rs.getObject(1, Integer.class)).list();
            if (respuestas.isEmpty() || respuestas.contains(200)) {
                return new Publicacion(Resultado.NO_ESTA_RECHAZADO, Map.of());
            }
            borrar(codigo);
            if (!esAjuste) {
                insertar(registro, ORIGINAL);
                return new Publicacion(Resultado.PUBLICADO, Map.of());
            }
            nominael.sql("DELETE FROM dbo.nel_nominaamodificar WHERE cod_nominaamodificar = :original AND cod_numero_nomina = :ajuste")
                    .param("original", original).param("ajuste", ajuste).update();
            Publicacion p = insertarAjuste(conCodigo(registro, ajuste), original, ajuste);
            if (p.resultado() != Resultado.PUBLICADO) {
                estado.setRollbackOnly();
            }
            return p;
        });
    }

    /** Nota de reemplazo con nel_nominaamodificar; necesita el CUNE del original (respuesta 200). */
    private Publicacion insertarAjuste(RegistroNomina nota, String original, String ajuste) {
        Optional<String> cune = nominael.sql("""
                SELECT TOP (1) cune FROM dbo.nel_respuestaenvio
                WHERE cod_numero_nomina = :codigo AND codigoRespuesta = 200
                """).param("codigo", original).query(String.class).optional();
        if (cune.isEmpty()) {
            return new Publicacion(Resultado.SIN_RESPUESTA_ACEPTADA, Map.of());
        }
        insertar(nota, REEMPLAZO);
        insertarPredecesor(original, ajuste, cune.get());
        return new Publicacion(Resultado.PUBLICADO, Map.of());
    }

    /** nel_nominaamodificar: la nota {@code nota} modifica el documento {@code predecesor}, con su número y CUNE. */
    private void insertarPredecesor(String predecesor, String nota, String cune) {
        String numero = nominael.sql("""
                SELECT CAST(prefijo AS VARCHAR) + CAST(consecutivo AS VARCHAR) FROM dbo.nel_numerosecuenciaxml
                WHERE cod_numero_nomina = :codigo
                """).param("codigo", predecesor).query(String.class).optional().orElse(null);
        Map<String, Object> modificar = new LinkedHashMap<>();
        modificar.put("cod_nominaamodificar", predecesor);
        modificar.put("cod_numero_nomina", nota);
        modificar.put("numeropred", numero);
        modificar.put("cunepred", cune);
        modificar.put("fechagenpred", FECHA.format(LocalDateTime.now(reloj)));
        insertar("nel_nominaamodificar", modificar, null);
    }

    /** Borra un documento de todas las tablas nel_* (hijas primero) y su respuesta. */
    private void borrar(String codigo) {
        List<Seccion> secciones = new ArrayList<>(EsquemaNominael.SECCIONES);
        java.util.Collections.reverse(secciones);
        for (Seccion s : secciones) {
            String filtro = switch (s.padre()) {
                case NINGUNO -> "cod_numero_nomina = :codigo";
                case DEVENGADO -> "cod_devengado IN (SELECT cod_devengado FROM dbo.nel_devengados WHERE cod_numero_nomina = :codigo)";
                case DEDUCCION -> "cod_deduccion IN (SELECT cod_deduccion FROM dbo.nel_deducciones WHERE cod_numero_nomina = :codigo)";
            };
            nominael.sql("DELETE FROM dbo.[" + s.tabla() + "] WHERE " + filtro).param("codigo", codigo).update();
        }
        nominael.sql("DELETE FROM dbo.nel_respuestaenvio WHERE cod_numero_nomina = :codigo").param("codigo", codigo).update();
    }

    /** Si ya hay un documento con ese código, lo compara; vacío si no existe. Bloquea el código hasta el commit. */
    private Optional<Publicacion> existente(RegistroNomina registro, String codigo) {
        boolean existe = nominael.sql("""
                SELECT COUNT(*) FROM dbo.nel_informaciongeneral WITH (UPDLOCK, HOLDLOCK)
                WHERE cod_numero_nomina = :codigo
                """).param("codigo", codigo).query(Integer.class).single() > 0;
        if (!existe) {
            return Optional.empty();
        }
        Map<String, String> diferencias = lector.leer(registro.anio(), registro.mes(), registro.empleado(), codigo)
                .map(registro::diferenciasCon).orElse(Map.of("nel_informaciongeneral", "ya existe el código"));
        return Optional.of(new Publicacion(
                diferencias.isEmpty() ? Resultado.YA_ESTABA_IGUAL : Resultado.YA_ESTABA_DIFERENTE, diferencias));
    }

    private void validarColumnas(RegistroNomina registro) {
        registro.secciones().forEach((tabla, filas) -> {
            Set<String> permitidas = COLUMNAS.get(tabla);
            if (permitidas == null) {
                throw new IllegalArgumentException("El registro trae la tabla " + tabla + ", que no se sabe publicar.");
            }
            filas.forEach(f -> f.keySet().stream().filter(c -> !permitidas.contains(c)).findFirst().ifPresent(c -> {
                throw new IllegalArgumentException("La tabla " + tabla + " no tiene la columna " + c + ".");
            }));
        });
    }

    /** El mismo registro con otro código de nómina en todas las tablas principales. */
    private static RegistroNomina conCodigo(RegistroNomina registro, String codigo) {
        Map<String, List<Map<String, String>>> secciones = new LinkedHashMap<>();
        registro.secciones().forEach((tabla, filas) -> secciones.put(tabla, filas.stream().map(f -> {
            if (!f.containsKey("cod_numero_nomina")) {
                return f;
            }
            Map<String, String> copia = new LinkedHashMap<>(f);
            copia.put("cod_numero_nomina", codigo);
            return (Map<String, String>) copia;
        }).toList()));
        return new RegistroNomina(registro.anio(), registro.mes(), registro.empleado(), secciones);
    }

    /** @param tipoNota "" para el documento original, "1" para la nota de reemplazo */
    private void insertar(RegistroNomina registro, String tipoNota) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        int orden = tipoNota.isEmpty() ? 0 : Integer.parseInt(tipoNota);
        Integer tipoDocumento = nominael.sql("SELECT tipo_documento FROM dbo.tipo_nota_documento WHERE orden = :orden")
                .param("orden", orden).query(Integer.class).optional()
                .orElseThrow(() -> new IllegalStateException("No existe el tipo de documento con orden " + orden + " en NOMINAEL."));
        Long devengado = null;
        Long deduccion = null;
        for (Seccion s : EsquemaNominael.SECCIONES) {
            for (Map<String, String> fila : registro.seccion(s.tabla())) {
                Map<String, Object> valores = new LinkedHashMap<>(fila);
                switch (s.tabla()) {
                    case "nel_informaciongeneral" -> {
                        valores.put("fechagen", FECHA.format(ahora));
                        valores.put("horagen", HORA.format(ahora));
                    }
                    case "nel_periodo" -> valores.put("fechagen", FECHA.format(ahora));
                    case "nel_cabezadocumento" -> {
                        valores.put("tipodocumento", tipoDocumento);
                        valores.put("tiponotadocumento", orden == 0 ? null : orden);
                    }
                    default -> {
                    }
                }
                if (s.padre() == Padre.DEVENGADO) {
                    valores.put("cod_devengado", requerir(devengado, s, "nel_devengados"));
                } else if (s.padre() == Padre.DEDUCCION) {
                    valores.put("cod_deduccion", requerir(deduccion, s, "nel_deducciones"));
                }
                switch (s.tabla()) {
                    case "nel_devengados" -> devengado = insertar(s.tabla(), valores, "cod_devengado");
                    case "nel_deducciones" -> deduccion = insertar(s.tabla(), valores, "cod_deduccion");
                    default -> insertar(s.tabla(), valores, null);
                }
            }
        }
    }

    private Long insertar(String tabla, Map<String, Object> valores, String llave) {
        List<String> columnas = new ArrayList<>(valores.keySet());
        StringBuilder sql = new StringBuilder("INSERT INTO dbo.[").append(tabla).append("] (");
        sql.append(String.join(", ", columnas.stream().map(c -> "[" + c + "]").toList())).append(')');
        if (llave != null) {
            sql.append(" OUTPUT INSERTED.[").append(llave).append(']');
        }
        sql.append(" VALUES (");
        List<String> marcas = new ArrayList<>();
        for (int i = 0; i < columnas.size(); i++) {
            marcas.add(":p" + i);
        }
        sql.append(String.join(", ", marcas)).append(')');
        JdbcClient.StatementSpec consulta = nominael.sql(sql.toString());
        for (int i = 0; i < columnas.size(); i++) {
            consulta = consulta.param("p" + i, valores.get(columnas.get(i)));
        }
        if (llave == null) {
            consulta.update();
            return null;
        }
        return consulta.query(Long.class).single();
    }

    private static Long requerir(Long llave, Seccion s, String padre) {
        if (llave == null) {
            throw new IllegalStateException("La tabla " + s.tabla() + " necesita " + padre + " y el registro no la trae.");
        }
        return llave;
    }

    private static String codigo(RegistroNomina registro) {
        List<Map<String, String>> info = registro.seccion("nel_informaciongeneral");
        if (info.size() != 1 || info.get(0).get("cod_numero_nomina") == null) {
            throw new IllegalArgumentException("El registro no tiene un único código de nómina.");
        }
        return info.get(0).get("cod_numero_nomina");
    }
}
