
-- Initial data for AnimalDB

-- Genes

INSERT INTO public.gene (id, symbol, description)
VALUES (1, 'GFP', 'Green Fluorescent Protein');

INSERT INTO public.gene (id, symbol, description)
VALUES (2, 'MELL1', 'Metabolically efficient and long-lived One');

INSERT INTO public.gene (id, symbol, description)
VALUES (3, 'MELL7', 'Metabolically efficient and long-lived Seven');


-- Strains

INSERT INTO public.strain (id, code, name)
VALUES (1, 'STR', 'Strain Name');

INSERT INTO public.strain (id, code, name)
VALUES (2, 'LONG LIVE', '100');


-- Transgenic lines

INSERT INTO public.strain_transgenic_line (id, strain_id, name)
VALUES (1, 1, 'PRG1');

INSERT INTO public.strain_transgenic_line (id, strain_id, name)
VALUES (2, 2, 'PRG2');

INSERT INTO public.strain_transgenic_line (id, strain_id, name)
VALUES (3, 1, null);


-- Mice

INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (1, 1, 'M', 1, 1, NULL, NULL, NULL, NULL, NULL, '', '', '', '', '');
INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (2, 2, 'F', 1, 1, NULL, NULL, NULL, NULL, NULL, '', '', '', '', '');
INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (3, 3, 'M', 1, 1, NULL, NULL, NULL, NULL, NULL, '', '', '', '', '');

INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (4, 4, 'M', 2, 2, NULL, 2, 3, NULL, NULL, '', '', '', '', '');
INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (5, 5, 'F', 2, 2, NULL, 2, 4, NULL, NULL, '', '', '', '', '');

INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (6, 6, 'M', 1, 3, NULL, 2, 3, NULL, NULL, '', '', '', '', '');
INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (7, 7, 'F', 1, 3, NULL, 2, 4, NULL, NULL, '', '', '', '', '');

INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (8, 8, 'M', 1, 2, NULL, 5, 4, NULL, NULL, '', '', '', '', '');
INSERT INTO public.mouse (id, animal_number, sex, strain_id, strain_transgenic_line_id, lab_procedure_id, mother_id, father_id, birth_date, death_date, room, rack, cage, origin, note)
VALUES (9, 9, 'F', 1, 2, NULL, 5, 4, NULL, NULL, '', '', '', '', '');

-- Mating


-- Transgenic line genes

INSERT INTO public.transgenic_line_gene (transgenic_line_id, gene_id)
VALUES (1, 1);

INSERT INTO public.transgenic_line_gene (transgenic_line_id, gene_id)
VALUES (2, 2);

INSERT INTO public.transgenic_line_gene (transgenic_line_id, gene_id)
VALUES (2, 3);


-- Synchronize sequences after inserting explicit IDs

SELECT pg_catalog.setval('public.gene_id_seq', 3, true);

SELECT pg_catalog.setval('public.strain_id_seq', 2, true);

SELECT pg_catalog.setval('public.strain_transgenic_line_id_seq', 2, true);

SELECT pg_catalog.setval('public.mouse_id_seq', 5, true);


SELECT pg_catalog.setval('public.lab_procedure_id_seq', 1, false);
SELECT pg_catalog.setval('public.mating_id_seq', 1, false);
SELECT pg_catalog.setval('public.person_id_seq', 1, false);
