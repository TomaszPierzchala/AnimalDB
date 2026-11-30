package cz.animalhouse.entity

import cz.animalhouse.repository.MouseRepository
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.postgresql.util.PSQLException
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.util.ReflectionTestUtils
import org.testcontainers.postgresql.PostgreSQLContainer
import java.time.LocalDate
import javax.sql.DataSource

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(
    replace = AutoConfigureTestDatabase.Replace.NONE
)
class MouseTest {

    companion object {
        @ServiceConnection
        @JvmField
        val postgres =
            PostgreSQLContainer("postgres:17")
    }

    @Autowired
    lateinit var entityManager: TestEntityManager

    @Autowired
    lateinit var mouseRepository: MouseRepository

    @Autowired
    lateinit var dataSource: DataSource

    @Test
    fun `should use test PostgreSQL`() {
        dataSource.connection.use { connection ->
            println("JDBC URL: ${connection.metaData.url}")
            println("Database: ${connection.metaData.databaseProductName}")
            println("Container running: ${postgres.isRunning}")
            println("Container ID: ${postgres.containerId}")
            println("Container JDBC URL: ${postgres.jdbcUrl}")

            assertThat(connection.metaData.databaseProductName)
                .isEqualTo("PostgreSQL")

            assertThat(connection.metaData.url)
                .isEqualTo(postgres.jdbcUrl)
        }
    }

