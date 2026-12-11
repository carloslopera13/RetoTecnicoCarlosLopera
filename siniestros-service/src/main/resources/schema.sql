CREATE TABLE poliza (
    numero                   VARCHAR(20)  PRIMARY KEY,
    tipo                     VARCHAR(12)  NOT NULL,
    tomador_nombre           VARCHAR(200) NOT NULL,
    tomador_tipo_documento   VARCHAR(5)   NOT NULL,
    tomador_numero_documento VARCHAR(20)  NOT NULL,
    vigencia_desde           DATE         NOT NULL,
    vigencia_hasta           DATE         NOT NULL
);

CREATE TABLE vehiculo (
    placa           VARCHAR(6)   PRIMARY KEY,
    poliza_numero   VARCHAR(20)  NOT NULL,
    marca_linea     VARCHAR(100) NOT NULL,
    modelo          INT          NOT NULL,
    valor_comercial BIGINT       NOT NULL,
    CONSTRAINT fk_vehiculo_poliza FOREIGN KEY (poliza_numero) REFERENCES poliza (numero)
);

CREATE INDEX ix_vehiculo_poliza ON vehiculo (poliza_numero);

CREATE TABLE siniestro (
    id                        VARCHAR(20)   PRIMARY KEY,
    placa                     VARCHAR(6)    NOT NULL,
    poliza_numero             VARCHAR(20)   NOT NULL,
    fecha_ocurrencia          DATE          NOT NULL,
    fecha_aviso               DATE          NOT NULL,
    cobertura_reportada       VARCHAR(3)    NOT NULL,
    valor_estimado_reparacion BIGINT        NOT NULL,
    descripcion               VARCHAR(1000) NULL,
    estado                    VARCHAR(10)   NOT NULL,
    cobertura_aplicada        VARCHAR(3)    NULL,
    deducible                 BIGINT        NULL,
    valor_a_pagar             BIGINT        NULL,
    CONSTRAINT fk_siniestro_vehiculo FOREIGN KEY (placa) REFERENCES vehiculo (placa),
    CONSTRAINT fk_siniestro_poliza FOREIGN KEY (poliza_numero) REFERENCES poliza (numero)
);

CREATE INDEX ix_siniestro_poliza_fecha ON siniestro (poliza_numero, fecha_ocurrencia, id);

CREATE SEQUENCE seq_siniestro START WITH 9;

CREATE TABLE orden_pago (
    id                             BIGINT AUTO_INCREMENT PRIMARY KEY,
    siniestro_id                   VARCHAR(20)  NOT NULL,
    referencia_externa             VARCHAR(20)  NOT NULL,
    valor                          BIGINT       NOT NULL,
    beneficiario_tipo_documento    VARCHAR(5)   NOT NULL,
    beneficiario_documento_cifrado VARCHAR(255) NOT NULL,
    beneficiario_nombre            VARCHAR(200) NOT NULL,
    cuenta_banco                   VARCHAR(100) NOT NULL,
    cuenta_tipo                    VARCHAR(10)  NOT NULL,
    cuenta_numero_cifrado          VARCHAR(255) NOT NULL,
    estado                         VARCHAR(12)  NOT NULL,
    orden_id_tesoreria             VARCHAR(40)  NULL,
    intentos                       INT          NOT NULL DEFAULT 0,
    proximo_intento                TIMESTAMP    NOT NULL,
    ultimo_error                   VARCHAR(200) NULL,
    version                        BIGINT       NOT NULL DEFAULT 0,
    creado_en                      TIMESTAMP    NOT NULL,
    actualizado_en                 TIMESTAMP    NOT NULL,
    CONSTRAINT uq_orden_pago_siniestro UNIQUE (siniestro_id),
    CONSTRAINT fk_orden_pago_siniestro FOREIGN KEY (siniestro_id) REFERENCES siniestro (id)
);

CREATE INDEX ix_orden_pago_pendiente ON orden_pago (estado, proximo_intento);

CREATE TABLE solicitud_idempotente (
    request_id   VARCHAR(64) PRIMARY KEY,
    operacion    VARCHAR(12) NOT NULL,
    siniestro_id VARCHAR(20) NOT NULL,
    creado_en    TIMESTAMP   NOT NULL
);
