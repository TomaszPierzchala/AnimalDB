CREATE OR REPLACE FUNCTION validate_mating_parents_strain()
RETURNS TRIGGER AS $$
DECLARE
    female_strain_id BIGINT;
    male_strain_id   BIGINT;
BEGIN
    SELECT stl.strain_id
    INTO female_strain_id
    FROM mouse m
    JOIN strain_transgenic_line stl
       ON stl.id = m.strain_transgenic_line_id
    WHERE m.id = NEW.female_id;

    SELECT stl.strain_id
    INTO male_strain_id
    FROM mouse m
    JOIN strain_transgenic_line stl
       ON stl.id = m.strain_transgenic_line_id
    WHERE m.id = NEW.male_id;

    IF female_strain_id IS DISTINCT FROM male_strain_id THEN
        RAISE EXCEPTION
            'Mating parents must belong to the same strain (female strain_id=%, male strain_id=%)',
            female_strain_id, male_strain_id
            USING ERRCODE = '23514';
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;


CREATE TRIGGER trg_validate_mating_parents_strain
    BEFORE INSERT OR UPDATE OF female_id, male_id
    ON mating
     FOR EACH ROW
     EXECUTE FUNCTION validate_mating_parents_strain();
