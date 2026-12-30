package cz.animalhouse.repository

import cz.animalhouse.entity.Person
import org.springframework.data.jpa.repository.JpaRepository

interface PersonRepository : JpaRepository<Person, Long> {

    override fun findAll(): List<Person>

}
