package com.essenza.nomina_electronica.parametrizacion;

/** Valores fijos del documento que pueden cambiar con el tiempo. Cada uno tiene una vigencia por periodo. */
public enum Parametro {
    PREFIJO("Prefijo de numeración (nel_numerosecuenciaxml)"),
    MONEDA("Moneda (nel_informaciongeneral.tipomoneda)"),
    PAIS("País de generación y de trabajo"),
    DEPARTAMENTO("Departamento de generación"),
    MUNICIPIO("Municipio de generación"),
    IDIOMA("Idioma del documento"),
    PORCENTAJE_SALUD("Porcentaje de salud del empleado (nel_salud)"),
    PORCENTAJE_PENSION("Porcentaje de pensión del empleado (nel_fondopension)"),
    FORMA_PAGO("Forma de pago (nel_pago.forma)"),
    METODO_PAGO("Método de pago de los empleados con cuenta (nel_pago.metodo)"),
    METODO_PAGO_TIPO_EMPLEADO_3("Método de pago de los empleados con TipoEmpleado = 3"),
    TIPO_CUENTA("Tipo de cuenta de los empleados con cuenta"),
    BANCO("Banco de los empleados con cuenta");

    private final String descripcion;

    Parametro(String descripcion) {
        this.descripcion = descripcion;
    }

    public String descripcion() {
        return descripcion;
    }
}
