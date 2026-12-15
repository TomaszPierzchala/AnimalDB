package cz.animalhouse.service

import cz.animalhouse.config.BreedingProperties
import cz.animalhouse.dto.MouseRequest
import cz.animalhouse.dto.MouseResponse
import cz.animalhouse.dto.ParentCandidateResponse
import cz.animalhouse.entity.Mouse
import cz.animalhouse.exception.DuplicateMouseAnimalNumberException
import cz.animalhouse.exception.MouseDeleteInUseException
import cz.animalhouse.exception.MouseSexChangeInUseException
// import cz.animalhouse.repository.LabProcedureRepository
import cz.animalhouse.repository.MouseRepository
import cz.animalhouse.repository.StrainRepository
import cz.animalhouse.repository.StrainTransgenicLineRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate

@Service
class MouseService(
    private val mouseRepository: MouseRepository,
    private val strainRepository: StrainRepository,
    private val transgenicLineRepository: StrainTransgenicLineRepository,
    // private val labProcedureRepository: LabProcedureRepository
    private val breedingProperties: BreedingProperties,
    private val clock: Clock
) {

    @Transactional(readOnly = true)
    fun findAll(pageable: Pageable): Page<MouseResponse> =
        mouseRepository.findAll(pageable)
            .map { it.toResponse() }

    @Transactional(readOnly = true)
    fun findById(id: Long): MouseResponse =
        findEntityById(id).toResponse()

    @Transactional(readOnly = true)
    fun findNextAnimalNumber(): Int =
        mouseRepository.findNextAnimalNumber()

    @Transactional
    fun create(request: MouseRequest): MouseResponse {

        validateParentsAnimalNumbers(
            animalNumber = request.animalNumber,
            motherAnimalNumber = request.motherAnimalNumber,
            fatherAnimalNumber = request.fatherAnimalNumber
        )

        if (mouseRepository.existsByAnimalNumber(request.animalNumber)) {
            throw DuplicateMouseAnimalNumberException(
                request.animalNumber
            )
        }

       validateDates(
            request.birthDate,
            request.deathDate
        )

        val strain = strainRepository.findById(request.strainId)
            .orElseThrow {
                NoSuchElementException(
                    "Strain with id=${request.strainId} not found"
                )
            }

        val transgenicLine = request.strainTransgenicLineId.let { id ->
            transgenicLineRepository.findById(id)
                .orElseThrow {
                    NoSuchElementException(
                        "Transgenic line with id=$id not found"
                    )
                }
        }

        // val labProcedure = request.labProcedureId?.let { id ->
        //     labProcedureRepository.findById(id)
        //         .orElseThrow {
        //             NoSuchElementException(
        //                 "Lab procedure with id=$id not found"
        //             )
        //         }
        // }

        val mother =
            findMouseByAnimalNumber(request.motherAnimalNumber)

        val father =
            findMouseByAnimalNumber(request.fatherAnimalNumber)

        validateParentsSex(
            mother = mother,
            father = father
        )

        val mouse = Mouse(
            animalNumber = request.animalNumber,
            sex = request.sex,
            strain = strain,
            strainTransgenicLine = transgenicLine,
            // labProcedure = labProcedure,
            mother = mother,
            father = father,
            birthDate = request.birthDate,
            deathDate = request.deathDate,
            room = request.room,
            rack = request.rack,
            cage = request.cage,
            origin = request.origin,
            note = request.note
        )

        return mouseRepository.save(mouse)
            .toResponse()
    }

    private fun validateParentSexChange(
        mouse: Mouse,
        newSex: Mouse.Sex
    ) {
        val id = requireNotNull(mouse.id)

        if (mouse.sex == newSex) {
            return
        }

        if (
            mouse.sex == Mouse.Sex.F &&
            mouseRepository.existsByMotherId(id)
        ) {
            throw MouseSexChangeInUseException(
                mouse.animalNumber
            )
        }

        if (
            mouse.sex == Mouse.Sex.M &&
            mouseRepository.existsByFatherId(id)
        ) {
            throw MouseSexChangeInUseException(
                mouse.animalNumber
            )
        }
    }

    @Transactional
    fun update(
        id: Long,
        request: MouseRequest
    ): MouseResponse {

        val mouse = findEntityById(id)

        validateParentsAnimalNumbers(
            animalNumber = request.animalNumber,
            motherAnimalNumber = request.motherAnimalNumber,
            fatherAnimalNumber = request.fatherAnimalNumber
        )

        if (mouseRepository.existsByAnimalNumberAndIdNot(
                request.animalNumber,
                id
            )
        ) {
            throw DuplicateMouseAnimalNumberException(
                request.animalNumber
            )
        }

        validateDates(
            request.birthDate,
            request.deathDate
        )
        validateParentSexChange(
            mouse,
            request.sex
        )

        val strain = strainRepository.findById(request.strainId)
            .orElseThrow {
                NoSuchElementException(
                    "Strain with id=${request.strainId} not found"
                )
            }

        val transgenicLine = transgenicLineRepository.findById(request.strainTransgenicLineId)
            .orElseThrow {
                NoSuchElementException(
                    "Transgenic line with id=${request.strainTransgenicLineId} not found"
                )
            }

        // val labProcedure = request.labProcedureId?.let { procedureId ->
        //     labProcedureRepository.findById(procedureId)
        //         .orElseThrow {
        //             NoSuchElementException(
        //                 "Lab procedure with id=$procedureId not found"
        //             )
        //         }
        // }

        val mother =
            findMouseByAnimalNumber(request.motherAnimalNumber)

        val father =
            findMouseByAnimalNumber(request.fatherAnimalNumber)

        validateParentsSex(
            mother = mother,
            father = father
        )

        mouse.animalNumber = request.animalNumber
        mouse.sex = request.sex
        mouse.strain = strain
        mouse.strainTransgenicLine = transgenicLine
        // mouse.labProcedure = labProcedure
        mouse.mother = mother
        mouse.father = father
        mouse.birthDate = request.birthDate
        mouse.deathDate = request.deathDate
        mouse.room = request.room
        mouse.rack = request.rack
        mouse.cage = request.cage
        mouse.origin = request.origin
        mouse.note = request.note

        return mouse.toResponse()
    }

    @Transactional
    fun delete(id: Long) {
        val mouse = findEntityById(id)
        try {
            mouseRepository.delete(mouse)
            mouseRepository.flush()
        } catch (ex: DataIntegrityViolationException) {
            throw MouseDeleteInUseException(mouse.animalNumber)
        }
    }

    private fun findEntityById(id: Long): Mouse =
        mouseRepository.findById(id)
        .orElseThrow {
            NoSuchElementException(
                "Mouse with id=$id not found"
            )
        }

    fun findMouseByAnimalNumber(
        animalNumber: Int?
    ): Mouse? {

        if (animalNumber == null) {
            return null
        }

        return mouseRepository
            .findByAnimalNumber(animalNumber)
            ?: throw NoSuchElementException(
                "Mouse with animal number $animalNumber does not exist."
            )
    }

    @Transactional(readOnly = true)
    fun findParentCandidates(
        infix: String,
        strainId: Long,
        sex: String
    ): List<ParentCandidateResponse> {
        val minAgeWeeks = when (sex) {
            "F" -> breedingProperties.femaleMinAgeWeeks
            "M" -> breedingProperties.maleMinAgeWeeks
            else -> throw IllegalArgumentException("Invalid sex: $sex")
        }

        val currentDate = LocalDate.now(clock)

        val birthDateCutoff = currentDate.minusWeeks(minAgeWeeks.toLong())

        return mouseRepository.findParentCandidates(
            infix,
            strainId,
            Mouse.Sex.valueOf(sex),
            birthDateCutoff
        ).map {
            ParentCandidateResponse(
                id = checkNotNull(it.id) {
                    "Parent candidate must have an ID"
                },
                animalNumber = it.animalNumber
            )
        }
    }

    @Transactional(readOnly = true)
    fun findCandidatesForFutureParents(
        sex: String,
        transgenicLineId: Long
    ): List<ParentCandidateResponse> {

        val currentDate = LocalDate.now(clock)

        return mouseRepository.findCandidatesForFutureParents(
            sex = sex,
            transgenicLineId = transgenicLineId,
            currentDate = currentDate,
            femaleMinAgeWeeks = breedingProperties.femaleMinAgeWeeks,
            maleMinAgeWeeks = breedingProperties.maleMinAgeWeeks,
        ).map {
            ParentCandidateResponse(
                id = checkNotNull(it.id) {
                    "Parent candidate must have an ID"
                },
                animalNumber = it.animalNumber,
                strainCode = it.strainTransgenicLine.strain.code,
                strainName = it.strainTransgenicLine.strain.name,
                name = it.strainTransgenicLine.name
            )
        }
    }
            
    private fun validateDates(
        birthDate: LocalDate?,
        deathDate: LocalDate?
    ) {
        val today = LocalDate.now(clock)

        if (birthDate != null && birthDate > today) {
            throw IllegalArgumentException(
                "Birth date cannot be in the future."
            )
        }

        if (deathDate != null && deathDate > today) {
            throw IllegalArgumentException(
                "Death date cannot be in the future."
            )
        }

        if (
            birthDate != null &&
            deathDate != null &&
            deathDate.isBefore(birthDate)
        ) {
            throw IllegalArgumentException(
                "Death date cannot be before birth date"
            )
        }
    }

    private fun validateParentsAnimalNumbers(
        animalNumber: Int,
        motherAnimalNumber: Int?,
        fatherAnimalNumber: Int?
    ) {
        if (motherAnimalNumber != null && animalNumber == motherAnimalNumber) {
            throw IllegalArgumentException(
                "Mouse cannot be its own mother."
            )
        }

        if (fatherAnimalNumber != null && animalNumber == fatherAnimalNumber) {
            throw IllegalArgumentException(
                "Mouse cannot be its own father."
            )
        }

        if (motherAnimalNumber != null && motherAnimalNumber == fatherAnimalNumber) {
            throw IllegalArgumentException(
                "Mother and father must be different mice."
            )
        }
    }

        private fun validateParentsSex(
            mother: Mouse?,
            father: Mouse?
        ) {
        if (mother != null && mother.sex != Mouse.Sex.F) {
            throw IllegalArgumentException(
                "Mother must be female."
            )
        }

        if (father != null && father.sex != Mouse.Sex.M) {
            throw IllegalArgumentException(
                "Father must be male."
            )
        }
    }

    private fun Mouse.toResponse(): MouseResponse =
        MouseResponse(
            id = requireNotNull(id),
            animalNumber = animalNumber,
            sex = sex,

            strainId = requireNotNull(strainTransgenicLine.strain.id),
            transgenicLineId = requireNotNull(strainTransgenicLine.id),
            transgenicLineStrainCode = requireNotNull(strainTransgenicLine.strain.code),
            transgenicLineStrainName = requireNotNull(strainTransgenicLine.strain.name),
            transgenicLineName = strainTransgenicLine.name,

            labProcedureId = labProcedure?.id,

            motherAnimalNumber = mother?.animalNumber,
            fatherAnimalNumber = father?.animalNumber,

            birthDate = birthDate,
            deathDate = deathDate,
            room = room,
            rack = rack,
            cage = cage,
            origin = origin,
            note = note
        )
}