package cz.animalhouse.repository

import cz.animalhouse.entity.Mating
import cz.animalhouse.entity.Mouse
import cz.animalhouse.entity.Strain
import cz.animalhouse.entity.Mouse.Sex
import cz.animalhouse.entity.StrainTransgenicLine
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.assertThrows
import org.springframework.dao.DataIntegrityViolationException
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.testcontainers.postgresql.PostgreSQLContainer
import java.time.LocalDate

import jakarta.persistence.EntityManager
import org.springframework.test.context.ActiveProfiles

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MouseRepositoryTest {

    private val FIXED_TODAY = LocalDate.of(2026, 10, 19)
    private val FEMALE_BIRTH_DATE_CUTOFF = FIXED_TODAY.minusWeeks(4)
    private val MALE_BIRTH_DATE_CUTOFF = FIXED_TODAY.minusWeeks(5)

    companion object {
        @JvmField
        @ServiceConnection
        val postgres = PostgreSQLContainer("postgres:17")
    }

    @Autowired
    lateinit var mouseRepository: MouseRepository

    @Autowired
    lateinit var matingRepository: MatingRepository

    @Autowired
    lateinit var strainRepository: StrainRepository

    @Autowired
    lateinit var strainTransgenicLineRepository: StrainTransgenicLineRepository
    
    @Autowired
    lateinit var entityManager: EntityManager


    @Test
    fun `should save and find mouse by id`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL-6"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        val mouse = createMouse(
            1001,
            Sex.M,
            strain,
            strainTransgenicLine,
            birthDate = LocalDate.of(2026, 8, 1))

        val saved = mouseRepository.save(mouse)

        mouseRepository.flush()
        entityManager.clear()

        val savedId = requireNotNull(saved.id) {
            "Saved mouse should have an id"
        }

        val found = mouseRepository.findById(savedId)

        assertThat(found).isPresent

        val loaded = found.orElseThrow()

        assertThat(loaded.id)
            .isEqualTo(saved.id)

        assertThat(loaded.animalNumber)
            .isEqualTo(1001)

        assertThat(loaded.sex)
            .isEqualTo(Sex.M)

        assertThat(loaded.strain.id)
            .isEqualTo(strain.id)

        assertThat(loaded.strainTransgenicLine.id)
            .isEqualTo(strainTransgenicLine.id)

        assertThat(loaded.birthDate)
            .isEqualTo(LocalDate.of(2026, 8, 1))

        assertThat(loaded.room)
            .isEqualTo("Room 1")

        assertThat(loaded.rack)
            .isEqualTo("Rack A")

        assertThat(loaded.cage)
            .isEqualTo("Cage 12")

        assertThat(loaded.origin)
            .isEqualTo("Prague")

        assertThat(loaded.note)
            .isEqualTo("Test mouse")
    }

    @Test
    fun `should find all mice`() {
        val strain = strainRepository.save(
            Strain(
                "BALBC",
                "BALB-c"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        mouseRepository.save(
            createMouse(
                2001,
                Sex.F,
                strain,
                strainTransgenicLine
            )
        )

        mouseRepository.save(
            createMouse(
                2002,
                Sex.M,
                strain,
                strainTransgenicLine
            )
        )

        mouseRepository.flush()
        entityManager.clear()

        val result = mouseRepository.findAll()

        assertThat(result)
            .hasSize(2)

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactlyInAnyOrder(
                2001,
                2002
            )
    }

    @Test
    fun `existsByMotherId and existsByFatherId should detect parent references`() {
        val someStrain = strainRepository.save(
            Strain(
                "C57",
                "C57"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(someStrain, "ABCD")
        )

        val father = createMouse(
            31,
            Sex.M,
            someStrain,
            strainTransgenicLine
        )

        val mother = createMouse(
            37,
            Sex.F,
            someStrain,
            strainTransgenicLine
        )
        mouseRepository.saveAll(
            listOf(father, mother))
        mouseRepository.flush()

        val mouse1 = createMouse(
            137,
            Sex.F,
            someStrain,
            strainTransgenicLine = strainTransgenicLine,
            mother = mother
        )
        val mouse2 = createMouse(
            437,
            Sex.F,
            someStrain,
            strainTransgenicLine = strainTransgenicLine,
            father = father
        )

        mouseRepository.saveAll(
            listOf(mouse1, mouse2))
        mouseRepository.flush()

        assertThat(mouseRepository.existsByMotherId(mother.id!!)).isTrue
        assertThat(mouseRepository.existsByFatherId(father.id!!)).isTrue

        assertThat(mouseRepository.existsByMotherId(father.id!!)).isFalse
        assertThat(mouseRepository.existsByFatherId(mother.id!!)).isFalse
        assertThat(mouseRepository.existsByMotherId(mouse1.id!!)).isFalse
        assertThat(mouseRepository.existsByFatherId(mouse2.id!!)).isFalse
    }

    @Test
    fun `should not allow duplicate animal number`() {
        val strain = strainRepository.save(
            Strain(
                "C57",
                "C57"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        val first = createMouse(
            3001,
            Sex.M,
            strain,
            strainTransgenicLine
        )

        val second = createMouse(
            3001,
            Sex.F,
            strain,
            strainTransgenicLine
        )

        mouseRepository.save(first)
        mouseRepository.flush()

        assertThrows<DataIntegrityViolationException> {
            mouseRepository.saveAndFlush(second)
        }
    }
    @Test
    fun `should return 1 when No mice exist`() {

        mouseRepository.deleteAll()

        val result =
            mouseRepository.findNextAnimalNumber()

        assertThat(result).isEqualTo(1)
    }

    @Test
    fun `should return Max animalNumber + 1`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        mouseRepository.saveAll(
            listOf(
                createMouse(
                    animalNumber = 5,
                    sex = Sex.M,
                    strain,
                    strainTransgenicLine
                ),
                createMouse(
                    animalNumber = 12,
                    sex = Mouse.Sex.F,
                    strain,
                    strainTransgenicLine
                ),
                createMouse(
                    animalNumber = 8,
                    sex =Mouse.Sex.M,
                    strain,
                    strainTransgenicLine
                )
            )
        )

        val result =
            mouseRepository.findNextAnimalNumber()

        assertThat(result).isEqualTo(13)
    }

    @Test
    fun `should find mouse by animal number`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        val saved = mouseRepository.save(
            createMouse(
                animalNumber = 26010101,
                sex = Mouse.Sex.F,
                strain,
                strainTransgenicLine
            )
        )

        mouseRepository.flush()
        entityManager.clear()

        val result =
            mouseRepository.findByAnimalNumber(26010101)

        assertThat(requireNotNull(result).id).isEqualTo(saved.id)
    }

    @Test
    fun `should return null when animal number does not exist`() {
        val result =
            mouseRepository.findByAnimalNumber(99999999)

        assertThat(result).isNull()
    }

    @Test
    fun `should reject duplicate animal number`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        mouseRepository.saveAndFlush(
            createMouse(
                animalNumber = 26010101,
                sex = Mouse.Sex.F,
                strain = strain,
                strainTransgenicLine
            )
        )

        assertThrows<DataIntegrityViolationException> {
            mouseRepository.saveAndFlush(
                createMouse(
                    animalNumber = 26010101,
                    sex = Mouse.Sex.M,
                    strain = strain,
                    strainTransgenicLine
                )
            )
        }
    }

    @Test
    fun `findParentCandidates should find mice by animal number infix and sex`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val trLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )
        mouseRepository.saveAll(
            listOf(
                createMouse(26010101, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(26010102, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(26010103, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(27010101, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine)
            )
        )

        val result =
            mouseRepository.findParentCandidates(
                infix = "2601",
                strainId = trLine.strain.id,
                sex = Mouse.Sex.F,
                birthDateCutoff = FEMALE_BIRTH_DATE_CUTOFF
            )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactly(
                26010101,
                26010102
            )
    }

    @Test
    fun `findParentCandidates should return empty list when nothing matches`() {
        val result =
            mouseRepository.findParentCandidates(
                infix = "999",
                strainId = 19L,
                sex = Mouse.Sex.F,
                birthDateCutoff = FEMALE_BIRTH_DATE_CUTOFF
            )

        assertThat(result).isEmpty()
    }

    @Test
    fun `findParentCandidates should return at most twenty mice`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val trLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        mouseRepository.saveAll(
            listOf(
                createMouse(723001, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723002, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723003, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723004, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723005, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723006, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723007, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723008, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723009, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723010, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723011, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723012, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723013, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723014, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723015, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723016, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723017, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723018, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723019, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723020, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723021, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
                createMouse(723022, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine),
            )
        )

        val result =
            mouseRepository.findParentCandidates(
                infix = "723",
                strainId = trLine.strain.id,
                sex = Mouse.Sex.F,
                birthDateCutoff = FEMALE_BIRTH_DATE_CUTOFF
            )

        assertThat(result).hasSize(20)
        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactlyElementsOf(
                (723001..723020).toList()
            )
    }

    @Test
    fun `findParentCandidates should filter females by age and death date`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )
        
        val femaleTooYoung = Mouse(
            animalNumber = 3723001,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(3)
        )

        val femaleOldEnough = Mouse(
            animalNumber = 1723002,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5)
        )

        val femaleOldEnoughButYounger = Mouse(
            animalNumber = 67230021,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5).plusDays(4)
        )
        val femaleOldEnoughButOlder = Mouse(
            animalNumber = 7230023,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5).minusDays(3)
        )

        val femaleNoBirthDate = Mouse(
            animalNumber = 5723003,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = null
        )

        val deadFemale = Mouse(
            animalNumber = 2723004,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(10),
            deathDate = FIXED_TODAY.minusDays(1)
        )

        mouseRepository.saveAll(
            listOf(
                femaleOldEnoughButOlder,
                femaleTooYoung,
                femaleOldEnough,
                femaleOldEnoughButYounger,
                femaleNoBirthDate,
                deadFemale
            )
        )

        mouseRepository.flush()

        val result = mouseRepository.findParentCandidates(
            infix = "723",
            strainId = strainTransgenicLine.strain.id,
            sex = Mouse.Sex.F,
            birthDateCutoff = FEMALE_BIRTH_DATE_CUTOFF
        )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactly(
                5723003,
                67230021,
                1723002,
                7230023
            )
        
    }

    @Test
    fun `findParentCandidates should filter males by age and death date`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        val maleTooYoung = Mouse(
            animalNumber = 913001,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5)
        )

        val maleOldEnough = Mouse(
            animalNumber = 913002,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6)
        )

        val maleNoBirthDate = Mouse(
            animalNumber = 913003,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = null
        )

        val deadMale = Mouse(
            animalNumber = 913004,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(10),
            deathDate = FIXED_TODAY.minusDays(1)
        )

        val maleOldEnoughButYounger = Mouse(
            animalNumber = 713007,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6).plusDays(3)
        )
        val maleOldEnoughButOlder = Mouse(
            animalNumber = 713009,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6).minusDays(4)
        )

        mouseRepository.saveAll(
            listOf(
                maleTooYoung,
                maleOldEnough,
                maleNoBirthDate,
                maleOldEnoughButOlder,
                deadMale,
                maleOldEnoughButYounger
            )
        )

        mouseRepository.flush()

        val result = mouseRepository.findParentCandidates(
            infix = "130",
            strainId = strainTransgenicLine.strain.id,
            sex = Mouse.Sex.M,
            birthDateCutoff = MALE_BIRTH_DATE_CUTOFF
        )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactly(
                913003,
                713007,
                913002,
                713009
            )
    }

    @Test
    fun `findParentCandidates should filter by transgenic line strain instead of mouse strain`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )

        val theStrain = strainRepository.save(
            Strain(
                "TheOne",
                "One"
            )
        )
        val theStrainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(theStrain, "ABCD")
        )

        val theMouse = Mouse(
            animalNumber = 913002,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = theStrainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6)
        )

        mouseRepository.saveAndFlush(theMouse);

        val result = mouseRepository.findParentCandidates(
            infix = "130",
            strainId = theStrainTransgenicLine.strain.id,
            sex = Mouse.Sex.M,
            birthDateCutoff = MALE_BIRTH_DATE_CUTOFF
        )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactly(
                913002
            )

        val empty = mouseRepository.findParentCandidates(
            infix = "130",
            strainId = strain.id,
            sex = Mouse.Sex.M,
            birthDateCutoff = MALE_BIRTH_DATE_CUTOFF
        )

        assertThat(empty).isEmpty()
    }

    @Test
    fun `findParentCandidates should return only mice belonging to the requested strain`() {
        val strain_A = strainRepository.save(
            Strain(
                "A",
                "-"
            )
        )
        val strain_B = strainRepository.save(
            Strain(
                "B",
                "-"
            )
        )

        val transgenicLine_A1 = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain_A, "OT-I")
        )
        val transgenicLine_A2 = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain_A, "OT-II")
        )
        val transgenicLine_B3 = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain_B, "OT-III")
        )

        val mouse_A1 = Mouse(
            animalNumber = 191301,
            sex = Mouse.Sex.M,
            strain = transgenicLine_A1.strain,
            strainTransgenicLine = transgenicLine_A1
        )
        val mouse_A2 = Mouse(
            animalNumber = 191307,
            sex = Mouse.Sex.M,
            strain = transgenicLine_A2.strain,
            strainTransgenicLine = transgenicLine_A2
        )
        val mouse_B3 = Mouse(
            animalNumber = 191309,
            sex = Mouse.Sex.M,
            strain = transgenicLine_B3.strain,
            strainTransgenicLine = transgenicLine_B3
        )

        mouseRepository.saveAllAndFlush(listOf(mouse_A1, mouse_A2, mouse_B3))

        val result = mouseRepository.findParentCandidates(
            infix = "1913",
            strainId = transgenicLine_A2.strain.id,
            sex = Mouse.Sex.M,
            birthDateCutoff = FEMALE_BIRTH_DATE_CUTOFF
        )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactlyInAnyOrder(191301, 191307)
    }

    @Test
    fun `findParentCandidates should apply remaining filters when infix is empty`() {
        val strain_A = strainRepository.save(
            Strain(
                "A",
                "-"
            )
        )
        val strain_B = strainRepository.save(
            Strain(
                "B",
                "-"
            )
        )

        val transgenicLine_A1 = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain_A, "OT-I")
        )
        val transgenicLine_A2 = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain_A, "OT-II")
        )
        val transgenicLine_B3 = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain_B, "OT-III")
        )

        val maleTooYoung = Mouse(
            animalNumber = 1301,
            sex = Mouse.Sex.M,
            strain = transgenicLine_A1.strain,
            strainTransgenicLine = transgenicLine_A1,
            birthDate = FIXED_TODAY.minusWeeks(5)
        )

        val maleOldEnough = Mouse(
            animalNumber = 2001,
            sex = Mouse.Sex.M,
            strain = transgenicLine_A1.strain,
            strainTransgenicLine = transgenicLine_A1,
            birthDate = FIXED_TODAY.minusWeeks(6)
        )
        val femaleOldEnough = Mouse(
            animalNumber = 1302,
            sex = Mouse.Sex.F,
            strain = transgenicLine_A1.strain,
            strainTransgenicLine = transgenicLine_A1,
            birthDate = FIXED_TODAY.minusWeeks(6)
        )
        val maleOldEnoughButStrain_B = Mouse(
            animalNumber = 1303,
            sex = Mouse.Sex.M,
            strain = transgenicLine_B3.strain,
            strainTransgenicLine = transgenicLine_B3,
            birthDate = FIXED_TODAY.minusWeeks(6)
        )

        val maleNoBirthDate = Mouse(
            animalNumber = 2002,
            sex = Mouse.Sex.M,
            strain = transgenicLine_A2.strain,
            strainTransgenicLine = transgenicLine_A2,
            birthDate = null
        )

        val deadMale = Mouse(
            animalNumber = 1304,
            sex = Mouse.Sex.M,
            strain = transgenicLine_A2.strain,
            strainTransgenicLine = transgenicLine_A2,
            birthDate = FIXED_TODAY.minusWeeks(10),
            deathDate = FIXED_TODAY.minusDays(1)
        )

        val maleOldEnoughButYounger = Mouse(
            animalNumber = 2003,
            sex = Mouse.Sex.M,
            strain = transgenicLine_A1.strain,
            strainTransgenicLine = transgenicLine_A1,
            birthDate = FIXED_TODAY.minusWeeks(6).plusDays(3)
        )
        val oldEnoughEvenOlderButFemale = Mouse(
            animalNumber = 1305,
            sex = Mouse.Sex.F,
            strain = transgenicLine_A2.strain,
            strainTransgenicLine = transgenicLine_A2,
            birthDate = FIXED_TODAY.minusWeeks(6).minusDays(4)
        )

        mouseRepository.saveAllAndFlush(
            listOf(
                maleTooYoung,
                maleOldEnough,
                maleNoBirthDate,
                femaleOldEnough,
                maleOldEnoughButStrain_B,
                oldEnoughEvenOlderButFemale,
                deadMale,
                maleOldEnoughButYounger
            )
        )

        val result = mouseRepository.findParentCandidates(
            infix = "",
            strainId = transgenicLine_A1.strain.id,
            sex = Mouse.Sex.M,
            birthDateCutoff = MALE_BIRTH_DATE_CUTOFF
        )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactlyInAnyOrder(2001, 2002, 2003)
    }

    @Test
    fun `findCandidatesForFutureParents should find mice by sex and transgenicLine`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val trLine1 = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        val trLine2 = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "XYZD")
        )
        mouseRepository.saveAll(
            listOf(
                createMouse(26010101, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine1,
                    birthDate = FIXED_TODAY.minusWeeks(3)),
                createMouse(26010102, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine1,
                    deathDate = FIXED_TODAY.minusWeeks(1)),
                createMouse(26010103, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine1),
                createMouse(27010101, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine1,
                    birthDate = FIXED_TODAY.minusWeeks(7)),
                createMouse(99901, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine2),
                createMouse(99902, Mouse.Sex.F, strain = strain, strainTransgenicLine = trLine2,
                    birthDate = FIXED_TODAY.minusWeeks(7))
            )
        )

        val result =
            mouseRepository.findCandidatesForFutureParents(
                sex = "F",
                transgenicLineId = trLine1.id,
                currentDate = FIXED_TODAY,
                femaleMinAgeWeeks = 4,
                maleMinAgeWeeks = 5
            )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactly(
                27010101
            )
    }

    @Test
    fun `findCandidatesForFutureParents should return empty list when nothing matches`() {
        val result =
            mouseRepository.findCandidatesForFutureParents(
                sex = "F",
                transgenicLineId = 13L,
                currentDate = FIXED_TODAY,
                femaleMinAgeWeeks = 4,
                maleMinAgeWeeks = 5
            )

        assertThat(result).isEmpty()
    }

    @Test
    fun `findCandidatesForFutureParents should return at most 20 mice`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val trLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        mouseRepository.saveAll(
            listOf(
                createMouse(723001, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723002, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723003, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723004, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723005, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723006, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723007, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723008, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723009, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723010, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723011, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723012, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723013, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),
                createMouse(723014, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine),

                createMouse(9101, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(9)),
                createMouse(9102, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(8)),
                createMouse(9103, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(7)),
                createMouse(9104, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(6)),
                createMouse(9105, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(5)),
                createMouse(9106, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(4)),
                createMouse(9107, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(3)),
                createMouse(9108, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(2)),
                createMouse(9109, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8).plusDays(1)),
                createMouse(9110, Mouse.Sex.M, strain = strain, strainTransgenicLine = trLine,
                    birthDate = FIXED_TODAY.minusWeeks(8)),
            )
        )

        val result =
            mouseRepository.findCandidatesForFutureParents(
                sex = "M",
                transgenicLineId = trLine.id,
                currentDate = FIXED_TODAY,
                femaleMinAgeWeeks = 4,
                maleMinAgeWeeks = 5
            )

        assertThat(result).hasSize(20)
        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactlyElementsOf(
                (723001..723014).toList() + (9101..9106).toList(),
            )
    }

    @Test
    fun `findCandidatesForFutureParents should filter females by age and death date and not in active mating`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        val femaleTooYoung = Mouse(
            animalNumber = 3723001,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(3)
        )

        val femaleOldEnough = Mouse(
            animalNumber = 1723002,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5)
        )

        val femaleOldEnoughButInMating = Mouse(
            animalNumber = 81723002,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5)
        )

        val father = Mouse(
            animalNumber = 3998765,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        val mating1 = Mating(
            female = femaleOldEnoughButInMating,
            male = father
        )

        val femaleOldEnoughButYounger = Mouse(
            animalNumber = 67230021,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5).plusDays(4)
        )
        val femaleOldEnoughButOlderButInMating = Mouse(
            animalNumber = 87230023,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5).minusDays(3)
        )
        val mating2 = Mating(
            female = femaleOldEnoughButOlderButInMating,
            male = father
        )

        val femaleOldEnoughButOlder = Mouse(
            animalNumber = 7230023,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5).minusDays(3)
        )
        val nextFemaleOldEnoughButInMating = Mouse(
            animalNumber = 17230023,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5).minusDays(3)
        )
        val mating3 = Mating(
            female = nextFemaleOldEnoughButInMating,
            male = father,
            endMatingDate = FIXED_TODAY.minusDays(3)
        )

        val femaleNoBirthDate = Mouse(
            animalNumber = 5723003,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = null
        )

        val deadFemale = Mouse(
            animalNumber = 2723004,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(10),
            deathDate = FIXED_TODAY.minusDays(1)
        )

        mouseRepository.saveAll(
            listOf(
                femaleOldEnoughButOlder,
                femaleTooYoung,
                femaleOldEnough,
                femaleOldEnoughButYounger,
                femaleNoBirthDate,
                deadFemale,
                father,
                femaleOldEnoughButOlderButInMating,
                femaleOldEnoughButInMating,
                nextFemaleOldEnoughButInMating
            )
        )
        mouseRepository.flush()

        matingRepository.saveAllAndFlush(listOf(mating1, mating2, mating3))

        val result = mouseRepository.findCandidatesForFutureParents(
            sex = "F",
            transgenicLineId = strainTransgenicLine.id,
            currentDate = FIXED_TODAY,
            femaleMinAgeWeeks = 4,
            maleMinAgeWeeks = 5
        )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactly(
                5723003,
                67230021,
                1723002,
                7230023,
                17230023
            )

    }

    @Test
    fun `findCandidatesForFutureParents should filter males by age and death date and not in active mating`() {
        val strain = strainRepository.save(
            Strain(
                "C57BL6",
                "C57BL/6"
            )
        )
        val strainTransgenicLine = strainTransgenicLineRepository.save(
            StrainTransgenicLine(strain, "ABCD")
        )

        val maleTooYoung = Mouse(
            animalNumber = 913001,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(5)
        )

        val maleOldEnough = Mouse(
            animalNumber = 913002,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6)
        )

        val mother = Mouse(
            animalNumber = 7998765,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        val maleOldEnoughButInMating = Mouse(
            animalNumber = 8913002,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6)
        )
        val mating1 = Mating(
            male = maleOldEnoughButInMating,
            female = mother)

        val maleNoBirthDate = Mouse(
            animalNumber = 913003,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = null
        )

        val deadMale = Mouse(
            animalNumber = 913004,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(10),
            deathDate = FIXED_TODAY.minusDays(1)
        )

        val maleOldEnoughButYounger = Mouse(
            animalNumber = 713007,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6).plusDays(3)
        )
        val maleOldEnoughButYoungerButInMating = Mouse(
            animalNumber = 8713007,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6).plusDays(3)
        )
        val mother2 = Mouse(
            animalNumber = 531865,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        val mating2 = Mating(
            male = maleOldEnoughButYoungerButInMating,
            female = mother2
        )

        val maleOldEnoughButOlder = Mouse(
            animalNumber = 713009,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6).minusDays(4)
        )
        val maleOldEnoughButOlderButInMating = Mouse(
            animalNumber = 18713009,
            sex = Mouse.Sex.M,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine,
            birthDate = FIXED_TODAY.minusWeeks(6).minusDays(4)
        )
        val mother3 = Mouse(
            animalNumber = 31998765,
            sex = Mouse.Sex.F,
            strain = strain,
            strainTransgenicLine = strainTransgenicLine
        )
        val mating3 = Mating(
            male = maleOldEnoughButOlderButInMating,
            female = mother3,
            endMatingDate = FIXED_TODAY.minusWeeks(1)
        )

        mouseRepository.saveAll(
            listOf(
                maleTooYoung,
                maleOldEnough,
                maleNoBirthDate,
                maleOldEnoughButOlder,
                deadMale,
                maleOldEnoughButYounger,
                mother, mother2, mother3,
                maleOldEnoughButInMating,
                maleOldEnoughButYoungerButInMating,
                maleOldEnoughButOlderButInMating

            )
        )
        mouseRepository.flush()

        matingRepository.saveAllAndFlush(listOf(mating1, mating2, mating3))

        val result = mouseRepository.findCandidatesForFutureParents(
            sex = "M",
            transgenicLineId = strainTransgenicLine.id,
            currentDate = FIXED_TODAY,
            femaleMinAgeWeeks = 4,
            maleMinAgeWeeks = 5
        )

        assertThat(result)
            .extracting<Int> { it.animalNumber }
            .containsExactly(
                913003,
                713007,
                913002,
                713009,
                18713009
            )
    }

    private fun createMouse(
        animalNumber: Int,
        sex: Mouse.Sex,
        strain: Strain,
        strainTransgenicLine: StrainTransgenicLine,
        father: Mouse? = null,
        mother: Mouse? = null,
        birthDate: LocalDate? = null,
        deathDate: LocalDate? = null): Mouse {
        return Mouse(
            animalNumber,
            sex,
            strain,
            strainTransgenicLine = strainTransgenicLine,
            father = father,
            mother = mother,
            birthDate = birthDate,
            deathDate = deathDate,
            room = "Room 1",
            rack = "Rack A",
            cage = "Cage 12",
            origin = "Prague",
            note = "Test mouse"
        )
    }
}