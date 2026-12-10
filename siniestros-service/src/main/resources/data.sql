INSERT INTO poliza (numero, tipo, tomador_nombre, tomador_tipo_documento, tomador_numero_documento, vigencia_desde, vigencia_hasta) VALUES
    ('AU-100231', 'individual', 'Laura Restrepo Gil', 'CC', '43512880', DATE '2026-02-01', DATE '2027-01-31'),
    ('AU-100874', 'individual', 'Andrés Mejía Toro', 'CC', '71204339', DATE '2025-11-15', DATE '2026-11-14'),
    ('AU-101502', 'individual', 'Paula Zuluaga Ríos', 'CC', '1037611204', DATE '2026-08-20', DATE '2027-08-19'),
    ('FL-200455', 'flota', 'Transportes Andinos de Carga S.A.S.', 'NIT', '900481226', DATE '2026-01-01', DATE '2026-12-31'),
    ('FL-200719', 'flota', 'Logística Urabá S.A.S.', 'NIT', '901115902', DATE '2026-04-01', DATE '2027-03-31');

INSERT INTO vehiculo (placa, poliza_numero, marca_linea, modelo, valor_comercial) VALUES
    ('KLM482', 'AU-100231', 'Mazda CX-30 Grand Touring', 2023, 118500000),
    ('HTR915', 'AU-100874', 'Chevrolet Onix LT', 2021, 58900000),
    ('JWP307', 'AU-101502', 'Renault Duster Intens', 2020, 62300000),
    ('TSZ640', 'FL-200455', 'Kenworth T800', 2019, 412000000),
    ('TSZ655', 'FL-200455', 'Hino Dutro 916', 2022, 186700000),
    ('WFN118', 'FL-200719', 'Foton Aumark BJ1069', 2018, 74200000),
    ('WFN233', 'FL-200719', 'Chevrolet NHR Reward', 2020, 96400000);

INSERT INTO siniestro (id, placa, poliza_numero, fecha_ocurrencia, fecha_aviso, cobertura_reportada, valor_estimado_reparacion, descripcion, estado, cobertura_aplicada, deducible, valor_a_pagar) VALUES
    ('S-26-0001', 'KLM482', 'AU-100231', DATE '2026-03-14', DATE '2026-03-15', 'PPD', 9800000, NULL, 'liquidado', 'PPD', 1750905, 8049095),
    ('S-26-0002', 'HTR915', 'AU-100874', DATE '2026-11-12', DATE '2026-11-17', 'PPD', 4150000, NULL, 'avisado', NULL, NULL, NULL),
    ('S-26-0003', 'JWP307', 'AU-101502', DATE '2026-08-18', DATE '2026-08-21', 'PPD', 3200000, NULL, 'avisado', NULL, NULL, NULL),
    ('S-26-0004', 'TSZ640', 'FL-200455', DATE '2026-10-29', DATE '2026-10-29', 'PPD', 61000000, NULL, 'avisado', NULL, NULL, NULL),
    ('S-26-0005', 'TSZ655', 'FL-200455', DATE '2026-10-30', DATE '2026-10-31', 'PPD', 145600000, NULL, 'avisado', NULL, NULL, NULL),
    ('S-26-0006', 'WFN118', 'FL-200719', DATE '2026-09-02', DATE '2026-09-04', 'PTD', 40100000, NULL, 'avisado', NULL, NULL, NULL),
    ('S-26-0007', 'WFN233', 'FL-200719', DATE '2026-07-21', DATE '2026-07-22', 'PPD', 12600000, NULL, 'liquidado', 'PPD', 1750905, 10849095),
    ('S-26-0008', 'KLM482', 'AU-100231', DATE '2026-11-16', DATE '2026-11-16', 'PPD', 1300000, NULL, 'avisado', NULL, NULL, NULL);
