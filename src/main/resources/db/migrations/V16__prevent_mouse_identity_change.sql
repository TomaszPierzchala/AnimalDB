CREATE OR REPLACE FUNCTION prevent_mouse_identity_change()
RETURNS TRIGGER AS $$
BEGIN
    IF OLD.sex IS DISTINCT FROM NEW.sex
        OR
       OLD.strain_transgenic_line_id IS DISTINCT FROM NEW.strain_transgenic_line_id
    THEN
        IF EXISTS (
            SELECT 1
            FROM mating
            WHERE female_id = OLD.id
        ) OR EXISTS (
            SELECT 1
            FROM mating
            WHERE male_id = OLD.id
        ) THEN
            RAISE EXCEPTION
                'Mouse id=%: changing sex or strain_transgenic_line_id is forbidden because the mouse has participated in mating',
                OLD.id
                USING ERRCODE = '23514',
                      CONSTRAINT = 'chk_mouse_identity_after_mating';
        END IF;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;



CREATE TRIGGER trg_prevent_mouse_identity_change
BEFORE UPDATE OF sex, strain_transgenic_line_id
ON mouse
FOR EACH ROW
EXECUTE FUNCTION prevent_mouse_identity_change();


CREATE INDEX idx_mating_female_id ON mating(female_id);
CREATE INDEX idx_mating_male_id ON mating(male_id);



CREATE OR REPLACE FUNCTION validate_mouse_parent_strain()
RETURNS TRIGGER AS $$
DECLARE
    mouse_strain_id  BIGINT;
    mother_strain_id BIGINT;
    father_strain_id BIGINT;
BEGIN
    SELECT strain_id
    INTO mouse_strain_id
    FROM strain_transgenic_line
    WHERE id = NEW.strain_transgenic_line_id;

    IF NEW.mother_id IS NOT NULL THEN
        SELECT stl.strain_id
        INTO mother_strain_id
        FROM mouse m
        JOIN strain_transgenic_line stl
            ON stl.id = m.strain_transgenic_line_id
        WHERE m.id = NEW.mother_id;

        IF mother_strain_id IS NOT NULL
            AND mother_strain_id IS DISTINCT FROM mouse_strain_id
        THEN
            RAISE EXCEPTION
                'Mouse strain must match mother strain'
                USING ERRCODE = '23514',
                      CONSTRAINT = 'chk_mouse_mother_strain';
        END IF;
    END IF;

    IF NEW.father_id IS NOT NULL THEN
        SELECT stl.strain_id
        INTO father_strain_id
        FROM mouse m
        JOIN strain_transgenic_line stl
            ON stl.id = m.strain_transgenic_line_id
        WHERE m.id = NEW.father_id;

        IF father_strain_id IS NOT NULL
            AND father_strain_id IS DISTINCT FROM mouse_strain_id
        THEN
            RAISE EXCEPTION
                'Mouse strain must match father strain'
                USING ERRCODE = '23514',
                      CONSTRAINT = 'chk_mouse_father_strain';
        END IF;
    END IF;

    IF OLD.strain_transgenic_line_id
        IS DISTINCT FROM NEW.strain_transgenic_line_id
    THEN
        IF EXISTS (
            SELECT 1
            FROM mouse child
            JOIN strain_transgenic_line child_stl
                ON child_stl.id = child.strain_transgenic_line_id
            JOIN strain_transgenic_line new_stl
                ON new_stl.id = NEW.strain_transgenic_line_id
            WHERE (
                child.mother_id = OLD.id
                OR child.father_id = OLD.id
            )
            AND child_stl.strain_id
                IS DISTINCT FROM new_stl.strain_id
        ) THEN
            RAISE EXCEPTION
                'Mouse id=%: strain must match offspring strain',
                OLD.id
                USING ERRCODE = '23514',
                      CONSTRAINT = 'chk_mouse_offspring_strain';
        END IF;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;


CREATE TRIGGER trg_validate_mouse_parent_strain
BEFORE INSERT OR UPDATE OF
    strain_transgenic_line_id,
    mother_id,
    father_id
ON mouse
FOR EACH ROW
EXECUTE FUNCTION validate_mouse_parent_strain();