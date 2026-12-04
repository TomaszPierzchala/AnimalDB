package cz.animalhouse.repository

import cz.animalhouse.entity.Mouse
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface MouseRepository : JpaRepository<Mouse, Long> {

    @EntityGraph(attributePaths = ["strainTransgenicLine.strain"])
    override fun findAll(pageable: Pageable): Page<Mouse>

    fun existsByAnimalNumber(animalNumber: Int): Boolean

    fun existsByAnimalNumberAndIdNot(
        animalNumber: Int,
        id: Long
    ): Boolean

    @Query(
        """
        select coalesce(max(m.animalNumber), 0) + 1
        from Mouse m
        """
    )
    fun findNextAnimalNumber(): Int

    fun findByAnimalNumber(animalNumber: Int): Mouse?

    @Query(
        value = """
        SELECT *
        FROM mouse
        WHERE CAST(animal_number AS TEXT) LIKE CONCAT('%', :infix, '%')
          AND sex = :sex
          AND death_date IS NULL
          AND (
                birth_date IS NULL
                OR (
                    sex = 'F'
                    AND birth_date < CAST(:currentDate AS DATE)
                        - (:femaleMinAgeWeeks * 7)
                )
                OR (
                    sex = 'M'
                    AND birth_date < CAST(:currentDate AS DATE)
                        - (:maleMinAgeWeeks * 7)
                )
              )
        ORDER BY
            birth_date DESC NULLS FIRST
        LIMIT 10
    """,
        nativeQuery = true
    )
    fun findParentCandidates(
        @Param("infix") infix: String,
        @Param("sex") sex: String,
        @Param("currentDate") currentDate: LocalDate,
        @Param("femaleMinAgeWeeks") femaleMinAgeWeeks: Int,
        @Param("maleMinAgeWeeks") maleMinAgeWeeks: Int
    ): List<Mouse>

    @Query(
        value = """
        SELECT *
        FROM mouse m
        WHERE m.sex = :sex
          AND m.strain_transgenic_line_id = :transgenicLineId
          AND m.death_date IS NULL
          AND (
              m.birth_date IS NULL
              OR (
                  m.sex = 'F'
                  AND m.birth_date < CAST(:currentDate AS DATE) - (:femaleMinAgeWeeks * 7)
              )
              OR (
                  m.sex = 'M'
                  AND m.birth_date < CAST(:currentDate AS DATE) - (:maleMinAgeWeeks * 7)
              )
          )
          AND NOT EXISTS (
              SELECT 1
              FROM mating mt
              WHERE mt.end_mating_date IS NULL
                AND (
                    mt.female_id = m.id
                    OR mt.male_id = m.id
                )
          )
        ORDER BY m.birth_date DESC NULLS FIRST
        LIMIT 20;
    """,
        nativeQuery = true
    )
    fun findCandidatesForFutureParents(
        @Param("sex") sex: String,
        @Param("transgenicLineId") transgenicLineId: Long,
        @Param("currentDate") currentDate: LocalDate,
        @Param("femaleMinAgeWeeks") femaleMinAgeWeeks: Int,
        @Param("maleMinAgeWeeks") maleMinAgeWeeks: Int
    ): List<Mouse>

    fun existsByMotherId(id: Long): Boolean

    fun existsByFatherId(id: Long): Boolean
}
