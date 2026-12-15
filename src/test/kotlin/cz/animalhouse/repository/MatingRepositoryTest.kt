package cz.animalhouse.repository

import cz.animalhouse.entity.Mating
import cz.animalhouse.entity.Mouse
import cz.animalhouse.entity.Strain
import cz.animalhouse.entity.Mouse.Sex
import cz.animalhouse.entity.StrainTransgenicLine
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.testcontainers.postgresql.PostgreSQLContainer
import java.time.LocalDate

import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.postgresql.util.PSQLException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.ActiveProfiles

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MatingRepositoryTest {

    private val FIXED_TODAY = LocalDate.of(2026, 10, 19)

    companion object {
        @JvmField
        @ServiceConnection
        val postgres = PostgreSQLContainer("postgres:17")
    }

    @Autowired
    lateinit var matingRepository: MatingRepository

    @Autowired
    lateinit var mouseRepository: MouseRepository

    @Autowired
    lateinit var strainRepository: StrainRepository

    @Autowired
    lateinit var strainTransgenicLineRepository: StrainTransgenicLineRepository

    @Autowired
    lateinit var entityManager: EntityManager

    private lateinit var strain: Strain
    private lateinit var strainTransgenicLine: StrainTransgenicLine
    @BeforeEach
    fun setUp() {
        strain = strainRepository.save(
            Strain("C57BL6", "C57BL-6")
        )

        strainTransgenicLine =strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )
    }

    @Test
    fun `should save and find mating by id`() {

        val mother = Mouse(
            1001,
            Sex.F,
            strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = LocalDate.of(2026, 8, 1)
        )

        val father = Mouse(
            2001,
            Sex.M,
            strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = LocalDate.of(2026, 7, 21)
        )

        mouseRepository.saveAllAndFlush(listOf(mother, father))

        val mating = Mating(
            female = mother,
            male = father,
            note = "First, test mating"
        )

        val saved = matingRepository.saveAndFlush(mating)
        val savedId = requireNotNull(saved.id)

        entityManager.clear()

        val loaded = matingRepository.findById(savedId)
            .orElseThrow()

        assertThat(loaded.id)
            .isEqualTo(savedId)

        assertThat(loaded.female.id)
            .isEqualTo(mother.id)

        assertThat(loaded.male.id)
            .isEqualTo(father.id)

        assertThat(loaded.female.animalNumber)
            .isEqualTo(1001)

        assertThat(loaded.male.animalNumber)
            .isEqualTo(2001)

        assertThat(loaded.female.strainTransgenicLine).isEqualTo(strainTransgenicLine)

        assertThat(loaded.matingDate).isNull()
        assertThat(loaded.plugDate).isNull()
        assertThat(loaded.pregnancyDate).isNull()
        assertThat(loaded.birthDate).isNull()
        assertThat(loaded.weaningDate).isNull()
        assertThat(loaded.endMatingDate).isNull()

        assertThat(loaded.bornCount).isNull()
        assertThat(loaded.aliveCount).isNull()
        assertThat(loaded.femaleCount).isNull()
        assertThat(loaded.maleCount).isNull()

        assertThat(loaded.note)
            .isEqualTo("First, test mating")
    }

    @Test
    fun `should set endMatingDate on insert when weaningDate is not null`(){

       val mother = Mouse(
            1001,
            Sex.F,
            strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = LocalDate.of(2026, 8, 1)
        )

        val father = Mouse(
            2001,
            Sex.M,
            strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = LocalDate.of(2026, 7, 21)
        )

        mouseRepository.saveAllAndFlush(listOf(mother, father))

        val mating = Mating(
            female = mother,
            male = father,
            weaningDate = FIXED_TODAY
        )

        val saved = matingRepository.saveAndFlush(mating)
        val savedId = requireNotNull(saved.id)

        entityManager.clear()

        val loaded = matingRepository.findById(savedId)
            .orElseThrow()

        assertThat(loaded.weaningDate)
            .isEqualTo(FIXED_TODAY)

        assertThat(loaded.endMatingDate)
            .isEqualTo(FIXED_TODAY)

    }

    @Test
    fun `should set endMatingDate when updated with not NULL weaningDate`(){

        val mother = Mouse(
            1001,
            Sex.F,
            strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = LocalDate.of(2026, 8, 1)
        )

        val father = Mouse(
            2001,
            Sex.M,
            strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = LocalDate.of(2026, 7, 21)
        )

        mouseRepository.saveAllAndFlush(listOf(mother, father))

        val mating = Mating(
            female = mother,
            male = father,
            weaningDate = null
        )

        val saved = matingRepository.saveAndFlush(mating)
        entityManager.refresh(saved)

        saved.weaningDate = FIXED_TODAY

        entityManager.flush()   // UPDATE
        entityManager.refresh(saved) // READ

        assertThat(saved.endMatingDate)
            .isEqualTo(FIXED_TODAY)
    }

    @Test
    fun `should allow different parent's transgenic lines but SAME strain`() {
        val strain = strainRepository.saveAndFlush(
            Strain("NOD", "Non-obese diabetic")
        )
        val strainTransgenicLine1 = strainTransgenicLineRepository.saveAndFlush(
            StrainTransgenicLine(strain, "XYZ")
        )
        val strainTransgenicLine2 = strainTransgenicLineRepository.saveAndFlush(
            StrainTransgenicLine(strain, "ABC")
        )

        val female = mouseRepository.saveAndFlush(
            Mouse(animalNumber = 1301, sex = Mouse.Sex.F, strain = strain,
                strainTransgenicLine = strainTransgenicLine1)
        )
        val male = mouseRepository.saveAndFlush(
            Mouse(animalNumber = 301, sex = Mouse.Sex.M, strain = strain,
                strainTransgenicLine = strainTransgenicLine2)
        )

        val mating = Mating(
            female = female,
            male = male,
        )

        val saved = matingRepository.saveAndFlush(mating)

        val loaded = matingRepository.findById(saved.id!!)
            .orElseThrow()

        assertThat(loaded.id).isEqualTo(saved.id)
        assertThat(loaded.female.strain).isEqualTo(loaded.male.strain)
        assertThat(loaded.female.strainTransgenicLine).isNotEqualTo(loaded.male.strainTransgenicLine)
    }

    @Test
    fun `should reject different parent's strain`() {
        val strain1 = strainRepository.saveAndFlush(
            Strain("NOD", "Non-obese diabetic")
        )
        val strain2 = strainRepository.saveAndFlush(
            Strain("OTHER", "Different strain")
        )
        val strainTransgenicLine1 = strainTransgenicLineRepository.saveAndFlush(
            StrainTransgenicLine(strain1, "XYZ")
        )
        val strainTransgenicLine2 = strainTransgenicLineRepository.saveAndFlush(
            StrainTransgenicLine(strain2, "XYZ")
        )

        val female = mouseRepository.saveAndFlush(
            Mouse(animalNumber = 1301, sex = Mouse.Sex.F, strain = strain1,
                strainTransgenicLine = strainTransgenicLine1)
        )
        val male = mouseRepository.saveAndFlush(
            Mouse(animalNumber = 301, sex = Mouse.Sex.M, strain = strain2,
                strainTransgenicLine = strainTransgenicLine2)
        )

        val mating = Mating(
            female = female,
            male = male,
        )

        assertThatThrownBy {
            matingRepository.saveAndFlush(mating)
        }
            .isInstanceOf(DataIntegrityViolationException::class.java)
            .hasRootCauseInstanceOf(PSQLException::class.java)
            .hasMessageContaining("ERROR: Mating parents must belong to the same strain (female strain_id=")
            .hasMessageContaining(", male strain_id=")
    }

    @Test
    fun `existsActiveMatingByMouseId should return true for both active parents`() {
        val female = createMouse(1001, Mouse.Sex.F)
        val male = createMouse(1002, Mouse.Sex.M)

        matingRepository.saveAndFlush(
            Mating(female = female, male = male)
        )

        assertThat(listOf(female, male))
            .allMatch { matingRepository.existsActiveMatingByMouseId(it.id!!) }
    }

    @Test
    fun `existsActiveMatingByMouseId should return false for completed mating`() {
        val female = createMouse(1001, Mouse.Sex.F)
        val male = createMouse(1002, Mouse.Sex.M)

        val mating = Mating(female = female, male = male).apply {
            matingDate = LocalDate.of(2026, 1, 10)
            endMatingDate = LocalDate.of(2026, 2, 10)
        }

        matingRepository.saveAndFlush(mating)

        assertThat(listOf(female, male))
            .allMatch { !matingRepository.existsActiveMatingByMouseId(it.id!!) }

    }

    @Test
    fun `existsActiveMatingByMouseId should return false for unrelated mouse`() {
        val female = createMouse(1001, Mouse.Sex.F)
        val male = createMouse(1002, Mouse.Sex.M)
        val unrelatedMouse = createMouse(1003, Mouse.Sex.F)

        matingRepository.saveAndFlush(
            Mating(female = female, male = male)
        )

        assertThat(
            matingRepository.existsActiveMatingByMouseId(unrelatedMouse.id!!)
        ).isFalse()
    }

    @Test
    fun `existsActiveMatingByMouseId should return false for nonexistent mouse`() {
        assertThat(
            matingRepository.existsActiveMatingByMouseId(Long.MAX_VALUE)
        ).isFalse()
    }

    private fun createMouse(animalNumber: Int, sex: Sex): Mouse {
        return mouseRepository.saveAndFlush(
            Mouse(animalNumber, sex, strain = strain,
                strainTransgenicLine = strainTransgenicLine))
    }
}