package cz.animalhouse.repository

import cz.animalhouse.entity.Mating
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface MatingRepository : JpaRepository<Mating, Long> {

    @EntityGraph(
        attributePaths = [
            "female.strainTransgenicLine.strain",
            "male.strainTransgenicLine.strain"
        ]
    )
    override fun findAll(pageable: Pageable): Page<Mating>


    @Query("""
        SELECT CASE WHEN COUNT(m) > 0 THEN true ELSE false END
        FROM Mating m
        WHERE m.endMatingDate IS NULL
          AND (m.female.id = :mouseId OR m.male.id = :mouseId)
    """)
    fun existsActiveMatingByMouseId(mouseId: Long): Boolean
}