package cz.animalhouse.repository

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
class PersonRepositoryTest {

    companion object {
        @JvmField
        @ServiceConnection
        val postgres = PostgreSQLContainer("postgres:17")
    }

    @Autowired
    lateinit var personRepository: PersonRepository

    @Autowired
    lateinit var entityManager: EntityManager

    @Test
    fun `insert two persons, delete one, find remaining`() {
        val head = personRepository.save(
            Person("Helen", "Head of Lab")
        )
        val technician = personRepository.save(
            Person("Karl", "Technician")
        )

        personRepository.flush()
        entityManager.clear()

        val headId = requireNotNull(head.id)
        val technicianId = requireNotNull(technician.id)

        assertThat(personRepository.findAll()).hasSize(2)

        personRepository.delete(technician)
        personRepository.flush()
        entityManager.clear()

        assertThat(personRepository.findAll()).hasSize(1)
        assertThat(personRepository.findById(technicianId)).isEmpty()

        entityManager.clear()

        val remaining = personRepository.findById(headId).orElseThrow()

        assertThat(remaining.id).isEqualTo(headId)
        assertThat(remaining.name).isEqualTo("Helen")
        assertThat(remaining.description).isEqualTo("Head of Lab")
    }
}