    @Nested
    inner class Persistence {

        @Test
        fun `should persist and load mouse`() {
            val strain = entityManager.persistFlushFind(
                Strain("C57BL/6J", "Black 6")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val director = entityManager.persistFlushFind(
                Person(
                    "Director",
                    "Procedure director"
                )
            )

            val procedure = entityManager.persistFlushFind(
                LabProcedure(
                    "P-32-2026",
                    "Test procedure",
                    "Test description",
                    director,
                    LocalDate.of(2026, 1, 1),
                    null
                )
            )

            val mouse = createMouse(
                animalNumber = 1001,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine,
                labProcedure = procedure,
                birthDate = LocalDate.of(2026, 1, 10),
                room = "Room A",
                rack = "Rack 1",
                cage = "Cage 12",
                origin = "Charles University",
                note = "Healthy mouse"
            )

            entityManager.persistAndFlush(mouse)
            entityManager.clear()

            val saved = requireNotNull(
                entityManager.find(
                    Mouse::class.java,
                    requireNotNull(mouse.id)
                )
            )

            assertThat(saved.id).isEqualTo(mouse.id)
            assertThat(saved.id).isNotNull()

            assertThat(saved.animalNumber)
                .isEqualTo(1001)

            assertThat(saved.sex)
                .isEqualTo(Mouse.Sex.M)

            assertThat(saved.strain.id)
                .isEqualTo(strain.id)

            assertThat(saved.strainTransgenicLine.id)
                .isEqualTo(strainTransgenicLine.id)

            assertThat(saved.labProcedure?.id)
                .isEqualTo(procedure.id)

            assertThat(saved.birthDate)
                .isEqualTo(LocalDate.of(2026, 1, 10))

            assertThat(saved.deathDate)
                .isNull()

            assertThat(saved.room)
                .isEqualTo("Room A")

            assertThat(saved.rack)
                .isEqualTo("Rack 1")

            assertThat(saved.cage)
                .isEqualTo("Cage 12")

            assertThat(saved.origin)
                .isEqualTo("Charles University")

            assertThat(saved.note)
                .isEqualTo("Healthy mouse")

            assertThat(saved)
                .isEqualTo(mouse)

            assertThat(saved.hashCode())
                .isEqualTo(mouse.hashCode())

            assertThat(saved.toString())
                .contains("Mouse [(id=")
                .contains("animalNumber=1001")
                .contains("sex=M")
                .contains("StrainTransgenicLine [id=(")
                .contains(", strain=Strain [id=")
                .contains(", code=C57BL/6J, name=Black 6], name=ABCD]")
        }

        @Test
        fun `should persist mouse with parents`() {
            val strain = entityManager.persistFlushFind(
                Strain("BALB", "BALB/c")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val mother = entityManager.persistFlushFind(
                createMouse(
                    animalNumber = 2001,
                    sex = Mouse.Sex.F,
                    line = strainTransgenicLine,
                    birthDate = LocalDate.of(2025, 1, 1),
                    room = "Room A",
                    rack = "Rack 1",
                    cage = "Cage 1",
                    note = "Mother mouse"
                )
            )

            val father = entityManager.persistFlushFind(
                createMouse(
                    animalNumber = 2002,
                    sex = Mouse.Sex.M,
                    line = strainTransgenicLine,
                    birthDate = LocalDate.of(2025, 1, 2),
                    room = "Room A",
                    rack = "Rack 1",
                    cage = "Cage 1",
                    note = "Father mouse"
                )
            )

            val child = createMouse(
                animalNumber = 2003,
                sex = Mouse.Sex.F,
                line = strainTransgenicLine,
                mother = mother,
                father = father,
                birthDate = LocalDate.of(2026, 1, 10),
                room = "Room B",
                rack = "Rack 2",
                cage = "Cage 3",
                note = "Child mouse"
            )

            entityManager.persistAndFlush(child)
            entityManager.clear()

            val saved = requireNotNull(
                entityManager.find(
                    Mouse::class.java,
                    requireNotNull(child.id)
                )
            )

            assertThat(saved.id).isEqualTo(child.id)

            assertThat(saved.mother?.id)
                .isEqualTo(mother.id)

            assertThat(saved.father?.id)
                .isEqualTo(father.id)

            assertThat(saved.mother?.animalNumber)
                .isEqualTo(2001)

            assertThat(saved.father?.animalNumber)
                .isEqualTo(2002)
        }

        @Test
        fun `should allow optional relations and text fields to be null`() {
            val strain = entityManager.persistFlushFind(
                Strain("FVB", "Friend Virus B")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val mouse = createMouse(
                animalNumber = 3001,
                sex = Mouse.Sex.F,
                line = strainTransgenicLine
            )

            entityManager.persistAndFlush(mouse)
            entityManager.clear()

            val saved = requireNotNull(
                entityManager.find(
                    Mouse::class.java,
                    requireNotNull(mouse.id)
                )
            )

            assertThat(saved.id).isEqualTo(mouse.id)

            assertThat(saved.strainTransgenicLine).isNotNull
            assertThat(saved.labProcedure).isNull()
            assertThat(saved.mother).isNull()
            assertThat(saved.father).isNull()

            assertThat(saved.birthDate).isNull()
            assertThat(saved.deathDate).isNull()

            assertThat(saved.room).isNull()
            assertThat(saved.rack).isNull()
            assertThat(saved.cage).isNull()
            assertThat(saved.origin).isNull()
            assertThat(saved.note).isNull()
        }
    }

    @Nested
    inner class RequiredFieldsConstraints {

        @Test
        fun `should reject null sex at database level`() {
            val strain = entityManager.persistFlushFind(
                Strain("129S", "129S strain")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val mouse = createMouse(
                animalNumber = 6001,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine
            )

            ReflectionTestUtils.setField(
                mouse,
                "sex",
                null
            )

            assertThatThrownBy {
                entityManager.persistAndFlush(mouse)
            }
                .hasRootCauseInstanceOf(
                    PSQLException::class.java
                )
                .hasMessageContaining(
                    "null value in column \"sex\""
                )
        }

        @Test
        fun `should reject null strain association at database level`() {
            val strain = entityManager.persistFlushFind(
                Strain("TEMP", "Temporary strain")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val mouse = createMouse(
                animalNumber = 7001,
                sex = Mouse.Sex.F,
                line = strainTransgenicLine
            )

            ReflectionTestUtils.setField(
                mouse,
                "strain",
                null
            )

            assertThatThrownBy {
                entityManager.persistAndFlush(mouse)
            }
                .isInstanceOf(org.hibernate.exception.ConstraintViolationException::class.java)
                .hasMessageContaining("ERROR: null value in column \"strain_id\"")
        }

        @Test
        fun `should reject null strainTransgenicLine association at database level`() {
            val strain = entityManager.persistFlushFind(
                Strain("TEMP", "Temporary strain")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val mouse = createMouse(
                animalNumber = 7001,
                sex = Mouse.Sex.F,
                line = strainTransgenicLine
            )

            ReflectionTestUtils.setField(
                mouse,
                "strainTransgenicLine",
                null
            )

            assertThatThrownBy {
                entityManager.persistAndFlush(mouse)
            }
                .isInstanceOf(org.hibernate.exception.ConstraintViolationException::class.java)
                .hasMessageContaining("ERROR: null value in column \"strain_transgenic_line_id\"")
        }
    }

    @Nested
    inner class UniquenessConstraints {

        @Test
        fun `should reject duplicate animal number`() {
            val strain = entityManager.persistFlushFind(
                Strain(
                    "NOD",
                    "Non-obese diabetic"
                )
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            entityManager.persistAndFlush(
                createMouse(
                    animalNumber = 5001,
                    sex = Mouse.Sex.F,
                    line = strainTransgenicLine
                )
            )

            val duplicate = createMouse(
                animalNumber = 5001,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine
            )

            assertThatThrownBy {
                entityManager.persistAndFlush(duplicate)
            }
                .hasRootCauseInstanceOf(
                    PSQLException::class.java
                )
                .hasMessageContaining(
                    "duplicate key value violates unique constraint"
                )
        }
    }

    @Nested
    inner class StrainConsistency {

        @Test
        fun `should allow inconsistent strain and transgenic line`() {
            val strain1 = entityManager.persistFlushFind(
                Strain("BALB", "BALB/c")
            )
            val strain2 = entityManager.persistFlushFind(
                Strain("C57BL", "C57BL/6")
            )

            val line = entityManager.persistFlushFind(
                StrainTransgenicLine(strain1, "ABCD")
            )

            val mouse = entityManager.persistFlushFind(
                Mouse(
                    animalNumber = 9004,
                    sex = Mouse.Sex.F,
                    strain = strain2,
                    strainTransgenicLine = line
                )
            )

            entityManager.clear()

            val saved = requireNotNull(
                entityManager.find(Mouse::class.java, requireNotNull(mouse.id))
            )

            assertThat(saved.strain.id).isEqualTo(strain2.id)
            assertThat(saved.strainTransgenicLine.strain.id)
                .isEqualTo(strain1.id)

            assertThat(saved.strain.id)
                .isNotEqualTo(saved.strainTransgenicLine.strain.id)
        }
    }

    @Nested
    inner class ParentStrainConstraints {

        @Test
        fun `should reject mouse with different strain than mother`() {
            val strain = entityManager.persistFlushFind(
                Strain("C57BL/6J", "Black 6")
            )
            val strainDifferent = entityManager.persistFlushFind(
                Strain("C57BL/--", "Different")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )
            val strainTransgenicLineDifferent = entityManager.persistFlushFind(
                StrainTransgenicLine(strainDifferent, "ABCD")
            )

            assertThat(strain.id).isNotEqualTo(strainDifferent.id)
            assertThat(strainTransgenicLine.id).isNotEqualTo(strainTransgenicLineDifferent.id)

            val mother = createMouse(
                animalNumber = 101,
                sex = Mouse.Sex.F,
                line = strainTransgenicLineDifferent,
                birthDate = LocalDate.of(2025, 6, 10),
                room = "Room B",
                rack = "Rack 13",
                cage = "Cage 7",
                origin = "Charles University",
                note = "Healthy mouse"
            )
            val father = createMouse(
                animalNumber = 102,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2025, 8, 7),
                room = "Room C",
                rack = "Rack 3",
                cage = "Cage 4",
                origin = "Charles University",
                note = "Healthy mouse"
            )

            val child = createMouse(
                animalNumber = 1701,
                mother = mother,
                father = father,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2026, 2, 17),
                room = "Room A",
                rack = "Rack 1",
                cage = "Cage 12",
                origin = "Charles University",
                note = "Healthy mouse"
            )

            entityManager.persistAndFlush(father)
            entityManager.persistAndFlush(mother)

            assertThatThrownBy {
                entityManager.persistAndFlush(child)
            }
                .isInstanceOf(org.hibernate.exception.ConstraintViolationException::class.java)
                .hasRootCauseInstanceOf(PSQLException::class.java)
                .hasMessageContaining("ERROR: Mouse strain must match mother strain")
        }

        @Test
        fun `should reject mouse with different strain than father`() {
            val strain = entityManager.persistFlushFind(
                Strain("C57BL/6J", "Black 6")
            )
            val strainDifferent = entityManager.persistFlushFind(
                Strain("C57BL/--", "Different")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )
            val strainTransgenicLineDifferent = entityManager.persistFlushFind(
                StrainTransgenicLine(strainDifferent, "ABCD")
            )

            assertThat(strain.id).isNotEqualTo(strainDifferent.id)
            assertThat(strainTransgenicLine.id).isNotEqualTo(strainTransgenicLineDifferent.id)

            val mother = createMouse(
                animalNumber = 101,
                sex = Mouse.Sex.F,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2025, 6, 10),
                room = "Room B",
                rack = "Rack 13",
                cage = "Cage 7",
                origin = "Charles University",
                note = "Healthy mouse"
            )
            val father = createMouse(
                animalNumber = 102,
                sex = Mouse.Sex.M,
                line = strainTransgenicLineDifferent,
                birthDate = LocalDate.of(2025, 8, 7),
                room = "Room C",
                rack = "Rack 3",
                cage = "Cage 4",
                origin = "Charles University",
                note = "Healthy mouse"
            )

            val child = createMouse(
                animalNumber = 1701,
                mother = mother,
                father = father,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2026, 2, 17),
                room = "Room A",
                rack = "Rack 1",
                cage = "Cage 12",
                origin = "Charles University",
                note = "Healthy mouse"
            )

            entityManager.persistAndFlush(father)
            entityManager.persistAndFlush(mother)

            assertThatThrownBy {
                mouseRepository.saveAndFlush(child)
            }
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException::class.java)
                .hasCauseInstanceOf(org.hibernate.exception.ConstraintViolationException::class.java)
                .hasRootCauseInstanceOf(PSQLException::class.java)
                .hasMessageContaining("ERROR: Mouse strain must match father strain")
        }

        @Test
        fun `should reject parent strain change when offspring exists`(){
            val strain = entityManager.persistFlushFind(
                Strain("C57BL/6J", "Black 6")
            )

            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val mother = createMouse(
                animalNumber = 101,
                sex = Mouse.Sex.F,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2025, 6, 10),
                room = "Room B",
                rack = "Rack 13",
                cage = "Cage 7",
                origin = "Charles University",
                note = "Healthy mouse"
            )
            val father = createMouse(
                animalNumber = 102,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2025, 8, 7),
                room = "Room C",
                rack = "Rack 3",
                cage = "Cage 4",
                origin = "Charles University",
                note = "Healthy mouse"
            )

            val son = createMouse(
                animalNumber = 1701,
                mother = mother,
                father = father,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2026, 2, 17),
                room = "Room A",
                rack = "Rack 1",
                cage = "Cage 12",
                origin = "Charles University",
                note = "Healthy mouse"
            )
            val daughter = createMouse(
                animalNumber = 1801,
                mother = mother,
                father = father,
                sex = Mouse.Sex.F,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2026, 2, 19),
                room = "Room A",
                rack = "Rack 1",
                cage = "Cage 12",
                origin = "Charles University",
                note = "Healthy mouse"
            )

