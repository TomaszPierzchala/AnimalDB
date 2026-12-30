package cz.animalhouse.repository

import cz.animalhouse.entity.LabProcedure
import cz.animalhouse.entity.Person
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.test.context.ActiveProfiles
import org.testcontainers.postgresql.PostgreSQLContainer

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LabProcedureRepositoryTest {

    companion object {
        @JvmField
        @ServiceConnection
        val postgres = PostgreSQLContainer("postgres:17")
    }

    @Autowired
    lateinit var personRepository: PersonRepository

    @Autowired
    lateinit var labProcedureRepository: LabProcedureRepository

    @Autowired
    lateinit var entityManager: EntityManager

    @Test
    fun `save and retrieve lab procedure with director`() {
        val director = personRepository.save(
            Person("Helen", "Head of Lab")
        )

        val procedure = labProcedureRepository.saveAndFlush(
            LabProcedure("LP-001", director)
        )

        val procedureId = requireNotNull(procedure.id)

        entityManager.clear()

        val loaded = labProcedureRepository
            .findById(procedureId)
            .orElseThrow()

        assertThat(loaded.code).isEqualTo("LP-001")
        assertThat(loaded.name).isNull()
        assertThat(loaded.director.id).isEqualTo(director.id)
        assertThat(loaded.director.name).isEqualTo("Helen")
        assertThat(loaded.director.description).isEqualTo("Head of Lab")
    }
}
