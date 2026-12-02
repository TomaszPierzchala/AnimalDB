package cz.animalhouse.entity

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatObject
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.postgresql.util.PSQLException
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.test.context.transaction.TestTransaction
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.util.ReflectionTestUtils
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.Connection
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

import java.time.LocalDate
import javax.sql.DataSource

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(
    replace = AutoConfigureTestDatabase.Replace.NONE
)
class MatingTest {

    companion object {
        @ServiceConnection
        @JvmField
        val postgres =
            PostgreSQLContainer("postgres:17")
    }

    @Autowired
    lateinit var entityManager: TestEntityManager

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

    @Test
    fun `should persist and load mating`() {
        val strain = entityManager.persistFlushFind(
            Strain("C57BL/6J", "Black 6")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val father = Mouse(
            animalNumber = 1001,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = LocalDate.of(2026, 1, 10),
            room = "Room A",
            rack = "Rack 1",
            cage = "Cage 12",
            origin = "Charles University",
            note = "Healthy mouse"
        )
        entityManager.persistAndFlush(father)

        val mother = Mouse(
            animalNumber = 3013,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = LocalDate.of(2026, 2, 20),
            room = "Room A",
            rack = "Rack 2",
            cage = "Cage 17",
            origin = "Charles University",
            note = "Healthy mouse"
        )
        entityManager.persistAndFlush(mother)

        val mating = Mating(
            female = mother,
            male = father,
            matingDate = LocalDate.of(2026, 5, 17),
            plugDate = LocalDate.of(2026, 5, 18),
            pregnancyDate = LocalDate.of(2026, 5, 22),
            birthDate = LocalDate.of(2026, 6, 6),
            weaningDate = LocalDate.of(2026, 6, 29),
            bornCount = 10,
            aliveCount = 8,
            femaleCount = 4,
            maleCount = 2,
            note = "Everything is fine"
        )

        entityManager.persistAndFlush(mating)
        entityManager.clear()

        val saved = requireNotNull(
            entityManager.find(
                Mating::class.java,
                requireNotNull(mating.id)
            )
        )

        assertThat(saved).isNotNull()
        assertThat(saved.id).isNotNull()

        assertThat(saved.male).isNotNull()
        assertThat(saved.male.animalNumber)
            .isEqualTo(1001)

        assertThat(saved.male.sex)
            .isEqualTo(Mouse.Sex.M)
        assertThat(saved.male.strainTransgenicLine).isEqualTo(strainTransgenicLine)

        assertThat(saved.female).isNotNull()
        assertThat(saved.female.animalNumber)
            .isEqualTo(3013)

        assertThat(saved.female.sex)
            .isEqualTo(Mouse.Sex.F)
        assertThat(saved.female.strainTransgenicLine).isEqualTo(strainTransgenicLine)

        assertThat(saved.matingDate).isEqualTo(LocalDate.of(2026, 5, 17))
        assertThat(saved.plugDate).isEqualTo(LocalDate.of(2026, 5, 18),)
        assertThat(saved.pregnancyDate).isEqualTo(LocalDate.of(2026, 5, 22))
        assertThat(saved.birthDate).isEqualTo(LocalDate.of(2026, 6, 6))
        assertThat(saved.weaningDate).isEqualTo(LocalDate.of(2026, 6, 29))
        assertThat(saved.endMatingDate).isEqualTo(LocalDate.of(2026, 6, 29))

        assertThat(saved.bornCount).isEqualTo(10)
        assertThat(saved.aliveCount).isEqualTo(8)
        assertThat(saved.femaleCount).isEqualTo(4)
        assertThat(saved.maleCount).isEqualTo(2)
        assertThat(saved.note).isEqualTo("Everything is fine")

        // compares by entity.id
        assertThat(saved).isEqualTo(mating)

        assertThat(saved.hashCode()).isEqualTo(mating.hashCode())

        assertThat(saved.toString())
            .contains("Mating [(id=")
            .contains("), (female=Mouse [(")
            .contains("), animalNumber=3013, sex=F, strainTransgenicLine=StrainTransgenicLine [id=(32),")
            .contains(", strainTransgenicLine=StrainTransgenicLine [id=(32), strain=Strain [id=32, code=C57BL/6J, name=Black 6], name=XYZ]])")
            .contains(", name=XYZ]]), (male=Mouse [(id=59), animalNumber=1001, sex=M,")
            .contains("sex=M, strainTransgenicLine=StrainTransgenicLine [id=(32), strain=Strain [id=32")
            .contains("[id=32, code=C57BL/6J, name=Black 6], name=XYZ]]), note=Everything is fine)]")
    }

    @Test
    fun `should allow optional dates counts and note to be null`() {
        val strain = entityManager.persistFlushFind(
            Strain("FVB", "Friend Virus B")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val mother = Mouse(
            animalNumber = 3001,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(mother)

        val father = Mouse(
            animalNumber = 3009,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(father)
        entityManager.clear()

        val mating = Mating(
            female = mother,
            male = father,
            matingDate = null,
            plugDate = null,
            pregnancyDate = null,
            birthDate = null,
            weaningDate = null,
            bornCount = null,
            aliveCount = null,
            femaleCount = null,
            maleCount = null,
            note = null
        )

        entityManager.persistAndFlush(mating)
        entityManager.clear()

        val saved = requireNotNull(
            entityManager.find(
                Mating::class.java,
                requireNotNull(mating.id)
            )
        )

        assertThat(saved).isNotNull()
        assertThat(saved.id).isNotNull()

        assertThat(saved.male).isNotNull()
        assertThat(saved.female).isNotNull()

        assertThat(saved.matingDate).isNull()
        assertThat(saved.plugDate).isNull()
        assertThat(saved.pregnancyDate).isNull()
        assertThat(saved.birthDate).isNull()
        assertThat(saved.weaningDate).isNull()
        assertThat(saved.endMatingDate).isNull()

        assertThat(saved.bornCount).isNull()
        assertThat(saved.aliveCount).isNull()
        assertThat(saved.femaleCount).isNull()
        assertThat(saved.maleCount).isNull()
        assertThat(saved.note).isNull()
    }

    @Test
    fun `should update mating`() {
        val strain = entityManager.persistFlushFind(
            Strain("DBA", "DBA/2")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val mother = Mouse(
            animalNumber = 3001,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(mother)

        val father = Mouse(
            animalNumber = 3009,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(father)


        val mating = Mating(
            female = mother,
            male = father,
            matingDate = null,
            plugDate = null,
            pregnancyDate = null,
            birthDate = null,
            weaningDate = null,
            bornCount = null,
            aliveCount = null,
            femaleCount = null,
            maleCount = null,
            note = null
        )

        entityManager.persistAndFlush(mating)

        val uncle = Mouse(
            animalNumber = 3017,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(uncle)

        mating.male = uncle

        mating.matingDate = LocalDate.of(2026, 5, 1)
        mating.plugDate = LocalDate.of(2026, 5, 3)
        mating.pregnancyDate = LocalDate.of(2026, 5, 13)
        mating.birthDate = LocalDate.of(2026, 6, 4)
        mating.weaningDate = LocalDate.of(2026, 6, 25)

        mating.bornCount = 13
        mating.aliveCount = 12
        mating.femaleCount = 7
        mating.maleCount = 5
        mating.note = "Some note"

        entityManager.flush()
        entityManager.clear()

        val saved = requireNotNull(
            entityManager.find(
                Mating::class.java,
                requireNotNull(mating.id)
            )
        )

        assertThat(saved.female).isEqualTo(mother)

        assertThat(saved.male).isEqualTo(uncle)

        assertThat(saved.matingDate).isEqualTo(LocalDate.of(2026, 5, 1))

        assertThat(saved.plugDate).isEqualTo(LocalDate.of(2026, 5, 3))
        assertThat(saved.pregnancyDate).isEqualTo(LocalDate.of(2026, 5, 13))
        assertThat(saved.birthDate).isEqualTo(LocalDate.of(2026, 6, 4))
        assertThat(saved.weaningDate).isEqualTo(LocalDate.of(2026, 6, 25))
        assertThat(saved.endMatingDate).isEqualTo(LocalDate.of(2026, 6, 25))

        assertThat(saved.bornCount).isEqualTo(13)
        assertThat(saved.aliveCount).isEqualTo(12)
        assertThat(saved.femaleCount).isEqualTo(7)
        assertThat(saved.maleCount).isEqualTo(5)

        assertThat(saved.note).isEqualTo("Some note")

    }

    @Test
    fun `should reject null as a male`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val female = Mouse(
            animalNumber = 5001,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = female,
        )
        ReflectionTestUtils.setField(
            mating,
            "male",
            null
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: Mouse with id <NULL> must exists and be male (M)"
            )
    }

    @Test
    fun `should reject null as a female`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)

        val mating = Mating(
            female = male,
            male = male,
        )
        ReflectionTestUtils.setField(
            mating,
            "female",
            null
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: Mouse with id <NULL> must exists and be female (F)"
            )
    }

    @Test
    fun `should reject same mouse as male and female`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val CONST_MALE_ID = male.id

        val mating = Mating(
            female = male,
            male = male,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining("ERROR: Mouse with id $CONST_MALE_ID must exists and be female (F)")
    }

    @Test
    fun `should reject mating_date not before plug_date`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,
            matingDate = LocalDate.of(2026, 5, 1),
            plugDate = LocalDate.of(2026, 4, 30)
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint"
            )
    }

    @Test
    fun `should reject plug_date not before pregnancy_date`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            plugDate = LocalDate.of(2026, 4, 30),
            pregnancyDate = LocalDate.of(2026, 4, 27)
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint"
            )
    }

    @Test
    fun `should reject pregnancy_date not before birth_date`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            pregnancyDate = LocalDate.of(2026, 4, 27),
            birthDate = LocalDate.of(2026, 4, 23)
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint"
            )
    }

    @Test
    fun `should reject birth_date not before weaning_date`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            birthDate = LocalDate.of(2026, 4, 23),
            weaningDate = LocalDate.of(2026, 4, 2)
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint"
            )
    }

    @Test
    fun `should reject born_count negative`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            bornCount = -1,
            aliveCount = null,
            femaleCount = null,
            maleCount = null,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint \"chk_mating_counts\""
            )
    }

    @Test
    fun `should reject alive_count negative`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            bornCount = null,
            aliveCount = -1,
            femaleCount = null,
            maleCount = null,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint \"chk_mating_counts\""
            )
    }

    @Test
    fun `should reject female_count negative`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            bornCount = null,
            aliveCount = null,
            femaleCount = -1,
            maleCount = null,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint \"chk_mating_counts\""
            )
    }

    @Test
    fun `should reject male_count negative`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            bornCount = null,
            aliveCount = null,
            femaleCount = null,
            maleCount = -1,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint \"chk_mating_counts\""
            )
    }

    @Test
    fun `should reject alive_count bigger then born_count`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            bornCount = 10,
            aliveCount = 11,
            femaleCount = null,
            maleCount = null,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint"
            )
    }

    @Test
    fun `should reject female_count bigger then alive_count`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            bornCount = null,
            aliveCount = 11,
            femaleCount = 12,
            maleCount = null,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint"
            )
    }

    @Test
    fun `should reject male_count bigger then alive_count`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            bornCount = null,
            aliveCount = 11,
            femaleCount = null,
            maleCount = 12,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint"
            )
    }

    @Test
    fun `should reject sum of female_count and male_count bigger then alive_count`() {
        val strain = entityManager.persistFlushFind(
            Strain(
                "NOD",
                "Non-obese diabetic"
            )
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = Mouse(
            animalNumber = 301,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(male)
        val female = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        entityManager.persistAndFlush(female)

        val mating = Mating(
            female = female,
            male = male,

            bornCount = null,
            aliveCount = 11,
            femaleCount = 5,
            maleCount = 7,
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(
                PSQLException::class.java
            )
            .hasMessageContaining(
                "ERROR: new row for relation \"mating\" violates check constraint"
            )
    }

    // Cases added for chk_mating_counts: constraints against born_count,
    // including cases where alive_count is unknown (NULL).
    @ParameterizedTest(name = "reject counts: born={0}, alive={1}, female={2}, male={3}")
    @CsvSource(
        value = [
            "10, NULL, 11, NULL", // female_count > born_count
            "10, NULL, NULL, 11", // male_count > born_count
            "10, NULL, 6, 5"     // female_count + male_count > born_count
        ],
        nullValues = ["NULL"]
    )
    fun `should reject counts exceeding born_count`(
        born: Int?, alive: Int?, femaleCount: Int?, maleCount: Int?
    ) {
        val strain = entityManager.persistFlushFind(
            Strain("NOD", "Non-obese diabetic")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val female = entityManager.persistFlushFind(
            Mouse(animalNumber = 1301, sex = Mouse.Sex.F, strain = strain,
                strainTransgenicLine = strainTransgenicLine)
        )
        val male = entityManager.persistFlushFind(
            Mouse(animalNumber = 301, sex = Mouse.Sex.M, strain = strain,
                strainTransgenicLine = strainTransgenicLine)
        )

        val mating = Mating(
            female = female,
            male = male,
            bornCount = born,
            aliveCount = alive,
            femaleCount = femaleCount,
            maleCount = maleCount
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(PSQLException::class.java)
            .hasMessageContaining("violates check constraint \"chk_mating_counts\"")
    }

    // Boundary and nullable cases that must remain valid.
    @ParameterizedTest(name = "accept counts: born={0}, alive={1}, female={2}, male={3}")
    @CsvSource(
        value = [
            "10, NULL, 4, 5",    // missing alive_count, sum <= born_count
            "10, NULL, 10, NULL", // female_count == born_count
            "10, NULL, NULL, 10", // male_count == born_count
            "10, NULL, 6, 4",    // female_count + male_count == born_count
            "10, 8, 3, 5",       // female_count + male_count == alive_count
            "0, 0, 0, 0",        // zeros are valid
            "NULL, NULL, 4, 5"  // unknown totals are allowed
        ],
        nullValues = ["NULL"]
    )
    fun `should allow consistent counts at boundaries`(
        born: Int?, alive: Int?, femaleCount: Int?, maleCount: Int?
    ) {
        val strain = entityManager.persistFlushFind(
            Strain("NOD", "Non-obese diabetic")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val female = entityManager.persistFlushFind(
            Mouse(animalNumber = 1301, sex = Mouse.Sex.F, strain = strain,
                strainTransgenicLine = strainTransgenicLine)
        )
        val male = entityManager.persistFlushFind(
            Mouse(animalNumber = 301, sex = Mouse.Sex.M, strain = strain,
                strainTransgenicLine = strainTransgenicLine)
        )

        val mating = Mating(
            female = female,
            male = male,
            bornCount = born,
            aliveCount = alive,
            femaleCount = femaleCount,
            maleCount = maleCount
        )

        entityManager.persistAndFlush(mating)
        entityManager.clear()

        val saved = requireNotNull(
            entityManager.find(Mating::class.java, requireNotNull(mating.id))
        )
        assertThat(saved.bornCount).isEqualTo(born)
        assertThat(saved.aliveCount).isEqualTo(alive)
        assertThat(saved.femaleCount).isEqualTo(femaleCount)
        assertThat(saved.maleCount).isEqualTo(maleCount)
    }

    @Test
    fun `should reject nonexistent female_id`() {
        val strain = entityManager.persistFlushFind(
            Strain("NOD", "Non-obese diabetic")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val male = entityManager.persistFlushFind(
            Mouse(
                animalNumber = 301,
                sex = Mouse.Sex.M,
                strain = strain,
                strainTransgenicLine = strainTransgenicLine
            )
        )

        val nonexistentFemale = entityManager.entityManager.getReference(
            Mouse::class.java,
            999999L
        )

        val mating = Mating(
            female = nonexistentFemale,
            male = male
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(PSQLException::class.java)
            .hasMessageContaining("ERROR: Mouse with id 999999 must exists and be female (F)")
    }

    @Test
    fun `should reject nonexistent male_id`() {
        val strain = entityManager.persistFlushFind(
            Strain("NOD", "Non-obese diabetic")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val female = entityManager.persistFlushFind(
            Mouse(
                animalNumber = 1301,
                sex = Mouse.Sex.F,
                strain = strain,
                strainTransgenicLine = strainTransgenicLine
            )
        )

        val nonexistentMale = entityManager.entityManager.getReference(
            Mouse::class.java,
            999999L
        )

        val mating = Mating(
            female = female,
            male = nonexistentMale
        )

        assertThatThrownBy {
            entityManager.persistAndFlush(mating)
        }
            .hasRootCauseInstanceOf(PSQLException::class.java)
            .hasMessageContaining("ERROR: Mouse with id 999999 must exists and be male (M)")
    }

    @Test
    fun `should allow missing intermediate dates`() {
        val strain = entityManager.persistFlushFind(
            Strain("NOD", "Non-obese diabetic")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val female = entityManager.persistFlushFind(
            Mouse(
                animalNumber = 1301,
                sex = Mouse.Sex.F,
                strain = strain,
                strainTransgenicLine = strainTransgenicLine
            )
        )

        val male = entityManager.persistFlushFind(
            Mouse(
                animalNumber = 301,
                sex = Mouse.Sex.M,
                strain = strain,
                strainTransgenicLine = strainTransgenicLine
            )
        )

        val mating = Mating(
            female = female,
            male = male,
            matingDate = LocalDate.of(2026, 5, 1),
            plugDate = null,
            pregnancyDate = null,
            birthDate = LocalDate.of(2026, 6, 1),
            weaningDate = LocalDate.of(2026, 6, 22)
        )

        entityManager.persistAndFlush(mating)
        entityManager.clear()

        val saved = requireNotNull(
            entityManager.find(
                Mating::class.java,
                requireNotNull(mating.id)
            )
        )

        assertThat(saved.matingDate)
            .isEqualTo(LocalDate.of(2026, 5, 1))

        assertThat(saved.plugDate).isNull()
        assertThat(saved.pregnancyDate).isNull()

        assertThat(saved.birthDate)
            .isEqualTo(LocalDate.of(2026, 6, 1))

        assertThat(saved.weaningDate)
            .isEqualTo(LocalDate.of(2026, 6, 22))

        assertThat(saved.endMatingDate)
            .isEqualTo(LocalDate.of(2026, 6, 22))
    }

    @Test
    fun `should delete mating without deleting mice`() {
        val strain = entityManager.persistFlushFind(
            Strain("NOD", "Non-obese diabetic")
        )
        val strainTransgenicLine = entityManager.persistFlushFind(
            StrainTransgenicLine(strain, "XYZ")
        )

        val female = entityManager.persistFlushFind(
            Mouse(
                animalNumber = 1301,
                sex = Mouse.Sex.F,
                strain = strain,
                strainTransgenicLine = strainTransgenicLine
            )
        )

        val male = entityManager.persistFlushFind(
            Mouse(
                animalNumber = 301,
                sex = Mouse.Sex.M,
                strain = strain,
                strainTransgenicLine = strainTransgenicLine
            )
        )

        val mating = entityManager.persistFlushFind(
            Mating(
                female = female,
                male = male
            )
        )

        val matingId = requireNotNull(mating.id)
        val femaleId = requireNotNull(female.id)
        val maleId = requireNotNull(male.id)

        entityManager.remove(mating)
        entityManager.flush()
        entityManager.clear()

        assertThat(
            entityManager.find(Mating::class.java, matingId)
        ).isNull()

        assertThat(
            entityManager.find(Mouse::class.java, femaleId)
        ).isNotNull()

        assertThat(
            entityManager.find(Mouse::class.java, maleId)
        ).isNotNull()
    }

    @Nested
    inner class ActiveMatingConstraints {

        private lateinit var line: StrainTransgenicLine

        @BeforeEach
        fun setUp() {
            val strain = entityManager.persistFlushFind(
                Strain("C57BL/6J", "Black 6")
            )
            line = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "XYZ")
            )
        }

        private fun createMouse(number: Int, sex: Mouse.Sex): Mouse =
            entityManager.persistFlushFind(
                Mouse(
                    animalNumber = number,
                    sex = sex,
                    strain = line.strain,
                    strainTransgenicLine = line,
                    birthDate = LocalDate.of(2025, 1, 1)
                )
            )

        private fun female(number: Int): Mouse = createMouse(number, Mouse.Sex.F)

        private fun male(number: Int): Mouse = createMouse(number, Mouse.Sex.M)

        private fun activeMating(female: Mouse, male: Mouse): Mating =
            entityManager.persistFlushFind(Mating(female = female, male = male))

        // Native UPDATE keeps these tests independent of the entity's endMatingDate setter.
        private fun setEndDate(mating: Mating, date: LocalDate?) {
            entityManager.flush()
            entityManager.entityManager.createNativeQuery(
                "UPDATE mating SET end_mating_date = CAST(:endDate AS date) WHERE id = :id"
            )
                .setParameter("endDate", date)
                .setParameter("id", requireNotNull(mating.id))
                .executeUpdate()
            entityManager.refresh(mating)
        }

        private fun assertFemaleLimit(action: () -> Unit) {
            assertThatThrownBy { action() }
                .rootCause()
                .isInstanceOfSatisfying(PSQLException::class.java) { exception ->
                    assertThat(exception.sqlState).isEqualTo("23505")
                    assertThat(exception.serverErrorMessage?.constraint)
                        .isEqualTo("uq_mating_active_female")
                    assertThat(exception.serverErrorMessage?.message)
                        .isEqualTo("duplicate key value violates unique constraint \"uq_mating_active_female\"")
                }
        }

        private fun assertMaleLimit(male: Mouse, action: () -> Unit) {
            assertThatThrownBy {
                action()
            }
                .rootCause()
                .isInstanceOfSatisfying(PSQLException::class.java) { exception ->
                    assertThat(exception.sqlState)
                        .isEqualTo("23514")

                    assertThat(exception.serverErrorMessage?.message)
                        .isEqualTo("Male mouse ${male.id} already has two active matings")
                    assertThat(exception.serverErrorMessage?.constraint)
                        .isEqualTo("chk_mating_active_male_limit")
                }
        }

        @Test
        fun `should reject second active mating for same female`() {
            val female = female(101)
            val male1 = male(201)
            val male2 = male(202)
            activeMating(female, male1)

            assertFemaleLimit {
                activeMating(female, male2)
            }
        }

        @Test
        fun `should allow new active mating after female previous mating ends`() {
            val female = female(101)
            val first = activeMating(female, male(201))
            setEndDate(first, LocalDate.of(2026, 5, 1))

            val second = activeMating(female, male(202))

            assertThat(first.endMatingDate).isNotNull()
            assertThat(second.endMatingDate).isNull()
        }

        @Test
        fun `should reject reopening mating when female already has active mating`() {
            val female = female(101)
            val first = activeMating(female, male(201))
            setEndDate(first, LocalDate.of(2026, 5, 1))
            activeMating(female, male(202))

            assertFemaleLimit { setEndDate(first, null) }
        }

        @Test
        fun `should reject changing active mating to female already in active mating`() {
            val female1 = female(101)
            val female2 = female(102)

            activeMating(female1, male(201))
            val second = activeMating(female2, male(202))

            second.female = female1

            assertFemaleLimit {
                entityManager.flush()
            }
        }

        @Test
        fun `should allow two active matings for same male`() {
            val male = male(201)
            val first = activeMating(female(101), male)
            val second = activeMating(female(102), male)

            assertThat(first.id).isNotEqualTo(second.id)
            assertThat(first.endMatingDate).isNull()
            assertThat(second.endMatingDate).isNull()
        }

        @Test
        fun `should reject third active mating for same male`() {
            val male = male(201)
            activeMating(female(101), male)
            activeMating(female(102), male)
            val thirdFemale = female(103)

            assertMaleLimit(male) { activeMating(thirdFemale, male) }
        }

        @Test
        fun `should allow new active mating after one of two male matings ends`() {
            val male = male(201)
            val first = activeMating(female(101), male)
            val second = activeMating(female(102), male)
            setEndDate(first, LocalDate.of(2026, 5, 1))

            val third = activeMating(female(103), male)

            assertThat(first.endMatingDate).isNotNull()
            assertThat(second.endMatingDate).isNull()
            assertThat(third.endMatingDate).isNull()
        }

        @Test
        fun `should reject reopening mating when male already has two active matings`() {
            val male = male(201)
            val first = activeMating(female(101), male)
            setEndDate(first, LocalDate.of(2026, 5, 1))
            activeMating(female(102), male)
            activeMating(female(103), male)

            assertMaleLimit(male) { setEndDate(first, null) }
        }

        @Test
        fun `should reject changing active mating to male already in two active matings`() {
            val male1 = male(201)
            val male2 = male(202)
            activeMating(female(101), male1)
            activeMating(female(102), male1)
            val third = activeMating(female(103), male2)

            third.male = male1

            assertMaleLimit(male1) { entityManager.flush() }
        }

        @Test
        fun `should allow updating existing active mating when male has two active matings`() {
            val male = male(201)
            val first = activeMating(female(101), male)
            activeMating(female(102), male)

            // Explicitly include end_mating_date in UPDATE to execute the trigger.
            setEndDate(first, null)

            assertThat(first.endMatingDate).isNull()
        }
    }

    @Nested
    inner class ConcurrentActiveMatingConstraints {

        @ParameterizedTest(name = "concurrent mating creation: commit={0}")
        @ValueSource(booleans = [true, false])
        fun `should serialize concurrent active mating creation`(
            commitFirstTransaction: Boolean
        ) {
            // Given
            val strain = entityManager.persistFlushFind(
                Strain("CONC", "Concurrency test strain")
            )

            val line = entityManager.persistFlushFind(
                StrainTransgenicLine(strain, "XYZ")
            )

            val male = createMouse(910001, Mouse.Sex.M, line)
            val female1 = createMouse(910002, Mouse.Sex.F, line)
            val female2 = createMouse(910003, Mouse.Sex.F, line)
            val female3 = createMouse(910004, Mouse.Sex.F, line)

            entityManager.persistAndFlush(
                Mating(female = female1, male = male)
            )

            val maleId = requireNotNull(male.id)
            val female1Id = requireNotNull(female1.id)
            val female2Id = requireNotNull(female2.id)
            val female3Id = requireNotNull(female3.id)
            val lineId = requireNotNull(line.id)
            val strainId = requireNotNull(strain.id)

            // Commit fixtures so both transactions can see them.
            TestTransaction.flagForCommit()
            TestTransaction.end()

            val executor = Executors.newSingleThreadExecutor()

            try {
                dataSource.connection.use { connectionA ->
                    dataSource.connection.use { connectionB ->

                        configureTransaction(connectionA)
                        configureTransaction(connectionB)

                        val pidA = backendPid(connectionA)
                        val pidB = backendPid(connectionB)

                        assertThat(pidA).isNotEqualTo(pidB)

                        // Transaction A creates the second active mating.
                        insertMating(connectionA, female2Id, maleId)

                        // Transaction B attempts to create another mating.
                        val future = executor.submit<PSQLException?> {
                            try {
                                insertMating(
                                    connectionB,
                                    female3Id,
                                    maleId
                                )
                                connectionB.commit()
                                null
                            } catch (exception: PSQLException) {
                                connectionB.rollback()
                                exception
                            }
                        }

                        try {
                            // Verify that B is actually blocked by A.
                            awaitBlocking(
                                connectionA,
                                blockedPid = pidB,
                                blockingPid = pidA
                            )

                            assertThat(future.isDone).isFalse()

                            if (commitFirstTransaction) {
                                connectionA.commit()
                            } else {
                                connectionA.rollback()
                            }

                            val exception = future.get(
                                20,
                                TimeUnit.SECONDS
                            )

                            // Then
                            if (commitFirstTransaction) {
                                val pgException = requireNotNull(exception)

                                assertThat(pgException.sqlState)
                                    .isEqualTo("23514")

                                assertThat(
                                    pgException.serverErrorMessage?.constraint
                                ).isEqualTo(
                                    "chk_mating_active_male_limit"
                                )

                                assertThat(
                                    pgException.serverErrorMessage?.message
                                ).isEqualTo(
                                    "Male mouse $maleId already has two active matings"
                                )
                            } else {
                                assertThatObject(exception).isNull()
                            }

                            assertThat(
                                countActiveMatings(connectionA, maleId)
                            ).isEqualTo(2)

                        } finally {
                            connectionA.rollback()

                            // Release A's lock before waiting for B.
                            executor.shutdown()
                            if (!executor.awaitTermination(
                                    25, TimeUnit.SECONDS
                                )
                            ) {
                                executor.shutdownNow()
                                error("Concurrent transaction did not finish")
                            }
                        }
                    }
                }
            } finally {
                executor.shutdownNow()

                cleanup(
                    maleId,
                    listOf(maleId, female1Id, female2Id, female3Id),
                    lineId,
                    strainId
                )
            }
        }

        private fun createMouse(
            number: Int,
            sex: Mouse.Sex,
            line: StrainTransgenicLine
        ): Mouse =
            entityManager.persistFlushFind(
                Mouse(
                    animalNumber = number,
                    sex = sex,
                    strain = line.strain,
                    strainTransgenicLine = line,
                    birthDate = LocalDate.of(2025, 1, 1)
                )
            )

        private fun configureTransaction(connection: Connection) {
            connection.transactionIsolation =
                Connection.TRANSACTION_READ_COMMITTED

            connection.autoCommit = false

            connection.createStatement().use {
                it.execute("SET LOCAL statement_timeout = '15s'")
            }
        }

        private fun backendPid(connection: Connection): Int =
            connection.createStatement().use { statement ->
                statement.executeQuery(
                    "SELECT pg_backend_pid()"
                ).use { result ->
                    check(result.next())
                    result.getInt(1)
                }
            }

        private fun insertMating(
            connection: Connection,
            femaleId: Long,
            maleId: Long
        ) {
            connection.prepareStatement(
                """
            INSERT INTO mating (female_id, male_id)
            VALUES (?, ?)
            """.trimIndent()
            ).use { statement ->
                statement.setLong(1, femaleId)
                statement.setLong(2, maleId)
                statement.executeUpdate()
            }
        }

        private fun awaitBlocking(
            connection: Connection,
            blockedPid: Int,
            blockingPid: Int
        ) {
            val deadline = System.nanoTime() +
                    TimeUnit.SECONDS.toNanos(5)

            connection.prepareStatement(
                "SELECT ? = ANY(pg_blocking_pids(?))"
            ).use { statement ->

                statement.setInt(1, blockingPid)
                statement.setInt(2, blockedPid)

                while (System.nanoTime() < deadline) {
                    val blocked = statement.executeQuery().use {
                        check(it.next())
                        it.getBoolean(1)
                    }

                    if (blocked) {
                        return
                    }

                    Thread.sleep(25)
                }
            }

            throw AssertionError(
                "Transaction $blockedPid was not blocked " +
                        "by transaction $blockingPid"
            )
        }

        private fun countActiveMatings(
            connection: Connection,
            maleId: Long
        ): Int =
            connection.prepareStatement(
                """
            SELECT COUNT(*)
            FROM mating
            WHERE male_id = ?
              AND end_mating_date IS NULL
            """.trimIndent()
            ).use { statement ->
                statement.setLong(1, maleId)

                statement.executeQuery().use {
                    check(it.next())
                    it.getInt(1)
                }
            }

        private fun cleanup(
            maleId: Long,
            mouseIds: List<Long>,
            lineId: Long,
            strainId: Long
        ) {
            dataSource.connection.use { connection ->
                connection.autoCommit = false

                try {
                    delete(
                        connection,
                        "DELETE FROM mating WHERE male_id = ?",
                        maleId
                    )

                    mouseIds.forEach { mouseId ->
                        delete(
                            connection,
                            "DELETE FROM mouse WHERE id = ?",
                            mouseId
                        )
                    }

                    delete(
                        connection,
                        "DELETE FROM strain_transgenic_line WHERE id = ?",
                        lineId
                    )

                    delete(
                        connection,
                        "DELETE FROM strain WHERE id = ?",
                        strainId
                    )

                    connection.commit()
                } catch (exception: Exception) {
                    connection.rollback()
                    throw exception
                }
            }
        }

        private fun delete(
            connection: Connection,
            sql: String,
            id: Long
        ) {
            connection.prepareStatement(sql).use {
                it.setLong(1, id)
                it.executeUpdate()
            }
        }
    }
}
