package cz.animalhouse.entity

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.hibernate.exception.ConstraintViolationException
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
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
class LabProcedureTest {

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

    @Nested
    inner class Persistence {

        @Test
        fun `should persist and load lab_procedure`() {
            val director = createAndSaveDirector()

            val procedure = entityManager.persistFlushFind(
                createProcedure(
                    director,
                    "P-32-2026",
                    "Test procedure",
                    "Test description",
                    LocalDate.of(2026, 1, 1),
                    endDate = null
                )
            )

            entityManager.clear()

            val saved = requireNotNull(
                entityManager.find(
                    LabProcedure::class.java,
                    requireNotNull(procedure.id)
                )
            )

            assertThat(saved.id).isEqualTo(procedure.id)
            assertThat(saved.id).isNotNull()

            assertThat(saved.code)
                .isEqualTo("P-32-2026")

            assertThat(saved.name)
                .isEqualTo("Test procedure")

            assertThat(saved.description)
                .isEqualTo("Test description")

            assertThat(saved.director?.id)
                .isEqualTo(director.id)

            assertThat(saved.startDate)
                .isEqualTo(LocalDate.of(2026, 1, 1))

            assertThat(saved.endDate).isNull()

            assertThat(saved.hashCode())
                .isEqualTo(procedure.hashCode())

            assertThat(saved.toString())
                .contains("LabProcedure [id=")
                .contains(", code=P-32-2026, name=Test procedure, startDate=2026-01-01, endDate=null]")
        }

        @Test
        fun `should allow optional relations and text fields to be null`() {
            val director = createAndSaveDirector()

            val procedure = entityManager.persistFlushFind(
                createProcedure(
                    director,
                    "P-32-2026"
                )
            )

            entityManager.clear()

            val saved = requireNotNull(
                entityManager.find(
                    LabProcedure::class.java,
                    requireNotNull(procedure.id)
                )
            )

            assertThat(saved.id).isEqualTo(procedure.id)
            assertThat(saved.id).isNotNull()

            assertThat(saved.code)
                .isEqualTo("P-32-2026")

            assertThat(saved.name).isNull()

            assertThat(saved.description).isNull()

            assertThat(saved.director?.id)
                .isEqualTo(director.id)

            assertThat(saved.startDate).isNull()
            assertThat(saved.endDate).isNull()

            assertThat(saved.hashCode())
                .isEqualTo(procedure.hashCode())

            assertThat(saved.toString())
                .contains("LabProcedure [id=")
                .contains(", code=P-32-2026, name=null, startDate=null, endDate=null]")
        }
    }

    @Nested
    inner class RequiredFieldsConstraints {

        @Test
        fun `should reject null code`() {
            val director = createAndSaveDirector()
            val procedure = createProcedure(director)

            ReflectionTestUtils.setField(
                procedure,
                "code",
                null
            )

            assertThatThrownBy {
                entityManager.persistAndFlush(procedure)
            }
                .isInstanceOf(ConstraintViolationException::class.java)
                .hasMessageContaining("ERROR: null value in column \"code\" of relation \"lab_procedure\" violates not-null constraint")
        }

        @Test
        fun `should reject null director`() {
            val director = createAndSaveDirector()
            val procedure = createProcedure(director)

            ReflectionTestUtils.setField(
                procedure,
                "director",
                null
            )

            assertThatThrownBy {
                entityManager.persistAndFlush(procedure)
            }
                .isInstanceOf(ConstraintViolationException::class.java)
                .hasMessageContaining("ERROR: null value in column \"director_id\" of relation \"lab_procedure\" violates not-null constraint")
        }
    }

    @Nested
    inner class UniquenessConstraints {

        @Test
        fun `should reject duplicate code even for different directors`() {
            val director = createAndSaveDirector()
            val otherDirector = entityManager.persistFlushFind(
                Person("Other director", "Second procedure director")
            )
            entityManager.persistAndFlush(createProcedure(director, "P-32-2026"))
            val duplicate = createProcedure(otherDirector, "P-32-2026")

            assertViolation("23505", constraint = "lab_procedure_code_key") {
                entityManager.persistAndFlush(duplicate)
            }
        }

        @Test
        fun `should allow different codes for the same director`() {
            val director = createAndSaveDirector()
            val first = entityManager.persistAndFlush(createProcedure(director, "P-32-2026"))
            val second = entityManager.persistAndFlush(createProcedure(director, "P-33-2026"))

            assertThat(requireNotNull(first.id)).isNotEqualTo(requireNotNull(second.id))
        }
    }

    @Nested
    inner class DateConstraints {

        @Test
        fun `should reject end date before start date`() {
            val start = LocalDate.of(2026, 6, 10)
            val invalid = createProcedure(
                createAndSaveDirector(),
                startDate = start,
                endDate = start.minusDays(1)
            )

            assertViolation("23514", constraint = "lab_procedure_check") {
                entityManager.persistAndFlush(invalid)
            }
        }

        @ParameterizedTest(name = "start_date = {0}, end_date = {1}")
        @CsvSource(
            "2026-06-10, 2026-06-11",
            "2026-06-10, 2026-06-10",
            "2026-06-10, NULL",
            "NULL, 2026-06-10",
            "NULL, NULL",
            nullValues = ["NULL"]
        )
        fun `should persist valid date combinations`(
            startDate: LocalDate?,
            endDate: LocalDate?
        ) {
            val saved = entityManager.persistAndFlush(
                createProcedure(createAndSaveDirector(), startDate = startDate, endDate = endDate)
            )
            val id = requireNotNull(saved.id)
            entityManager.clear()

            val loaded = requireNotNull(entityManager.find(LabProcedure::class.java, id))
            assertThat(loaded.startDate).isEqualTo(startDate)
            assertThat(loaded.endDate).isEqualTo(endDate)
        }
    }

    private fun createAndSaveDirector(): Person =
        entityManager.persistFlushFind(Person("Director", "Procedure director"))

    private fun createProcedure(
        director: Person,
        code: String = "P-32-2026",
        name: String? = null,
        description: String? = null,
        startDate: LocalDate? = null,
        endDate: LocalDate? = null
    ): LabProcedure =
        LabProcedure(code, name, description, director, startDate, endDate)

    private fun assertViolation(
        sqlState: String,
        constraint: String? = null,
        action: () -> Unit
    ) {
        assertThatThrownBy { action() }
            .rootCause()
            .isInstanceOfSatisfying(PSQLException::class.java) { error ->
                assertThat(error.sqlState).isEqualTo(sqlState)
                val details = requireNotNull(error.serverErrorMessage)
                assertThat(details.table).isEqualTo("lab_procedure")
                if (constraint != null) {
                    assertThat(details.constraint).isEqualTo(constraint)
                }
            }
    }
}