            entityManager.persistAndFlush(father)
            entityManager.persistAndFlush(mother)
            entityManager.persistAndFlush(son)
            entityManager.persistAndFlush(daughter)

            val strainChanged = entityManager.persistFlushFind(
                Strain("C57BL/--", "other")
            )
            val strainTransgenicLineChanged = StrainTransgenicLine(strainChanged, "changed")

            entityManager.persistAndFlush(strainTransgenicLineChanged)

            mother.strainTransgenicLine = strainTransgenicLineChanged


            assertThatThrownBy {
                entityManager.flush()
            }
                .isInstanceOf(org.hibernate.exception.ConstraintViolationException::class.java)
                .hasRootCauseInstanceOf(PSQLException::class.java)
                .hasMessageContaining("ERROR: Mouse id=")
                .hasMessageContaining(": strain must match offspring strain")
        }

        @Test
        fun `should reject offspring strain change when parents exist`(){
            val strain = entityManager.persistFlushFind(
                Strain("C57BL/6J", "Black 6")
            )

            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val mother = createMouse(
                animalNumber = 101,
                sex = Mouse.Sex.F,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2025, 6, 10),
                room = "Room B",
                rack = "Rack 13",
                cage = "Cage 7",
                origin = "Charles University",
                note = "Healthy mouse"
            )
            val father = createMouse(
                animalNumber = 102,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine,
                birthDate = LocalDate.of(2025, 8, 7),
                room = "Room C",
                rack = "Rack 3",
                cage = "Cage 4",
                origin = "Charles University",
                note = "Healthy mouse"
            )

            val son = createMouse(
                animalNumber = 1701,
                mother = mother,
                father = father,
                sex = Mouse.Sex.M,
                line = strainTransgenicLine
            )

            entityManager.persistAndFlush(father)
            entityManager.persistAndFlush(mother)
            entityManager.persistAndFlush(son)

            val strainChanged = entityManager.persistFlushFind(
                Strain("C57BL/--", "other")
            )
            val strainTransgenicLineChanged = StrainTransgenicLine(strainChanged, "changed")

            entityManager.persistAndFlush(strainTransgenicLineChanged)

            son.strainTransgenicLine = strainTransgenicLineChanged


            assertThatThrownBy {
                entityManager.flush()
            }
                .isInstanceOf(org.hibernate.exception.ConstraintViolationException::class.java)
                .hasRootCauseInstanceOf(PSQLException::class.java)
                .hasMessageContaining("Mouse strain must match mother strain")
        }

        @Test
        fun `should allow different transgenic lines with same strain`() {
            val strain = entityManager.persistFlushFind(
                Strain("C57BL/6J", "Black 6")
            )

            val motherLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )

            val fatherLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "EFGH")
            )

            val childLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "IJKL")
            )

            assertThat(
                listOf(motherLine.id, fatherLine.id, childLine.id)
            ).doesNotHaveDuplicates()

            val mother = createMouse(
                animalNumber = 101,
                sex = Mouse.Sex.F,
                line = motherLine,
                birthDate = LocalDate.of(2025, 6, 10),
                room = "Room B",
                rack = "Rack 13",
                cage = "Cage 7",
                origin = "Charles University",
                note = "Mother"
            )

            val father = createMouse(
                animalNumber = 102,
                sex = Mouse.Sex.M,
                line = fatherLine,
                birthDate = LocalDate.of(2025, 8, 7),
                room = "Room C",
                rack = "Rack 3",
                cage = "Cage 4",
                origin = "Charles University",
                note = "Father"
            )

            entityManager.persistAndFlush(mother)
            entityManager.persistAndFlush(father)

            val child = createMouse(
                animalNumber = 1701,
                mother = mother,
                father = father,
                sex = Mouse.Sex.M,
                line = childLine,
                birthDate = LocalDate.of(2026, 2, 17),
                room = "Room A",
                rack = "Rack 1",
                cage = "Cage 12",
                origin = "Charles University",
                note = "Child"
            )

            // When
            assertThatCode {
                entityManager.persistAndFlush(child)
            }.doesNotThrowAnyException()

            val childId = requireNotNull(child.id)

            entityManager.clear()

            // Then
            val savedChild = requireNotNull(
                entityManager.find(Mouse::class.java, childId)
            )

            val savedMother = requireNotNull(savedChild.mother)
            val savedFather = requireNotNull(savedChild.father)

            assertThat(savedChild.strainTransgenicLine.id)
                .isEqualTo(childLine.id)

            assertThat(savedMother.strainTransgenicLine.id)
                .isEqualTo(motherLine.id)

            assertThat(savedFather.strainTransgenicLine.id)
                .isEqualTo(fatherLine.id)

            assertThat(savedChild.strainTransgenicLine.strain.id)
                .isEqualTo(strain.id)

            assertThat(savedMother.strainTransgenicLine.strain.id)
                .isEqualTo(strain.id)

            assertThat(savedFather.strainTransgenicLine.strain.id)
                .isEqualTo(strain.id)
        }
    }

    @Nested
    inner class AuditTrigger {

        @Test
        fun `should update mouse`() {
            val strain = entityManager.persistFlushFind(
                Strain("DBA", "DBA/2")
            )
            val newStrain = entityManager.persistFlushFind(
                Strain("NEW", "New/13")
            )
            val strainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "ABCD")
            )
            val newStrainTransgenicLine = entityManager.persistFlushFind(
                StrainTransgenicLine(newStrain, "XYZ")
            )

            val mouse = entityManager.persistFlushFind(
                createMouse(
                    animalNumber = 4001,
                    sex = Mouse.Sex.M,
                    line = strainTransgenicLine,
                    birthDate = LocalDate.of(2026, 1, 1),
                    room = "Room A",
                    rack = "Rack 1",
                    cage = "Cage 1",
                    note = "Initial note"
                )
            )

            mouse.room = "Room B"
            mouse.rack = "Rack 2"
            mouse.cage = "Cage 5"
            mouse.deathDate = LocalDate.of(2026, 5, 1)
            mouse.note = "Updated note"
            mouse.strain = newStrain
            mouse.strainTransgenicLine = newStrainTransgenicLine

            entityManager.persistAndFlush(mouse)
            entityManager.clear()

            val saved = requireNotNull(
                entityManager.find(
                    Mouse::class.java,
                    requireNotNull(mouse.id)
                )
            )

            assertThat(saved.room)
                .isEqualTo("Room B")

            assertThat(saved.rack)
                .isEqualTo("Rack 2")

            assertThat(saved.cage)
                .isEqualTo("Cage 5")

            assertThat(saved.deathDate)
                .isEqualTo(LocalDate.of(2026, 5, 1))

            assertThat(saved.note)
                .contains("column Cage value changed from Cage 1 to Cage 5")
                .contains("column Death Date value changed from NULL to 2026-05-01")
                .contains("column Rack value changed from Rack 1 to Rack 2")
                .contains("column Room value changed from Room A to Room B")
                .contains("column Strain value changed from 'DBA — DBA/2' to 'NEW — New/13'")
                .contains("column StrainTransgenicLine value changed from 'DBA — DBA/2:ABCD' to 'NEW — New/13:XYZ'")
                .contains("Updated note")
                .doesNotContain("Initial note")
        }
    }

    private fun createMouse(
        animalNumber: Int,
        sex: Mouse.Sex,
        line: StrainTransgenicLine,
        labProcedure: LabProcedure? = null,
        mother: Mouse? = null,
        father: Mouse? = null,
        birthDate: LocalDate? = null,
        room: String? = null,
        rack: String? = null,
        cage: String? = null,
        origin: String? = null,
        note: String? = null
    ): Mouse =
        Mouse(
            animalNumber = animalNumber,
            sex = sex,
            strain = line.strain,
            strainTransgenicLine = line,
            labProcedure = labProcedure,
            mother = mother,
            father = father,
            birthDate = birthDate,
            room = room,
            rack = rack,
            cage = cage,
            origin = origin,
            note = note
        )
}
